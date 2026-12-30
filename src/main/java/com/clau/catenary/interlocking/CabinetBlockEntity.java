package com.clau.catenary.interlocking;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.signal.LineSignalBlockEntity;
import com.clau.catenary.signal.LinesideBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * See {@link CabinetBlock}. Its signals are the ones joined to it by cable, and looking them up is what the block
 * does. The work with them, finding their routes, setting the ones asked for and letting the trains through, is not
 * in the block but with the world: see {@link Interlocking}, which goes on with nobody near. What is asked of the
 * block here is passed on to it.
 */
public class CabinetBlockEntity extends LinesideBlockEntity {
    /** How many signals one manager works at most. */
    public static final int MOST = Interlocking.MOST;
    /** How often it looks up what is joined to it, and how long a signal can be off its cable before it is let go, in ticks. */
    private static final int LOOK_UP = 10, LET_GO = 100;

    /** Where a route is. */
    public enum State {
        /** Not asked for. */
        IDLE,
        /** Asked for, but another one has a block or a switch of it. */
        WAITING,
        /** The switches are moving. */
        SETTING,
        /** Set: the signal shows proceed when the block is free. */
        SET,
        /** A train went in: the signal is at stop again, and the route is held until the train has left it. */
        USED
    }

    /** Its working, on the server. */
    private Interlocking working;
    /** What a block from before the working was kept with the world had saved in itself: taken over once. */
    private CompoundTag kept;
    /** For how long each of its signals has not been found on its cable. */
    private final Map<BlockPos, Integer> missing = new HashMap<>();
    private int age, sent = -1;
    /** On the client, for the goggles. */
    private int routeCount, routesSet, signalCount, machineCount, automaticCount;

    public CabinetBlockEntity(BlockPos pos, BlockState state) {
        super(PowerGridCatenary.CABINET_BE.get(), pos, state);
    }

    @Override
    protected float watts() {
        return 40;
    }

    @Override
    protected int terminals() {
        return 4;
    }

    /** Nothing goes over its cables: they only tell what is joined to it. */
    @Override
    public int[] controlTerminals() {
        return CabinetBlock.CONTROL;
    }

    @Override
    public void emit(int terminal, int[] channels) {
    }

    @Override
    public void receive(int terminal, int[] channels, int members) {
    }

    /** Its working, which is kept with the world; {@code null} on the client. */
    public Interlocking working() {
        if (working == null && level instanceof ServerLevel server) {
            working = Interlockings.of(server).claim(worldPosition, kept);
            kept = null;
        }
        return working;
    }

    // --- What the signals and switches ask ---

    /** Whether the signal at {@code pos} may show proceed: a route from it is set. */
    public boolean allows(BlockPos pos) {
        return working() != null && working.allows(pos);
    }

    // --- Asking for routes ---

    /** The routes it found. */
    public List<Survey.Plan> plans() {
        return working() == null ? List.of() : working.plans();
    }

    public State state(int index) {
        return working() == null ? State.IDLE : working.state(index);
    }

    /** Asks for a route, or gives it back if it was asked for and no train has gone in yet. */
    public void toggle(int index) {
        if (working() != null)
            working.toggle(index);
    }

    /** The same, for whoever knows the route by its key. Taking back the route of an automatic signal takes it in hand. */
    public void toggle(String key) {
        if (working() != null)
            working.toggle(key);
    }

    public boolean automatic(BlockPos signal) {
        return working() != null && working.automatic(signal);
    }

    /** Lets a signal of it work on its own, or takes it in hand: then what was set for no one is given back. */
    public void automatic(BlockPos signal, boolean on) {
        if (working() != null)
            working.automatic(signal, on);
    }

    public void automatic(boolean on) {
        if (working() != null)
            working.automatic(on);
    }

    // --- Working ---

    @Override
    public void tick() {
        super.tick();
        if (level.isClientSide || working() == null)
            return;
        ++age;
        if (age % LOOK_UP == 0) {
            members();
            light();
        }
        working.power(powered(), level.getGameTime());
        working.work();
        if (sent != working.version()) {
            sent = working.version();
            notifyUpdate();
        }
    }

    /** Looks for its routes at once, after what it works has changed. */
    public void refresh() {
        if (working() != null)
            working.refresh();
    }

    // --- What is joined to it ---

