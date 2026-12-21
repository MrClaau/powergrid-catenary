package com.clau.catenary.interlocking;

import com.simibubi.create.content.trains.graph.TrackEdge;
import com.simibubi.create.content.trains.graph.TrackGraph;
import com.simibubi.create.content.trains.graph.TrackNode;
import com.simibubi.create.content.trains.signal.SignalBoundary;
import com.simibubi.create.content.trains.signal.TrackEdgePoint;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Walks the track from a signal, the way the trains it stops go, to find the routes it can give: every way through the
 * forks whose switch machines one interlocking works, as far as the next signal for the same way. The forks that it
 * does not work are taken as they are set.
 */
public final class Survey {
    /**
     * A route: from a signal to the next one, through switches set one way or the other.
     * @param junction whether tracks part or meet on the way, so that other trains can get in it
     * @param beyond the block after its end, where the train goes next; {@code null} at the end of the track
     * @param path the pieces of track it runs over, in order
     */
    public record Plan(BlockPos origin, BlockPos destination, List<Need> needs, UUID entry, Set<UUID> groups, double length,
                       boolean junction, UUID beyond, TrackGraph graph, List<Step> path) {
        /** The same route, found again: from the same signal, through the same switches set the same way. */
        public String key() {
            StringBuilder key = new StringBuilder(origin.toShortString());
            for (Need need : needs)
                key.append('|').append(need.machine().toShortString()).append(need.setting().ordinal());
            return key.toString();
        }
    }

    /**
     * That a switch machine has to be set one way.
     * @param route where the train goes there, as its driver sees it; {@link Route#OFF} if it comes from a branch and has no choice
     */
    public record Need(BlockPos machine, Route.Setting setting, Route route) {
    }

    /** A piece of an edge of the track graph, from one place on it to another. */
    public record Step(TrackNode from, TrackNode to, double start, double end) {
    }

    /** How far it walks before it gives up finding the next signal, in blocks. */
    private static final double REACH = 1024;
    /** How many routes it gives from one signal at most. */
    private static final int MOST = 16;

    private Survey() {
    }

    /**
     * @param start where the signal stands on the track: the edge the way of its arrow, and how far along it
     * @param own the signal's own boundary, which the walk starts on
     * @param machines the switch machines of the interlocking, by the fork each one works
     */
    public static List<Plan> from(Level level, BlockPos origin, TrackGraph graph, TrackNode from, TrackNode to, double position,
                                  SignalBoundary own, Map<TrackNode, PointMachineBlockEntity> machines) {
        List<Plan> plans = new ArrayList<>();
        Set<UUID> groups = new LinkedHashSet<>();
        UUID first = own.getGroup(to);
        if (first != null)
            groups.add(first);
        Points.surveying(true);
        try {
            walk(graph, to, from, to, position, own, machines, origin, new ArrayList<>(), groups, 0, plans, new LinkedHashSet<>(), false, new ArrayList<>());
        } finally {
            Points.surveying(false);
        }
        return plans;
    }

    private static void walk(TrackGraph graph, TrackNode start, TrackNode a, TrackNode b, double position, SignalBoundary own,
                             Map<TrackNode, PointMachineBlockEntity> machines, BlockPos origin, List<Need> needs, Set<UUID> groups,
                             double travelled, List<Plan> plans, Set<TrackEdge> seen, boolean junctions, List<Step> path) {
        while (plans.size() < MOST) {
            TrackEdge edge = graph.getConnectionsFrom(a) == null ? null : graph.getConnectionsFrom(a).get(b);
            if (edge == null || !seen.add(edge))
                return;
            // The signals along this piece, in the order the train meets them.
            List<TrackEdgePoint> points = new ArrayList<>(edge.getEdgeData().getPoints());
            points.sort(Comparator.comparingDouble(p -> p.getLocationOn(edge)));
            for (TrackEdgePoint point : points) {
                double at = point.getLocationOn(edge);
                if (!(point instanceof SignalBoundary boundary) || boundary == own || at <= position + 0.25)
                    continue;
                var facing = boundary.blockEntities.get(boundary.isPrimary(b));
                if (!facing.isEmpty()) {
                    path.add(new Step(a, b, position, at));
                    plans.add(new Plan(origin, facing.keySet().iterator().next(), List.copyOf(needs), own.getGroup(start), Set.copyOf(groups), travelled + at - position,
                            junctions, boundary.getGroup(b), graph, List.copyOf(path)));
                    return;
                }
                UUID next = boundary.getGroup(b);
                if (next != null)
                    groups.add(next);
            }
            path.add(new Step(a, b, position, edge.getLength()));
            travelled += edge.getLength() - position;
            if (travelled > REACH) {
                plans.add(new Plan(origin, null, List.copyOf(needs), own.getGroup(start), Set.copyOf(groups), travelled, junctions, null, graph, List.copyOf(path)));
                return;
            }
            Map<TrackNode, TrackEdge> ways = graph.getConnectionsFrom(b);
            List<TrackNode> on = new ArrayList<>();
            if (ways != null)
                for (var way : ways.entrySet())
                    if (way.getKey() != a && edge.canTravelTo(way.getValue()))
                        on.add(way.getKey());
            if (on.isEmpty()) {
                // The end of the track.
                plans.add(new Plan(origin, null, List.copyOf(needs), own.getGroup(start), Set.copyOf(groups), travelled, junctions, null, graph, List.copyOf(path)));
                return;
            }
            junctions |= ways.size() > 2;
            PointMachineBlockEntity machine = machines.get(b);
            Junction junction = machine == null ? null : machine.junction();
            if (on.size() > 1) {
                if (junction == null) {
                    // A fork it does not work: the train goes where it is set to.
                    TrackNode open = null;
                    Points.surveying(false);
                    for (TrackNode next : on)
                        if (!Points.closed(edge, ways.get(next)))
                            open = next;
                    Points.surveying(true);
                    if (open == null)
                        return;
                    a = b;
                    b = open;
                    position = 0;
                    continue;
                }
                // The normal way always first, so that the routes keep their order.
                for (Route.Setting setting : Route.Setting.values()) {
                    TrackNode next = junction.branch(setting).next();
                    if (!on.contains(next))
                        continue;
                    List<Need> more = new ArrayList<>(needs);
                    more.add(new Need(machine.getBlockPos(), setting, junction.branch(setting).route()));
                    walk(graph, start, b, next, 0, own, machines, origin, more, new LinkedHashSet<>(groups), travelled, plans, new LinkedHashSet<>(seen), junctions, new ArrayList<>(path));
                }
                return;
            }
            // Through a fork from one of its branches: the switch has to lie for the branch the train comes from.
            if (junction != null && ways.size() == 3) {
                Route.Setting setting = a == junction.normal().next() ? Route.Setting.NORMAL
                        : a == junction.reverse().next() ? Route.Setting.REVERSE : null;
                if (setting != null) {
                    needs = new ArrayList<>(needs);
                    needs.add(new Need(machine.getBlockPos(), setting, Route.OFF));
                }
            }
            a = b;
            b = on.getFirst();
            position = 0;
        }
    }
}
