package com.clau.catenary.interlocking;

import com.simibubi.create.content.trains.graph.TrackGraph;
import com.simibubi.create.content.trains.graph.TrackNode;
import com.simibubi.create.content.trains.graph.TrackNodeLocation;
import net.createmod.catnip.data.Couple;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * A fork of the track graph of Create: a node with three ways out, one of them the trunk and the other two the ways a
 * train coming from the trunk can take. Which is which, and which one goes to the left, is worked out from the shape of
 * the track, as a driver coming from the trunk sees it.
 * @param normal the way that goes on straightest, which the switch is set to normally
 */
public record Junction(TrackGraph graph, TrackNode fork, TrackNode trunk, Branch normal, Branch reverse) {
    public record Branch(TrackNode next, Route route) {
    }

    /** How far along each way it looks to see where it goes, in blocks. */
    private static final double LOOK = 6;

    /** How far along the track it looks for the fork, in blocks. */
    public static final double REACH = 48;

    /**
     * The nearest fork from a point of an edge, going either way. Create puts nodes of its own along a plain track,
     * as where a curve leaves straight track some blocks after the block it was laid from, so it goes on over them.
     * @return {@code null} if there is none near
     */
    public static Junction find(TrackGraph graph, Couple<TrackNodeLocation> edge, double position) {
        TrackNode first = graph.locateNode(edge.getFirst()), second = graph.locateNode(edge.getSecond());
        if (first == null || second == null)
            return null;
        var along = graph.getConnectionsFrom(first).get(second);
        double length = along != null ? along.getLength() : 1;
        Junction best = null;
        double nearest = Double.MAX_VALUE;
        for (int side = 0; side < 2; side++) {
            TrackNode previous = side == 0 ? second : first, current = side == 0 ? first : second;
            double distance = side == 0 ? position : length - position;
            for (int step = 0; step < 32 && distance <= REACH; step++) {
                var ways = graph.getConnectionsFrom(current);
                if (ways == null)
                    break;
                if (ways.size() == 3) {
                    if (distance < nearest) {
                        Junction found = of(graph, current);
                        if (found != null) {
                            best = found;
                            nearest = distance;
                        }
                    }
                    break;
                }
                if (ways.size() != 2)
                    break;
                TrackNode next = null;
                for (var way : ways.entrySet())
                    if (way.getKey() != previous)
                        next = way.getKey();
                if (next == null)
                    break;
                distance += ways.get(next).getLength();
                previous = current;
                current = next;
            }
        }
        return best;
    }

    public static Junction of(TrackGraph graph, TrackNode fork) {
        Map<TrackNode, com.simibubi.create.content.trains.graph.TrackEdge> ways = graph.getConnectionsFrom(fork);
        if (ways == null || ways.size() != 3)
            return null;
        Vec3 at = fork.getLocation().getLocation();
        List<TrackNode> nexts = new ArrayList<>();
        List<Vec3> looks = new ArrayList<>();
        for (var way : ways.entrySet()) {
            var edge = way.getValue();
            double t = Math.min(1, LOOK / Math.max(edge.getLength(), 1e-6));
            Vec3 look = flat(edge.getPosition(graph, t).subtract(at));
            if (look == null)
                return null;
            nexts.add(way.getKey());
            looks.add(look);
        }
        // The trunk goes off the other way from both branches.
        int trunk = 0;
        double worst = Double.MAX_VALUE;
        for (int i = 0; i < 3; i++) {
            double sum = 0;
            for (int j = 0; j < 3; j++)
                if (j != i)
                    sum += looks.get(i).dot(looks.get(j));
            if (sum < worst) {
                worst = sum;
                trunk = i;
            }
        }
        Vec3 ahead = looks.get(trunk).reverse();
        int a = trunk == 0 ? 1 : 0, b = trunk == 2 ? 1 : 2;
        double sideA = side(ahead, looks.get(a)), sideB = side(ahead, looks.get(b));
        // The straighter one is the normal way.
        if (Math.abs(sideB) < Math.abs(sideA)) {
            int swap = a;
            a = b;
            b = swap;
            double s = sideA;
            sideA = sideB;
            sideB = s;
        }
        Route normal = Math.abs(sideA) < 0.2 || Math.signum(sideA) == Math.signum(sideB) && Math.abs(sideA) < Math.abs(sideB) - 0.1
                ? Route.STRAIGHT : sideA > 0 ? Route.RIGHT : Route.LEFT;
        Route reverse = sideB > 0 ? Route.RIGHT : Route.LEFT;
        if (normal != Route.STRAIGHT && normal == reverse)
            normal = Route.STRAIGHT;
        return new Junction(graph, fork, nexts.get(trunk), new Branch(nexts.get(a), normal), new Branch(nexts.get(b), reverse));
    }

    /** Which side of the way ahead a direction goes to: more than 0 is the right, as a driver looking ahead sees it. */
    private static double side(Vec3 ahead, Vec3 look) {
        return ahead.x * look.z - ahead.z * look.x;
    }

    private static Vec3 flat(Vec3 v) {
        Vec3 flat = new Vec3(v.x, 0, v.z);
        return flat.lengthSqr() < 1e-6 ? null : flat.normalize();
    }

    public Branch branch(Route.Setting setting) {
        return setting == Route.Setting.NORMAL ? normal : reverse;
    }

    public Vec3 position() {
        return fork.getLocation().getLocation();
    }
}
