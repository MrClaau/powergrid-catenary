package com.clau.catenary.interlocking;

import com.simibubi.create.Create;
import com.simibubi.create.content.trains.entity.TravellingPoint;
import com.simibubi.create.content.trains.graph.TrackEdge;
import com.simibubi.create.content.trains.graph.TrackGraph;
import com.simibubi.create.content.trains.graph.TrackNode;
import com.simibubi.create.content.trains.signal.SignalBoundary;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Where the trains of a level are, which way each one goes, and which signal each one comes to next: what a dispatcher
 * sees on the track diagram, and what the automatic working of a cabinet goes by. A train that stands still is taken to
 * go on the way it last went.
 */
final class Traffic {
    /** How long a look at the trains is good for, in ticks. */
    private static final int KEEP = 5;
    /** How far ahead of a train it looks for its next signal, in blocks. */
    private static final double REACH = 1024;
    /** How far the way of a train is told on a diagram, in blocks. */
    private static final double LEAD = 160;

    /** A place of a train on the track. */
    record Place(TrackGraph graph, TravellingPoint point) {
        Vec3 position() {
            return point.edge.getPosition(graph, Math.clamp(point.position / Math.max(point.edge.getLength(), 1e-6), 0, 1));
        }
    }

    /**
     * What a train is doing by its schedule.
     * @param stop which of its stops it is going to or waiting at, from 1
     * @param bound the station it is going to or waiting at, or "" if that is not known
     * @param doing "transit", "waiting" at a station, "held" at a signal, "starting", "paused" or "done"
     */
    record Service(int stop, int stops, String bound, String doing) {
    }

    /** A whole train, whatever mod it is of. @param cars how many vehicles it is made of @param service {@code null} without a schedule */
    record Body(UUID id, String name, List<Place> places, int cars, Service service) {
    }

    /** The next signal of a train: the one that stops it, and how far it is. */
    record Ahead(BlockPos signal, double distance) {
    }

    /**
     * @param heading the way it goes, flat and of length 1, or {@code null} if it has not moved since the world was loaded
     * @param ahead the signals it may come to next: one, or one each way while its heading is not known
     */
    record Sight(UUID id, String name, Vec3 at, Vec3 heading, double speed, List<Ahead> ahead, List<Place> places, int cars, Service service) {
    }

    /**
     * A train on the diagram, as the panel of a signal box shows one: in the middle of the section its front is in. It
     * stands still there and steps on to the next section; how far along its section it is, the panel does not show.
     * @param x where it stands, in cells
     * @param dx the way it goes there, of length 1, or 0 if it is not known
     * @param ahead the way it goes on from there, as far as it is known: each x and y, in cells
     */
    record Shown(double x, double y, double dx, double dy, List<double[]> ahead) {
    }

    /** A train before it is known which others share its berth. */
    private record Found(Schematic.Berth berth, boolean known, double[] here, List<double[]> beyond) {
    }

    /** A piece of track that a train goes over next, from one place on it to another. */
    private interface Piece {
        void add(TrackNode from, TrackNode to, double start, double end);
    }

    /** When it last looked, or -1. */
    private long looked = -1;
    private List<Sight> sights = List.of();
    private final Map<UUID, Vec3> last = new HashMap<>(), headings = new HashMap<>();

    private static final Map<ServerLevel, Traffic> LEVELS = new WeakHashMap<>();

    private Traffic() {
    }

    static List<Sight> of(ServerLevel level) {
        Traffic traffic = LEVELS.computeIfAbsent(level, l -> new Traffic());
        long now = level.getGameTime();
        if (traffic.looked < 0 || now - traffic.looked >= KEEP || now < traffic.looked) {
            traffic.look(level, traffic.looked < 0 ? KEEP : Math.max(1, now - traffic.looked));
            traffic.looked = now;
        }
        return traffic.sights;
    }

    private void look(ServerLevel level, long ticks) {
        List<Body> bodies = new ArrayList<>(ofCreate(level));
        if (ModList.get().isLoaded("loconautics"))
            bodies.addAll(LoconauticsTraffic.of(level));
        List<Sight> found = new ArrayList<>();
        for (Body body : bodies) {
            // How far each end has gone is the same for a whole train: the first place tells it.
            Vec3 first = body.places().getFirst().position(), before = last.put(body.id(), first);
            Vec3 moved = before == null ? Vec3.ZERO : first.subtract(before).multiply(1, 0, 1);
            double speed = moved.length() / ticks;
            if (speed > 0.002 && speed < 8)
                headings.put(body.id(), moved.normalize());
            Vec3 heading = headings.get(body.id());
            Place front = front(body.places(), heading);
            List<Ahead> ahead = new ArrayList<>(2);
            TravellingPoint point = front.point();
            double along = point.edge.getDirectionAt(point.position).multiply(1, 0, 1).dot(heading == null ? Vec3.ZERO : heading);
            if (along >= 0)
                next(front.graph(), point.node1, point.node2, point.position, ahead);
            if (along < 0 || heading == null)
                next(front.graph(), point.node2, point.node1, point.edge.getLength() - point.position, ahead);
            found.add(new Sight(body.id(), body.name(), front.position(), heading, speed, List.copyOf(ahead), body.places(), body.cars(), body.service()));
        }
        Set<UUID> here = new java.util.HashSet<>();
        bodies.forEach(b -> here.add(b.id()));
        last.keySet().retainAll(here);
        headings.keySet().retainAll(here);
        sights = List.copyOf(found);
    }