    /**
     * Takes the signals whose yellow terminal is joined to its own, by a control cable of this mod, with antennas
     * by the track that talk to each other on the way or without, or over a wired network of CC:Tweaked, and lets go
     * of those that no longer are. One that is not loaded is kept: its cable cannot be seen.
     */
    private void members() {
        Set<BlockPos> wired = new HashSet<>();
        for (var joined : com.clau.catenary.control.ControlNetworks.joined(level, worldPosition, CabinetBlock.SIGNALS))
            if (joined.block() instanceof LineSignalBlockEntity && joined.terminal() == com.clau.catenary.signal.LineSignalBlock.MANAGER)
                wired.add(joined.block().getBlockPos());
        for (BlockEntity seen : com.clau.catenary.control.WiredLink.seen(this))
            if (seen instanceof LineSignalBlockEntity)
                wired.add(seen.getBlockPos());
        // A radio link that goes on through an antenna whose chunk is not loaded cannot be followed: what was at the
        // far end of it is kept until that antenna can be asked again.
        boolean blind = false;
        for (var antenna : antennas())
            blind |= antenna.awaiting();
        Interlockings all = Interlockings.of((ServerLevel) level);
        for (BlockPos pos : Interlocking.sorted(wired)) {
            if (!level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof LineSignalBlockEntity signal))
                continue;
            BlockPos has = signal.cabinet();
            if (working.has(pos)) {
                // One that lost its manager while this one was away knows it again.
                if (has == null)
                    signal.managedBy(worldPosition);
                continue;
            }
            // Joined to two managers at once, the one that had it keeps it.
            Interlocking other = has == null || has.equals(worldPosition) ? null : all.at(has);
            if (other != null && other.has(pos))
                continue;
            if (working.take(pos)) {
                missing.remove(pos);
                signal.managedBy(worldPosition);
            }
        }
        for (BlockPos pos : List.copyOf(working.signals())) {
            if (wired.contains(pos) || !level.isLoaded(pos) || blind)
                missing.remove(pos);
            else if (missing.merge(pos, LOOK_UP, Integer::sum) >= LET_GO)
                drop(pos);
        }
    }

    private void drop(BlockPos pos) {
        working.drop(pos);
        missing.remove(pos);
        if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof LineSignalBlockEntity signal && worldPosition.equals(signal.cabinet()))
            signal.managedBy(null);
    }

    /** Its lamps are lit while it has its supply, on both of its halves. */
    private void light() {
        boolean lit = powered();
        if (getBlockState().getValue(CabinetBlock.LIT) != lit)
            level.setBlock(worldPosition, getBlockState().setValue(CabinetBlock.LIT, lit), net.minecraft.world.level.block.Block.UPDATE_ALL);
        BlockPos above = worldPosition.above();
        BlockState top = level.getBlockState(above);
        if (top.getBlock() instanceof CabinetTopBlock && top.getValue(CabinetTopBlock.LIT) != lit)
            level.setBlock(above, top.setValue(CabinetTopBlock.LIT, lit), net.minecraft.world.level.block.Block.UPDATE_ALL);
        else if (top.isAir())
            CabinetBlock.placeTop(level, worldPosition, getBlockState());
    }

    /**
     * What a train finds at the end of the route that is set from one of its signals: what the signal there shows, a
     * stop at the end of the track, or {@code null} if no route is set or no one knows.
     */
    public com.clau.catenary.signal.Aspect aheadOf(BlockPos signal) {
        return working() == null ? null : working.aheadOf(signal);
    }

    public List<BlockPos> signals() {
        return working() == null ? List.of() : working.signals();
    }

    public List<BlockPos> machines() {
        return working() == null ? List.of() : working.machines();
    }

    /**
     * The radio antennas by the track that are joined to it as its signals are, by a control cable to its yellow
     * terminal or over a wired network of CC:Tweaked: what they hear of the trains shows on its diagram.
     */
    public List<com.clau.catenary.radio.TrackAntennaBlockEntity> antennas() {
        List<com.clau.catenary.radio.TrackAntennaBlockEntity> found = new ArrayList<>();
        for (var joined : com.clau.catenary.control.ControlNetworks.joined(level, worldPosition, CabinetBlock.SIGNALS))
            if (joined.block() instanceof com.clau.catenary.radio.TrackAntennaBlockEntity antenna && !found.contains(antenna))
                found.add(antenna);
        for (BlockEntity seen : com.clau.catenary.control.WiredLink.seen(this))
            if (seen instanceof com.clau.catenary.radio.TrackAntennaBlockEntity antenna && !found.contains(antenna))
                found.add(antenna);
        return found;
    }

    /** When the block is taken away, not when its chunk is put away: its working goes with it. */
    @Override
    public void remove() {
        super.remove();
        if (!(level instanceof ServerLevel server))
            return;
        Interlocking was = Interlockings.of(server).at(worldPosition);
        if (was != null)
            for (BlockPos pos : was.signals())
                if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof LineSignalBlockEntity signal && worldPosition.equals(signal.cabinet()))
                    signal.managedBy(null);
        Interlockings.of(server).remove(worldPosition);
        working = null;
    }

    // --- Saving and showing ---

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (clientPacket) {
            Interlocking now = working();
            if (now != null) {
                tag.putInt("Routes", now.plans().size());
                tag.putInt("Set", now.routesSet());
                tag.putInt("SignalCount", now.signals().size());
                tag.putInt("MachineCount", now.machines().size());
                tag.putInt("AutomaticCount", now.automaticCount());
            }
        } else if (kept != null)
            // Not taken over yet: it goes on being kept as it was.
            tag.merge(kept);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (clientPacket) {
            routeCount = tag.getInt("Routes");
            routesSet = tag.getInt("Set");
            signalCount = tag.getInt("SignalCount");
            machineCount = tag.getInt("MachineCount");
            automaticCount = tag.getInt("AutomaticCount");
        } else if (working == null && tag.contains("Signals")) {
            kept = new CompoundTag();
            for (String name : new String[]{"Signals", "Machines", "Asked", "Automatic"})
                if (tag.contains(name))
                    kept.put(name, tag.get(name).copy());
        }
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        if (!level.isClientSide)
            sendData();
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        supplyTooltip(tooltip);
        if (signalCount == 0)
            tooltip.add(cabinet("no_signals").withStyle(ChatFormatting.GOLD));
        tooltip.add(cabinet("objects", signalCount, machineCount).withStyle(ChatFormatting.GRAY));
        tooltip.add(cabinet("routes", routeCount, routesSet).withStyle(ChatFormatting.AQUA));
        tooltip.add(cabinet("working", automaticCount, signalCount - automaticCount).withStyle(ChatFormatting.GRAY));
        tooltip.add(cabinet("open").withStyle(ChatFormatting.DARK_GRAY));
        return true;
    }

    private static net.minecraft.network.chat.MutableComponent cabinet(String key, Object... args) {
        return Component.literal("     ").append(Component.translatable("powergrid_catenary.cabinet." + key, args));
    }
}
