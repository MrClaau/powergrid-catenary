package com.clau.catenary.interlocking;

import com.clau.catenary.PowerGridCatenary;
import com.simibubi.create.Create;
import com.simibubi.create.content.trains.graph.TrackEdge;
import com.simibubi.create.content.trains.graph.TrackGraph;
import com.simibubi.create.content.trains.graph.TrackNode;
import com.simibubi.create.content.trains.graph.TrackNodeLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The ways that switch machines keep closed. Create, and Loconautics after it, ask {@link TrackEdge#canTravelTo} which
 * way a train can go on at a fork, both when they look for a route and when a train runs over it: a closed way is not
 * one, so every train, driven by hand or by a schedule, takes the way the switch is set to.
 * <p>
 * Each switch tells its closed way every tick: its machine while its chunk is loaded, and {@link PointsEdgePoint}, its
 * mark on the track graph, while it is not. So a train that runs where nobody is, as those of Create and the ones of
 * Loconautics on a schedule do, finds the switches as they were left or as a signal manager has set them since.
 */
public final class Points {
    /** From the fork to the next node of the way. */
    public record Closed(TrackNodeLocation fork, TrackNodeLocation next) {
    }

    private record Key(ResourceKey<Level> dimension, BlockPos pos) {
    }

    private record Told(List<Closed> closed, long when) {
    }

    /** How long what a switch told is kept after it stopped telling, in ticks: a machine that was taken away tells no more. */
    private static final int LINGER = 10;

    private static final Map<Key, Told> BY_MACHINE = new ConcurrentHashMap<>();
    private static final Map<TrackNodeLocation, BlockPos> MACHINES = new ConcurrentHashMap<>();

    private Points() {
    }

    /** What one machine keeps closed now; nothing if the list is empty. */
    public static void set(Level level, BlockPos machine, List<Closed> closed) {
        Key key = new Key(level.dimension(), machine.immutable());
        if (closed.isEmpty())
            BY_MACHINE.remove(key);
        else
            BY_MACHINE.put(key, new Told(List.copyOf(closed), level.getGameTime()));
    }

    /**
     * Closes the way of a fork that is not open, for the trains; while the switch throws, the way it comes from is
     * still the open one.
     */
    static void close(Level level, BlockPos machine, Junction junction, Route.Setting position, boolean moving) {
        Route.Setting open = moving ? other(position) : position;
        var shut = junction.branch(other(open));
        set(level, machine, List.of(new Closed(junction.fork().getLocation(), shut.next().getLocation())));
        machine(junction.fork().getLocation(), machine);
    }

    static Route.Setting other(Route.Setting setting) {
        return setting == Route.Setting.NORMAL ? Route.Setting.REVERSE : Route.Setting.NORMAL;
    }

    /** Which machine works a fork, so that a train can be told where it goes. */
    public static void machine(TrackNodeLocation fork, BlockPos machine) {
        MACHINES.put(fork, machine.immutable());
    }

    public static void forget(BlockPos machine) {
        MACHINES.values().removeIf(machine::equals);
    }

    public static BlockPos machineAt(TrackNodeLocation fork) {
        return MACHINES.get(fork);
    }

    /**
     * Every tick of a level, before its trains move: works the switches whose machines are away, and lets go of what
     * machines that are no longer there kept closed.
     */
    static void tick(ServerLevel level) {
        long now = level.getGameTime();
        for (TrackGraph graph : Create.RAILWAYS.trackNetworks.values())
            for (PointsEdgePoint point : graph.getPoints(PowerGridCatenary.POINTS_POINT))
                if (level.dimension().equals(point.getBlockEntityDimension()) && point.away(now))
                    point.work(level, graph, now);
        BY_MACHINE.entrySet().removeIf(told -> told.getKey().dimension().equals(level.dimension())
                && (now < told.getValue().when() || now - told.getValue().when() > LINGER));
    }

    /** While set, on this thread, every way is open: an interlocking that surveys the track sees all of them. */
    private static final ThreadLocal<Boolean> SURVEYING = ThreadLocal.withInitial(() -> false);

    static void surveying(boolean on) {
        SURVEYING.set(on);
    }

    /** Whether a train going along one edge can go on to the next. */
    public static boolean closed(TrackEdge from, TrackEdge to) {
        if (BY_MACHINE.isEmpty() || SURVEYING.get())
            return false;
        TrackNode fork = from.node2, next = to.node2;
        if (fork == null || next == null)
            return false;
        var forkAt = fork.getLocation();
        var nextAt = next.getLocation();
        for (var told : BY_MACHINE.values())
            for (var closed : told.closed())
                if (closed.fork.equals(forkAt) && closed.next.equals(nextAt))
                    return true;
        return false;
    }
}