    private static Place front(List<Place> places, Vec3 heading) {
        Place front = places.getFirst();
        if (heading != null)
            for (Place place : places)
                if (place.position().subtract(front.position()).dot(heading) > 0)
                    front = place;
        return front;
    }

    /**
     * Where each of the trains is shown on a diagram, in their order; {@code null} for one that is not on it. Trains that
     * are in the same section stand along it in the order they are in on the track.
     */
    static List<Shown> shown(ServerLevel level, List<Sight> trains, Schematic diagram) {
        List<Found> found = new ArrayList<>();
        Map<Object, List<Found>> berths = new HashMap<>();
        for (Sight train : trains) {
            Found one = find(level, train, diagram);
            found.add(one);
            if (one != null && one.berth != null)
                berths.computeIfAbsent(one.berth.key(), k -> new ArrayList<>()).add(one);
        }
        for (List<Found> sharing : berths.values())
            sharing.sort(java.util.Comparator.comparingDouble(one -> one.berth.at));
        List<Shown> shown = new ArrayList<>();
        for (Found one : found) {
            if (one == null) {
                shown.add(null);
                continue;
            }
            double[] here = one.here;
            List<double[]> ahead = one.beyond;
            if (one.berth != null) {
                List<Found> sharing = berths.get(one.berth.key());
                int place = sharing.indexOf(one), of = sharing.size();
                here = one.berth.stand(place, of);
                if (one.known) {
                    ahead = new ArrayList<>(one.berth.lead(place, of));
                    if (one.berth.cutAhead() && !one.beyond.isEmpty())
                        ahead.add(Schematic.BREAK);
                    ahead.addAll(one.beyond);
                }
            }
            shown.add(new Shown(here[0], here[1], one.known ? here[2] : 0, one.known ? here[3] : 0, ahead));
        }
        return shown;
    }

    private static Found find(ServerLevel level, Sight train, Schematic diagram) {
        List<Place> places = train.places().stream().filter(p -> p.point().edge != null && p.point().node1 != null && p.point().node2 != null
                && diagram.has(p.point().node1, p.point().node2)).toList();
        if (places.isEmpty())
            return null;
        Place front = front(places, train.heading());
        TravellingPoint point = front.point();
        boolean known = train.heading() != null;
        boolean forwards = !known || point.edge.getDirectionAt(point.position).multiply(1, 0, 1).dot(train.heading()) >= 0;
        TrackNode from = forwards ? point.node1 : point.node2, to = forwards ? point.node2 : point.node1;
        double position = forwards ? point.position : point.edge.getLength() - point.position;
        Schematic.Berth berth = diagram.berth(from, to, position);
        // Track whose section is not known: where it is on the line of it.
        double[] here = berth == null ? diagram.at(from, to, position) : null;
        if (berth == null && here == null)
            return null;
        List<double[]> beyond = new ArrayList<>();
        if (known && berth != null) {
            Schematic.Trail trail = diagram.trail(berth, beyond);
            follow(level, front.graph(), from, to, position, trail::add);
        } else if (known)
            follow(level, front.graph(), from, to, position, (a, b, start, end) -> diagram.path(a, b, start, end, beyond));
        return new Found(berth, known, here, beyond);
    }

