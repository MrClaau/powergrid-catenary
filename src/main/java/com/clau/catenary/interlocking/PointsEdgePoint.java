package com.clau.catenary.interlocking;

import com.simibubi.create.Create;
import com.simibubi.create.content.trains.graph.DimensionPalette;
import com.simibubi.create.content.trains.graph.TrackGraph;
import com.simibubi.create.content.trains.signal.SingleBlockEntityEdgePoint;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;

import java.util.List;

/**
 * Where a switch machine is on the track graph: on the way into its fork. The switch itself is kept here too: which way
 * it lies, and what it is asked for. The track graph is saved with the world and is there whether the chunk of the
 * machine is loaded or not, so a switch keeps its way closed, and can be thrown from a signal manager, with nobody near
 * it. While its chunk is loaded the machine works it; while it is not, it is worked here as the machine would.
 */
public class PointsEdgePoint extends SingleBlockEntityEdgePoint {
    /** How long after its machine last worked it the machine is taken to be away, in ticks. */
    private static final int AWAY = 2;
    /** How often the fork is looked for again, in ticks. */
    private static final int LOCATE = 20;

    /** Whether its machine has ever told how it lies; a switch from before this was kept here has not, until its chunk is loaded once. */
    public boolean known;
    /** Where it lies now; while it moves, where it is going. */
    public Route.Setting lies = Route.Setting.NORMAL;
    /** How long it still takes to get there, in ticks. */
    public int moving;
    /** Whether its machine had its supply when it last worked. */
    public boolean powered;
    /** What it goes back to when no route holds it: what the wrench, the redstone or the cable of its machine say. */
    public Route.Setting rest = Route.Setting.NORMAL;

    /** What a signal manager with a route over it sets it to, and when it last said so. */
    private Route.Setting commanded;
    private long commandedAt = Long.MIN_VALUE;
    /** When its machine last worked it. */
    private long seen = Long.MIN_VALUE;
    private Junction junction;
    private long located = Long.MIN_VALUE, worked = Long.MIN_VALUE;

    /** From a signal manager, every tick while a route over it is set: nothing else can move it then. */
    public void command(Route.Setting setting, long now) {
        commanded = setting;
        commandedAt = now;
    }

    /** Whether a route holds it now. */
    public boolean locked(long now) {
        return commanded != null && now >= commandedAt && now - commandedAt <= 2;
    }

    /** What a route sets it to now, or {@code null} if none holds it. */
    public Route.Setting commanded(long now) {
        return locked(now) ? commanded : null;
    }

    /** From its machine, every tick that it works: how the switch is. */
    public void tell(Route.Setting lies, int moving, boolean powered, Route.Setting rest, long now) {
        if (!known || lies != this.lies || powered != this.powered || rest != this.rest || (moving > 0) != (this.moving > 0))
            Create.RAILWAYS.markTracksDirty();
        known = true;
        this.lies = lies;
        this.moving = moving;
        this.powered = powered;
        this.rest = rest;
        seen = now;
    }

    /** Whether its machine is not working it: its chunk is not loaded, or its blocks do not tick. */
    public boolean away(long now) {
        return now < seen || now - seen > AWAY;
    }

    /** The fork it works, or {@code null} if there is none near it. */
    public Junction junction(TrackGraph graph, long now) {
        if (junction == null || junction.graph() != graph || now < located || now - located >= LOCATE) {
            junction = edgeLocation == null ? null : Junction.find(graph, edgeLocation, position);
            located = now;
        }
        return junction;
    }

    /**
     * Works the switch in place of its machine, which is away: it goes over to what it is asked for in the time the
     * machine takes, if it had its supply and no train stands on it, and keeps the other way closed.
     */
    void work(ServerLevel level, TrackGraph graph, long now) {
        if (!known || blockEntityPos == null || worked == now)
            return;
        worked = now;
        Junction at = junction(graph, now);
        if (at == null) {
            Points.set(level, blockEntityPos, List.of());
            return;
        }
        if (moving > 0) {
            if (powered && --moving == 0)
                Create.RAILWAYS.markTracksDirty();
        } else {
            Route.Setting wanted = locked(now) ? commanded : rest;
            if (wanted != lies && powered && !Occupancy.takenUnloaded(level, new AABB(at.position(), at.position()).inflate(PointMachineBlockEntity.GUARD, 3, PointMachineBlockEntity.GUARD))) {
                lies = wanted;
                moving = PointMachineBlockEntity.THROW;
                Create.RAILWAYS.markTracksDirty();
            }
        }
        Points.close(level, blockEntityPos, at, lies, moving > 0);
    }

    @Override
    public void write(CompoundTag nbt, HolderLookup.Provider registries, DimensionPalette dimensions) {
        super.write(nbt, registries, dimensions);
        if (!known)
            return;
        nbt.putBoolean("Known", true);
        nbt.putBoolean("Reverse", lies == Route.Setting.REVERSE);
        nbt.putInt("Moving", moving);
        nbt.putBoolean("Powered", powered);
        nbt.putBoolean("RestReverse", rest == Route.Setting.REVERSE);
    }

    @Override
    public void read(CompoundTag nbt, HolderLookup.Provider registries, boolean migration, DimensionPalette dimensions) {
        super.read(nbt, registries, migration, dimensions);
        known = nbt.getBoolean("Known");
        lies = nbt.getBoolean("Reverse") ? Route.Setting.REVERSE : Route.Setting.NORMAL;
        moving = Math.clamp(nbt.getInt("Moving"), 0, PointMachineBlockEntity.THROW);
        powered = nbt.getBoolean("Powered");
        rest = nbt.getBoolean("RestReverse") ? Route.Setting.REVERSE : Route.Setting.NORMAL;
    }
}
