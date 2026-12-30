package com.clau.catenary.control;

import com.clau.catenary.PowerGridCatenary;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.wire.BaseWireEntity;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * The control networks of a level. Which terminals are joined is looked up again every half second and whenever a block
 * comes or goes; what the channels carry is worked out every tick, so a signal reacts in a tick.
 */
@EventBusSubscriber(modid = PowerGridCatenary.ID)
public final class ControlNetworks {
    public static final int CHANNELS = 16;
    private static final int REBUILD = 10;
    private static final Map<Level, ControlNetworks> LEVELS = new WeakHashMap<>();

    private record Terminal(BlockPos pos, int index) {
    }

    /** A terminal of a block, for {@link ControlNode#bridges}. */
    public record Port(BlockPos pos, int terminal) {
    }

    private record Member(ControlNode node, int terminal) {
    }

    private final Set<BlockEntity> nodes = new LinkedHashSet<>();
    private final List<List<Member>> networks = new ArrayList<>();
    private boolean dirty;
    private int age;

    private ControlNetworks() {
    }

    private static ControlNetworks of(Level level) {
        return LEVELS.computeIfAbsent(level, l -> new ControlNetworks());
    }

    /** From a block entity that is a {@link ControlNode}, once it is in the level, on the server. */
    public static <T extends BlockEntity & ControlNode> void join(T node) {
        if (node.getLevel() instanceof ServerLevel level) {
            var networks = of(level);
            networks.nodes.add(node);
            networks.dirty = true;
        }
    }

    public static void leave(BlockEntity node) {
        if (node.getLevel() instanceof ServerLevel level) {
            var networks = of(level);
            networks.dirty |= networks.nodes.remove(node);
        }
    }

    /** A block on a control network, and the terminal of it that the cable is at. */
    public record Joined(BlockEntity block, int terminal) {
    }

    /** What a control cable joins to a terminal of a block, as it was last looked up: every other terminal on that network. */
    public static List<Joined> joined(Level level, BlockPos pos, int terminal) {
        var networks = LEVELS.get(level);
        if (networks == null)
            return List.of();
        for (var network : networks.networks)
            for (var member : network)
                if (member.terminal() == terminal && ((BlockEntity) member.node()).getBlockPos().equals(pos)) {
                    List<Joined> others = new ArrayList<>();
                    for (var other : network)
                        if (other != member)
                            others.add(new Joined((BlockEntity) other.node(), other.terminal()));
                    return others;
                }
        return List.of();
    }

    @SubscribeEvent
    static void tick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level) {
            var networks = LEVELS.get(level);
            if (networks != null)
                networks.tick();
        }
    }

    private void tick() {
        nodes.removeIf(BlockEntity::isRemoved);
        if (dirty || ++age % REBUILD == 0) {
            rebuild();
            dirty = false;
        }
        int[] put = new int[CHANNELS];
        for (var network : networks) {
            int[] carried = new int[CHANNELS];
            for (var member : network) {
                java.util.Arrays.fill(put, 0);
                member.node().emit(member.terminal(), put);
                for (int i = 0; i < CHANNELS; i++)
                    carried[i] = Math.max(carried[i], Math.clamp(put[i], 0, 15));
            }
            for (var member : network)
                member.node().receive(member.terminal(), carried, network.size());
        }
    }

    /** Joins the terminals that a control cable runs between, and the ones that are joined without one. */
    private void rebuild() {
        Map<Terminal, Member> members = new HashMap<>();
        for (var be : nodes)
            for (int t : ((ControlNode) be).controlTerminals())
                members.put(new Terminal(be.getBlockPos(), t), new Member((ControlNode) be, t));
        Map<Terminal, Terminal> parent = new HashMap<>();
        for (var be : nodes) {
            if (!(be instanceof ElectricBlockEntity electric) || electric.getElectricBehaviour() == null)
                continue;
            var connections = electric.getElectricBehaviour().getConnections();
            for (int t : ((ControlNode) be).controlTerminals()) {
                Terminal self = new Terminal(be.getBlockPos(), t);
                Set<BaseWireEntity> wires = connections.get(new BlockWireEndpoint(be.getBlockPos(), t));
                if (wires == null)
                    continue;
                for (var wire : wires) {
                    if (wire.isRemoved() || wire.getItem() != PowerGridCatenary.CONTROL_CABLE.get())
                        continue;
                    var end = self.equals(at(wire.getEndpoint1())) ? wire.getEndpoint2() : wire.getEndpoint1();
                    Terminal other = at(end);
                    if (other != null && members.containsKey(other))
                        union(parent, self, other);
                }
            }
        }
        for (var be : nodes)
            for (int t : ((ControlNode) be).controlTerminals())
                for (Port port : ((ControlNode) be).bridges(t)) {
                    Terminal other = new Terminal(port.pos(), port.terminal());
                    if (members.containsKey(other))
                        union(parent, new Terminal(be.getBlockPos(), t), other);
                }
        Map<Terminal, List<Member>> groups = new HashMap<>();
        for (var entry : members.entrySet())
            groups.computeIfAbsent(find(parent, entry.getKey()), k -> new ArrayList<>()).add(entry.getValue());
        networks.clear();
        networks.addAll(groups.values());
    }

    private static Terminal at(Object end) {
        return end instanceof BlockWireEndpoint block ? new Terminal(block.getPos(), block.getTerminal()) : null;
    }

    private static Terminal find(Map<Terminal, Terminal> parent, Terminal t) {
        Terminal up = parent.get(t);
        if (up == null)
            return t;
        Terminal root = find(parent, up);
        parent.put(t, root);
        return root;
    }

    private static void union(Map<Terminal, Terminal> parent, Terminal a, Terminal b) {
        Terminal ra = find(parent, a), rb = find(parent, b);
        if (!ra.equals(rb))
            parent.put(ra, rb);
    }
}