    /** Tells the track from a place on an edge on, as the switches lie, up to a signal at stop. @return how far that is */
    private static double follow(ServerLevel level, TrackGraph graph, TrackNode a, TrackNode b, double position, Piece into) {
        double gone = 0;
        while (gone < LEAD) {
            var from = graph.getConnectionsFrom(a);
            TrackEdge edge = from == null ? null : from.get(b);
            if (edge == null)
                return gone;
            double length = Math.max(edge.getLength(), 1e-6), end = Math.min(length, position + LEAD - gone);
            for (var point : edge.getEdgeData().getPoints())
                if (point instanceof SignalBoundary boundary) {
                    double here = point.getLocationOn(edge);
                    for (BlockPos signal : boundary.blockEntities.get(boundary.isPrimary(b)).keySet())
                        if (here >= position && here < end && stops(level, boundary, signal))
                            end = here;
                }
            into.add(a, b, position, end);
            gone += end - position;
            if (end < length)
                return gone;
            var ways = graph.getConnectionsFrom(b);
            TrackNode open = null;
            if (ways != null)
                for (var way : ways.entrySet())
                    if (way.getKey() != a && edge.canTravelTo(way.getValue())) {
                        if (open != null)
                            return gone;
                        open = way.getKey();
                    }
            if (open == null)
                return gone;
            a = b;
            b = open;
            position = 0;
        }
        return gone;
    }

    private static boolean stops(ServerLevel level, SignalBoundary boundary, BlockPos signal) {
        if (level.isLoaded(signal) && level.getBlockEntity(signal) instanceof com.clau.catenary.signal.LineSignalBlockEntity light)
            return light.aspect() == com.clau.catenary.signal.Aspect.STOP || light.aspect() == com.clau.catenary.signal.Aspect.OFF;
        return boundary.getStateFor(signal) == com.simibubi.create.content.trains.signal.SignalBlockEntity.SignalState.RED;
    }

    private static List<Body> ofCreate(ServerLevel level) {
        List<Body> bodies = new ArrayList<>();
        boolean loconautics = ModList.get().isLoaded("loconautics");
        for (var train : Create.RAILWAYS.trains.values()) {
            // Loconautics shows each of its trains to Create as one of Create: that one is told of with the others.
            if (train.graph == null || train.carriages == null || train.derailed || loconautics && LoconauticsTraffic.isShadow(train))
                continue;
            List<Place> places = new ArrayList<>();
            for (var carriage : train.carriages)
                for (var point : new TravellingPoint[]{carriage.getLeadingPoint(), carriage.getTrailingPoint()})
                    add(level, train.graph, point, places);
            if (!places.isEmpty())
                bodies.add(new Body(train.id, train.name.getString(), places, train.carriages.size(), service(train)));
        }
        return bodies;
    }

    /** What a train of Create is doing by its schedule, or {@code null} if it has none. */
    private static Service service(com.simibubi.create.content.trains.entity.Train train) {
        var runtime = train.runtime;
        var schedule = runtime == null ? null : runtime.getSchedule();
        if (schedule == null || schedule.entries.isEmpty())
            return null;
        var to = train.navigation == null ? null : train.navigation.destination;
        var here = train.getCurrentStation();
        String doing = runtime.completed ? "done" : runtime.paused ? "paused" : to != null ? train.navigation.waitingForSignal != null ? "held" : "transit"
                : here != null ? "waiting" : "starting";
        int stops = schedule.entries.size();
        return new Service(Math.clamp(runtime.currentEntry + 1, 1, stops), stops, to != null ? to.name : here != null ? here.name : "", doing);
    }

    static void add(ServerLevel level, TrackGraph graph, TravellingPoint point, List<Place> places) {
        if (graph != null && point != null && point.edge != null && point.node1 != null && point.node2 != null
                && level.dimension().equals(point.node1.getLocation().getDimension()) && !point.edge.isInterDimensional())
            places.add(new Place(graph, point));
    }

    /** Follows the track from a place on an edge, as the switches lie, to the first signal for that way. */
    private static void next(TrackGraph graph, TrackNode a, TrackNode b, double position, List<Ahead> into) {
        double travelled = -position;
        for (int i = 0; i < 256 && travelled < REACH; i++) {
            var from = graph.getConnectionsFrom(a);
            TrackEdge edge = from == null ? null : from.get(b);
            if (edge == null)
                return;
            BlockPos nearest = null;
            double at = Double.MAX_VALUE;
            for (var point : edge.getEdgeData().getPoints())
                if (point instanceof SignalBoundary boundary) {
                    double here = point.getLocationOn(edge);
                    var facing = boundary.blockEntities.get(boundary.isPrimary(b));
                    if (here >= position && here < at && !facing.isEmpty()) {
                        nearest = facing.keySet().iterator().next();
                        at = here;
                    }
                }
            if (nearest != null) {
                into.add(new Ahead(nearest, travelled + at));
                return;
            }
            travelled += edge.getLength();
            var ways = graph.getConnectionsFrom(b);
            if (ways == null)
                return;
            TrackNode open = null;
            for (var way : ways.entrySet())
                if (way.getKey() != a && edge.canTravelTo(way.getValue())) {
                    if (open != null)
                        return;
                    open = way.getKey();
                }
            if (open == null)
                return;
            a = b;
            b = open;
            position = 0;
        }
    }
}
