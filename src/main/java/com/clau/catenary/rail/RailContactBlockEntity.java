package com.clau.catenary.rail;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.contact.Frame;
import com.clau.catenary.contact.Readout;
import com.clau.catenary.contact.SlidingContact;
import com.clau.catenary.contact.Tap;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import it.unimi.dsi.fastutil.longs.LongIterator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Connects to the rail bonds around it, with the resistance of the rail in between.
 * <p>
 * The rails are taken as one straight conductor: the distance is measured through the air and it is not checked that
 * the track really leads to the bond.
 */
public class RailContactBlockEntity extends ElectricBlockEntity implements IHaveGoggleInformation {
    /** How far below the block the track may be. */
    private static final int TRACK_REACH = 3;
    private static final double MAX_DISTANCE = 1024;
    private static final double OHMS_PER_BLOCK = 0.0002;
    private static final double CONTACT_RESISTANCE = 0.02;

    /** How far along a train a pantograph looks for its return to the rails. */
    private static final double TRAIN_LENGTH = 64;

    private static final Map<Level, Set<RailContactBlockEntity>> LOADED = new WeakHashMap<>();

    private static final int MAX_BONDS = 12;

    /** How far across the track may be, where Create left no track blocks. */
    private static final double SIDE_REACH = 1.5;
    private static final int SEARCH_EVERY = 4;

    private List<TrackPiece> curves = List.of();
    private long searched = -1000;

    private final SlidingContact contact;
    private final Map<BlockPos, SlidingContact> further = new HashMap<>();
    private final Readout readout = new Readout();

    public RailContactBlockEntity(BlockPos pos, BlockState state) {
        super(PowerGridCatenary.RAIL_CONTACT_BE.get(), pos, state);
        contact = new SlidingContact(pos, 0);
        setLazyTickRate(5);
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(1);
    }

    public boolean isConnected() {
        return contact.isConnected();
    }

    /**
     * The potential of the rails as a train sees it, which is what a voltage on board is measured against: a substation
     * behind a transformer has no connection to ground. Without a rail contact nearby it is that of the ground.
     */
    public static double railVoltage(Level level, Vec3 at) {
        double nearest = TRAIN_LENGTH * TRAIN_LENGTH;
        double voltage = 0;
        for (var rail : LOADED.getOrDefault(level, Set.of())) {
            if (!rail.isConnected())
                continue;
            double distance = rail.frame().base().distanceToSqr(at);
            if (distance < nearest) {
                nearest = distance;
                voltage = rail.voltage();
            }
        }
        return voltage;
    }

    private double voltage() {
        var node = electricBehaviour.getTerminal(0);
        return node == null ? 0 : node.getVoltage();
    }

    private Frame frame() {
        return Frame.of(level, worldPosition, getBlockState().getValue(HorizontalElectricBlock.HORIZONTAL_FACING));
    }

    @Override
    public void tick() {
        super.tick();
        if (level instanceof ServerLevel server) {
            LOADED.computeIfAbsent(level, l -> Collections.newSetFromMap(new WeakHashMap<>())).add(this);
            updateContact(server);
        }
    }

    private void updateContact(ServerLevel server) {
        Frame frame = frame();
        Vec3 here = frame.base();
        List<BlockPos> bonds = isOverTrack(frame) ? bondsNear(server, here) : new ArrayList<>();
        if (bonds.isEmpty()) {
            disconnect();
            return;
        }
        BlockPos nearest = bonds.removeFirst();
        // Current also flows to the first bond the other way along the line.
        Vec3 to = Vec3.atCenterOf(nearest).subtract(here);
        BlockPos opposite = bonds.stream().filter(pos -> Vec3.atCenterOf(pos).subtract(here).dot(to) < 0).findFirst().orElse(null);
        bonds.remove(opposite);

        double distance = to.length();
        var first = new BlockWireEndpoint(nearest, 0);
        if (opposite == null) {
            contact.connect(level, first, (float) (distance * OHMS_PER_BLOCK + CONTACT_RESISTANCE), null, 0);
        } else {
            double length = distance + Vec3.atCenterOf(opposite).distanceTo(here);
            Tap tap = Tap.at(distance / length, length * OHMS_PER_BLOCK, CONTACT_RESISTANCE);
            contact.connect(level, first, tap.toStart(), new BlockWireEndpoint(opposite, 0), tap.toEnd());
        }

        // The substation that feeds the train need not be one of these two: where the line bends back, another one is
        // nearer through the air. The rails lead to all of them.
        further.entrySet().removeIf(entry -> {
            if (bonds.contains(entry.getKey()))
                return false;
            entry.getValue().disconnect(level);
            return true;
        });
        for (BlockPos pos : bonds)
            further.computeIfAbsent(pos, p -> new SlidingContact(worldPosition, 0)).connect(level, new BlockWireEndpoint(pos, 0),
                    (float) (Vec3.atCenterOf(pos).distanceTo(here) * OHMS_PER_BLOCK + CONTACT_RESISTANCE), null, 0);
    }

    private void disconnect() {
        contact.disconnect(level);
        further.values().forEach(link -> link.disconnect(level));
        further.clear();
    }

    private double current() {
        return contact.current() + further.values().stream().mapToDouble(SlidingContact::current).sum();
    }

    /** The bonds that can be reached, the nearest one first. */
    private List<BlockPos> bondsNear(ServerLevel server, Vec3 here) {
        List<BlockPos> bonds = new ArrayList<>();
        for (LongIterator it = RailBonds.of(server).positions().iterator(); it.hasNext(); ) {
            BlockPos pos = BlockPos.of(it.nextLong());
            // An unloaded bond keeps its node only while the wires on it are part of a larger circuit.
            if (Vec3.atCenterOf(pos).distanceTo(here) < MAX_DISTANCE && new BlockWireEndpoint(pos, 0).getNode(level) != null)
                bonds.add(pos);
        }
        bonds.sort(Comparator.comparingDouble(pos -> Vec3.atCenterOf(pos).distanceToSqr(here)));
        return bonds.size() > MAX_BONDS ? new ArrayList<>(bonds.subList(0, MAX_BONDS)) : bonds;
    }

    private boolean isOverTrack(Frame frame) {
        for (double down = 0.25; down <= TRACK_REACH; down += 0.5)
            for (int side = -1; side <= 1; side++)
                if (Tracks.isTrack(level, BlockPos.containing(frame.at(0, -down, side))))
                    return true;
        // Curves have their invisible track blocks only where there was room for them. The curves found last time are
        // checked every tick, looking for them again costs more.
        Vec3 here = frame.base();
        if (curves.stream().anyMatch(piece -> Tracks.passes(piece, here, SIDE_REACH, TRACK_REACH + 0.5, 0.5)))
            return true;
        long now = level.getGameTime();
        if (now - searched < SEARCH_EVERY)
            return false;
        searched = now;
        curves = Tracks.piecesNear(level, here, SIDE_REACH, TRACK_REACH + 0.5, 0.5);
        return !curves.isEmpty();
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        if (level.isClientSide)
            return;
        if (readout.set(contact.isConnected(), voltage(), current()))
            sendData();
    }

    @Override
    public void invalidate() {
        if (level != null && !level.isClientSide) {
            LOADED.getOrDefault(level, new HashSet<>()).remove(this);
            disconnect();
        }
        super.invalidate();
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (clientPacket)
            readout.write(tag);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (clientPacket)
            readout.read(tag);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        readout.addTo(tooltip, getBlockState().getBlock().getName());
        return true;
    }
}
