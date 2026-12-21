package com.clau.catenary.interlocking;

import com.simibubi.create.content.trains.graph.TrackEdge;
import com.simibubi.create.content.trains.graph.TrackNode;
import com.simibubi.create.content.trains.graph.TrackNodeLocation;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The ways that switch machines keep closed. Create, and Loconautics after it, ask {@link TrackEdge#canTravelTo} which
 * way a train can go on at a fork, both when they look for a route and when a train runs over it: a closed way is not
 * one, so every train, driven by hand or by a schedule, takes the way the switch is set to.
 */
public final class Points {
    /** From the fork to the next node of the way. */
    public record Closed(TrackNodeLocation fork, TrackNodeLocation next) {
    }

    private static final Map<Object, List<Closed>> BY_MACHINE = new ConcurrentHashMap<>();

    private Points() {
    }

    /** What one machine keeps closed now; nothing if the list is empty. */
    public static void set(Object machine, List<Closed> closed) {
        if (closed.isEmpty())
            BY_MACHINE.remove(machine);
        else
            BY_MACHINE.put(machine, List.copyOf(closed));
    }

    /** Whether a train going along one edge can go on to the next. */
    public static boolean closed(TrackEdge from, TrackEdge to) {
        if (BY_MACHINE.isEmpty())
            return false;
        TrackNode fork = from.node2, next = to.node2;
        if (fork == null || next == null)
            return false;
        var forkAt = fork.getLocation();
        var nextAt = next.getLocation();
        for (var list : BY_MACHINE.values())
            for (var closed : list)
                if (closed.fork.equals(forkAt) && closed.next.equals(nextAt))
                    return true;
        return false;
    }
}
