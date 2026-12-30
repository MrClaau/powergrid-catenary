package com.clau.catenary.interlocking;

import com.clau.catenary.PowerGridCatenary;
import com.simibubi.create.Create;
import com.simibubi.create.content.trains.graph.EdgePointType;
import com.simibubi.create.content.trains.graph.TrackEdge;
import com.simibubi.create.content.trains.graph.TrackGraph;
import com.simibubi.create.content.trains.graph.TrackNode;
import com.simibubi.create.content.trains.signal.SignalBoundary;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.Map;

/**
 * The signals and switch machines of a level as the track graph of Create has them. The graph is saved with the world
 * and is whole whatever chunks are loaded, so what is asked here is answered the same for a signal next to a player and
 * for one that nobody is near: where it stands on the track, which way it faces, and for a switch, its fork.
 */
public final class Marks {
    private Marks() {
    }

    /**
     * A signal on the track.
     * @param side which side of its boundary it is on: it faces the trains that run towards the node of that side
     */
    public record Signal(TrackGraph graph, SignalBoundary boundary, boolean side) {
        /** Whether the signal at {@code pos} is still there, on the same track. */
        boolean holds(BlockPos pos) {
            return Create.RAILWAYS.trackNetworks.get(graph.id) == graph && graph.getPoint(EdgePointType.SIGNAL, boundary.id) == boundary
                    && boundary.blockEntities.get(side).containsKey(pos);
        }

        /** The node its trains come from. */
        public TrackNode from() {
            return graph.locateNode(side ? boundary.edgeLocation.getFirst() : boundary.edgeLocation.getSecond());
        }

        /** The node its trains go to. */
        public TrackNode to() {
            return graph.locateNode(side ? boundary.edgeLocation.getSecond() : boundary.edgeLocation.getFirst());
        }
    }

    /** A switch machine: its block, its mark on the track and the fork it works. */
    public record Machine(BlockPos pos, TrackGraph graph, PointsEdgePoint point, Junction junction) {
    }

    /** The signal whose block is at {@code pos}, or {@code null} if the track has none there. */
    public static Signal signal(Level level, BlockPos pos) {
        for (TrackGraph graph : Create.RAILWAYS.sided(level).trackNetworks.values())
            for (SignalBoundary boundary : graph.getPoints(EdgePointType.SIGNAL))
                for (boolean side : new boolean[]{true, false})
                    if (boundary.blockEntities.get(side).containsKey(pos) && boundary.edgeLocation != null
                            && level.dimension().equals(boundary.edgeLocation.getFirst().getDimension()))
                        return new Signal(graph, boundary, side);
        return null;
    }

    /** How far along the edge from {@link Signal#from} to {@link Signal#to} a signal stands, or -1 if that edge is gone. */
    static double along(Signal signal) {
        TrackNode from = signal.from(), to = signal.to();
        var ways = from == null || to == null ? null : signal.graph().getConnectionsFrom(from);
        TrackEdge edge = ways == null ? null : ways.get(to);
        return edge == null ? -1 : signal.boundary().getLocationOn(edge);
    }

    /** The switch machines of a level that have a fork, by their block. */
    public static Map<BlockPos, Machine> machines(Level level) {
        Map<BlockPos, Machine> found = new HashMap<>();
        long now = level.getGameTime();
        for (TrackGraph graph : Create.RAILWAYS.sided(level).trackNetworks.values())
            for (PointsEdgePoint point : graph.getPoints(PowerGridCatenary.POINTS_POINT)) {
                if (point.getBlockEntityPos() == null || !level.dimension().equals(point.getBlockEntityDimension()))
                    continue;
                Junction junction = point.junction(graph, now);
                if (junction != null)
                    found.put(point.getBlockEntityPos(), new Machine(point.getBlockEntityPos(), graph, point, junction));
            }
        return found;
    }
}
