package com.clau.catenary.interlocking;

import com.clau.catenary.signal.LineSignalBlockEntity;
import com.clau.catenary.signal.LinesideBlockEntity;
import com.simibubi.create.Create;
import com.simibubi.create.content.trains.graph.EdgePointType;
import com.simibubi.create.content.trains.graph.TrackEdge;
import com.simibubi.create.content.trains.graph.TrackGraph;
import com.simibubi.create.content.trains.graph.TrackNode;
import com.simibubi.create.content.trains.signal.SignalBoundary;
import com.simibubi.create.content.trains.signal.SignalEdgeGroup;
import com.simibubi.create.content.trains.signal.TrackEdgePoint;
import com.simibubi.create.content.trains.station.GlobalStation;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The track diagram, as the server tells it to a screen: a railway as the panel of a signal box shows it, see
 * {@link Diagram}, with its blocks, signals, switches, stations and trains, and the routes of the signal managers it
 * can work from there. A manager shows its own section, a desk all the railways of the managers joined to it. The
 * tracks themselves are told only when asked for the whole of it; the rest changes all the time. Places are in cells
 * of the diagram, each in {@link #SCALE} parts. A track that comes round to itself is cut and laid out straight: a
 * line that goes over the cut has {@link #BREAK} there, and the same name stands at both ends of it.
 */
public final class TrackPlan {
    /** How far from the track a desk can stand, in blocks. */
    private static final double NEAR = 128;
    /** How much of a railway it draws at most, in pieces of track. */
    private static final int MOST = 6000;
    public static final float SCALE = 64;
    /** How long the two ways of a switch are drawn from its fork, in cells. */
    private static final double WAYS = 0.6;

    private TrackPlan() {
    }

    /** The train that a block is on, by the name the trains have here, or {@code null} if it is on none. */
    public static UUID trainAt(ServerLevel level, BlockPos pos) {
        return net.neoforged.fml.ModList.get().isLoaded("loconautics") ? LoconauticsTraffic.trainOf(level, pos) : null;
    }

    /** The managers that can be worked from the block at {@code at}: itself, or for a desk the ones joined to it. */
    public static List<Interlocking> cabinets(ServerLevel level, BlockPos at) {
        var be = level.isLoaded(at) ? level.getBlockEntity(at) : null;
        if (be instanceof CabinetBlockEntity cabinet)
            return cabinet.working() == null ? List.of() : List.of(cabinet.working());
        return be instanceof ControlDeskBlockEntity desk && desk.powered() ? desk.workings() : List.of();
    }

    /** The blocks of track of the section of a manager: those of its routes, and the ones before and after its signals. */
    private static Set<UUID> section(Interlocking cabinet) {
        Set<UUID> blocks = new HashSet<>();
        for (Survey.Plan plan : cabinet.plans()) {
            blocks.addAll(plan.groups());
            if (plan.entry() != null)
                blocks.add(plan.entry());
            if (plan.beyond() != null)
                blocks.add(plan.beyond());
        }
        for (BlockPos pos : cabinet.signals()) {
            Marks.Signal signal = cabinet.mark(pos);
            if (signal != null)
                for (boolean side : new boolean[]{true, false})
                    if (signal.boundary().groups.get(side) != null)
                        blocks.add(signal.boundary().groups.get(side));
        }
        return blocks;
    }

    /** The railway whose track is the nearest to a place, if any is near. */
    private static TrackGraph nearest(ServerLevel level, BlockPos at) {
        TrackGraph best = null;
        double least = NEAR * NEAR;
        for (TrackGraph graph : Create.RAILWAYS.trackNetworks.values())
            for (var node : graph.getNodes())
                if (level.dimension().equals(node.getDimension())) {
                    double distance = node.getLocation().distanceToSqr(at.getCenter());
                    if (distance < least) {
                        least = distance;
                        best = graph;
                    }
                }
        return best;
    }

    /** @param whole with the tracks and stations, and the way each route runs */
    public static CompoundTag of(ServerLevel level, BlockPos at, boolean whole) {
        CompoundTag tag = new CompoundTag();
        var asked = level.isLoaded(at) ? level.getBlockEntity(at) : null;
        tag.putBoolean("Powered", asked instanceof LinesideBlockEntity be && be.powered());
        tag.putBoolean("Desk", asked instanceof ControlDeskBlockEntity);
        List<Interlocking> cabinets = cabinets(level, at);
        Set<TrackGraph> graphs = new LinkedHashSet<>();
        cabinets.forEach(c -> c.plans().forEach(p -> graphs.add(p.graph())));
        TrackGraph near = nearest(level, at);
        if (graphs.isEmpty() && near != null)
            graphs.add(near);
        Set<UUID> section = asked instanceof CabinetBlockEntity && !cabinets.isEmpty() ? section(cabinets.getFirst()) : Set.of();
        Schematic diagram = Schematic.of(level, at, graphs, section.isEmpty() ? null : section);
        tag.putInt("Layout", diagram.version());

        ListTag cabinetTags = new ListTag();
        Map<BlockPos, String> names = new HashMap<>();
        Map<BlockPos, Integer> cabinetOf = new HashMap<>();
        ListTag switches = new ListTag();
        Set<BlockPos> drawn = new HashSet<>();
        for (int i = 0; i < cabinets.size(); i++) {
            Interlocking cabinet = cabinets.get(i);
            CompoundTag c = new CompoundTag();
            c.put("Pos", NbtUtils.writeBlockPos(cabinet.pos()));
            c.putBoolean("Powered", cabinet.powered());
            c.putInt("Machines", cabinet.machines().size());
            cabinetTags.add(c);
            String prefix = prefix(cabinets, i);
            for (int n = 0; n < cabinet.signals().size(); n++) {
                names.put(cabinet.signals().get(n), prefix + "S" + (n + 1));
                cabinetOf.put(cabinet.signals().get(n), i);
            }
            for (int n = 0; n < cabinet.machines().size(); n++) {
                BlockPos pos = cabinet.machines().get(n);
                // A switch on the way of the routes of two managers is told once. It is told as its mark on the track
                // has it, which is how it is with its chunk loaded or not.
                Marks.Machine machine = drawn.add(pos) ? cabinet.fork(pos) : null;
                if (machine != null) {
                    CompoundTag told = of(machine, prefix + "A" + (n + 1), diagram, level.getGameTime());
                    if (told != null)
                        switches.add(told);
                }
            }
        }
        tag.put("Cabinets", cabinetTags);
        tag.put("Switches", switches);

        ListTag signals = new ListTag();
        Set<Integer> taken = new HashSet<>();
        for (TrackGraph graph : graphs)
            for (SignalBoundary boundary : graph.getPoints(EdgePointType.SIGNAL)) {
                for (UUID group : new UUID[]{boundary.groups.get(true), boundary.groups.get(false)})
                    if (group != null && occupied(group))
                        taken.add(group.hashCode());
                signals(level, graph, boundary, names, cabinetOf, cabinets, signals, diagram);
            }
        tag.put("Signals", signals);
        tag.putIntArray("Taken", taken.stream().mapToInt(Integer::intValue).toArray());

        ListTag routes = new ListTag();
        for (int i = 0; i < cabinets.size(); i++) {
            Interlocking cabinet = cabinets.get(i);
            for (int n = 0; n < cabinet.plans().size(); n++) {
                Survey.Plan plan = cabinet.plans().get(n);
                CompoundTag route = new CompoundTag();
                route.putInt("Cabinet", i);
                route.putString("Key", plan.key());
                route.put("From", NbtUtils.writeBlockPos(plan.origin()));
                if (plan.destination() != null)
                    route.put("To", NbtUtils.writeBlockPos(plan.destination()));
                route.putString("State", cabinet.state(n).name());
                ListTag ways = new ListTag();
                for (Survey.Need need : plan.needs())
                    if (need.route() != Route.OFF)
                        ways.add(net.minecraft.nbt.StringTag.valueOf(need.route().key()));
                route.put("Ways", ways);
                if (whole)
                    route.putIntArray("Path", path(plan, diagram));
                routes.add(route);
            }
        }
        tag.put("Routes", routes);

        ListTag trains = new ListTag();
        // What the antennas of these managers hear: the last that each train told.
        Map<UUID, com.clau.catenary.radio.Radio.Report> heard = new HashMap<>();
        for (Interlocking cabinet : cabinets)
            if (level.isLoaded(cabinet.pos()) && level.getBlockEntity(cabinet.pos()) instanceof CabinetBlockEntity block)
                for (var antenna : block.antennas())
                    for (var report : antenna.heard())
                        heard.merge(report.train(), report, (a, b) -> a.tick() >= b.tick() ? a : b);
        List<Traffic.Sight> sights = List.copyOf(Traffic.of(level));
        List<Traffic.Shown> berths = Traffic.shown(level, sights, diagram);
        for (int i = 0; i < sights.size(); i++) {
            Traffic.Sight train = sights.get(i);
            Traffic.Shown shown = berths.get(i);
            if (shown == null)
                continue;
            CompoundTag t = new CompoundTag();
            t.putInt("Id", train.id().hashCode());
            t.putString("Name", train.name());
            t.putInt("Cars", train.cars());
            t.putBoolean("Heads", train.heading() != null);
            // The track knows which section a train is in, and no more. How fast it goes, only the train can tell.
            var report = heard.get(train.id());
            if (report != null) {
                CompoundTag radio = new CompoundTag();
                radio.putDouble("Speed", report.speed());
                radio.putInt("Permitted", report.permitted());
                radio.putInt("Enforced", report.enforced());
                radio.putString("Mode", report.mode());
                radio.putBoolean("Braking", report.braking());
                radio.putBoolean("Warning", report.warning());
                t.put("Radio", radio);
            }
            if (train.service() != null) {
                CompoundTag service = new CompoundTag();
                service.putInt("Stop", train.service().stop());
                service.putInt("Stops", train.service().stops());
                service.putString("Bound", train.service().bound());
                service.putString("Doing", train.service().doing());
                t.put("Service", service);
            }
            // The middle of the section it is in: it stands there until it is in the next one.
            t.putIntArray("At", new int[]{(int) Math.round(shown.x() * SCALE), (int) Math.round(shown.y() * SCALE)});
            t.putIntArray("Heading", new int[]{(int) Math.round(shown.dx() * 1000), (int) Math.round(shown.dy() * 1000)});
            if (shown.ahead().size() > 1)
                t.putIntArray("Path", flat(shown.ahead()));
            if (train.heading() != null && !train.ahead().isEmpty()) {
                t.put("Next", NbtUtils.writeBlockPos(train.ahead().getFirst().signal()));
                if (report != null)
                    t.putDouble("Distance", train.ahead().getFirst().distance());
            }
            trains.add(t);
        }
        tag.put("Trains", trains);
        if (whole)
            tracks(level, graphs, tag, diagram, section.isEmpty() ? null : section);
        return tag;
    }

    /** With more than one cabinet, each has its number before the name of what it works. */
    private static String prefix(List<Interlocking> cabinets, int i) {
        return cabinets.size() > 1 ? i + 1 + "-" : "";
    }

    /** A signal by the name it has on the diagram, and the cabinet that works it. */
    record Named(Interlocking cabinet, BlockPos signal) {
    }

    static Named named(ServerLevel level, BlockPos at, String name) {
        List<Interlocking> cabinets = cabinets(level, at);
        for (int i = 0; i < cabinets.size(); i++)
            for (int n = 0; n < cabinets.get(i).signals().size(); n++)
                if ((prefix(cabinets, i) + "S" + (n + 1)).equalsIgnoreCase(name))
                    return new Named(cabinets.get(i), cabinets.get(i).signals().get(n));
        return null;
    }

    private static CompoundTag of(Marks.Machine machine, String name, Schematic diagram, long now) {
        Junction junction = machine.junction();
        double[] fork = diagram.at(junction.fork(), junction.normal().next(), 0);
        if (fork == null)
            return null;
        CompoundTag tag = new CompoundTag();
        tag.putString("Name", name);
        place(tag, "At", fork[0], fork[1], SCALE);
        // Where each way goes a little on, to draw which one is open.
        for (Route.Setting setting : Route.Setting.values()) {
            double[] way = diagram.along(junction.graph(), junction.fork(), junction.branch(setting).next(), WAYS);
            if (way != null)
                place(tag, setting.name(), way[0], way[1], SCALE);
        }
        tag.putBoolean("Reverse", machine.point().lies == Route.Setting.REVERSE);
        tag.putBoolean("Moving", machine.point().moving > 0);
        tag.putBoolean("Locked", machine.point().locked(now));
        return tag;
    }

    private static void signals(ServerLevel level, TrackGraph graph, SignalBoundary boundary, Map<BlockPos, String> names, Map<BlockPos, Integer> cabinetOf,
                                List<Interlocking> cabinets, ListTag into, Schematic diagram) {
        TrackNode first = graph.locateNode(boundary.edgeLocation.getFirst()), second = graph.locateNode(boundary.edgeLocation.getSecond());
        if (first == null || second == null || !level.dimension().equals(first.getLocation().getDimension()))
            return;
        for (TrackNode[] way : new TrackNode[][]{{first, second}, {second, first}}) {
            var from = graph.getConnectionsFrom(way[0]);
            TrackEdge edge = from == null ? null : from.get(way[1]);
            if (edge == null)
                continue;
            double[] there = diagram.at(way[0], way[1], boundary.getLocationOn(edge));
            if (there == null)
                continue;
            for (BlockPos pos : boundary.blockEntities.get(boundary.isPrimary(way[1])).keySet()) {
                CompoundTag signal = new CompoundTag();
                signal.put("Pos", NbtUtils.writeBlockPos(pos));
                place(signal, "At", there[0], there[1], SCALE);
                // A way is of length 1: it needs finer parts.
                place(signal, "Heading", there[2], there[3], 1000);
                // One that a manager here works is told by it: it knows what it shows with its chunk loaded or not.
                // Any other is asked itself if its chunk is loaded, and if not, the track tells whether it is at stop.
                Integer cabinet = cabinetOf.get(pos);
                LineSignalBlockEntity block = level.isLoaded(pos) && level.getBlockEntity(pos) instanceof LineSignalBlockEntity lamp ? lamp : null;
                com.clau.catenary.signal.Aspect shows = cabinet != null ? cabinets.get(cabinet).shown(pos) : block != null ? block.aspect() : null;
                boolean ours = cabinet != null || block != null;
                String aspect;
                if (shows != null)
                    aspect = shows.getSerializedName();
                else
                    aspect = switch (boundary.getStateFor(pos)) {
                        case GREEN -> "clear";
                        case YELLOW -> "caution";
                        case RED -> "stop";
                        default -> "off";
                    };
                signal.putString("Aspect", aspect);
                signal.putBoolean("Ours", ours);
                signal.putInt("Cabinet", cabinet == null ? -1 : cabinet);
                signal.putBoolean("Other", cabinet == null && block != null && block.cabinet() != null);
                signal.putString("Name", names.getOrDefault(pos, ""));
                signal.putBoolean("Automatic", cabinet != null && cabinets.get(cabinet).automatic(pos));
                into.add(signal);
            }
        }
    }

    /** Whether a train is in a block, whatever route is set over it. */
    static boolean occupied(UUID id) {
        SignalEdgeGroup group = Create.RAILWAYS.signalEdgeGroups.get(id);
        if (group == null)
            return false;
        return !group.trains.isEmpty() || net.neoforged.fml.ModList.get().isLoaded("loconautics") && LoconauticsTraffic.occupied(id);
    }

    private static int[] path(Survey.Plan plan, Schematic diagram) {
        List<double[]> points = new ArrayList<>();
        for (Survey.Step step : plan.path())
            diagram.path(step.from(), step.to(), step.start(), step.end(), points);
        return flat(points);
    }

    /** In a line that is told: the track is cut here, and what comes after is not joined to what came before. */
    public static final int BREAK = Integer.MIN_VALUE;

    /** A line as numbers, without the places that are told twice over, and with {@link #BREAK} twice where it is cut. */
    private static int[] flat(List<double[]> points) {
        List<Integer> flat = new ArrayList<>();
        for (double[] point : points) {
            boolean cut = Schematic.isBreak(point);
            int x = cut ? BREAK : (int) Math.round(point[0] * SCALE), y = cut ? BREAK : (int) Math.round(point[1] * SCALE);
            if (flat.size() < 2 || flat.get(flat.size() - 2) != x || flat.getLast() != y) {
                flat.add(x);
                flat.add(y);
            }
        }
        // Not cut at an end of it.
        while (flat.size() >= 2 && flat.getLast() == BREAK)
            flat.subList(flat.size() - 2, flat.size()).clear();
        while (flat.size() >= 2 && flat.getFirst() == BREAK)
            flat.subList(0, 2).clear();
        // A line has two ends, even where it is so short that they are one.
        if (flat.size() == 2)
            flat.addAll(List.copyOf(flat));
        return flat.stream().mapToInt(Integer::intValue).toArray();
    }

    private static void place(CompoundTag tag, String name, double x, double y, double scale) {
        tag.putIntArray(name, new int[]{(int) Math.round(x * scale), (int) Math.round(y * scale)});
    }

    /** Every piece of track between two signals, each with the block it is of. */
    private static void tracks(ServerLevel level, Set<TrackGraph> graphs, CompoundTag tag, Schematic diagram, Set<UUID> section) {
        ListTag pieces = new ListTag(), stations = new ListTag();
        for (TrackGraph graph : graphs) {
            Set<TrackEdge> done = new HashSet<>();
            for (var location : graph.getNodes()) {
                TrackNode node = graph.locateNode(location);
                if (node == null || !level.dimension().equals(location.getDimension()) || graph.getConnectionsFrom(node) == null)
                    continue;
                for (var way : graph.getConnectionsFrom(node).entrySet()) {
                    TrackEdge edge = way.getValue();
                    var back = graph.getConnectionsFrom(way.getKey());
                    if (edge.isInterDimensional() || back != null && done.contains(back.get(node)) || pieces.size() >= MOST || !diagram.has(node, way.getKey()))
                        continue;
                    done.add(edge);
                    List<Double> cuts = new ArrayList<>(List.of(0d));
                    edge.getEdgeData().getPoints().stream().filter(p -> p instanceof SignalBoundary)
                            .map((TrackEdgePoint p) -> p.getLocationOn(edge)).sorted().forEach(cuts::add);
                    cuts.add(edge.getLength());
                    for (int i = 0; i + 1 < cuts.size(); i++) {
                        double from = cuts.get(i), to = cuts.get(i + 1);
                        if (to - from < 1e-3)
                            continue;
                        UUID group = edge.getEdgeData().getGroupAtPosition(graph, (from + to) / 2);
                        if (section != null && (group == null || !section.contains(group)))
                            continue;
                        List<double[]> points = new ArrayList<>();
                        diagram.path(node, way.getKey(), from, to, points);
                        CompoundTag piece = new CompoundTag();
                        piece.putInt("Block", group == null ? 0 : group.hashCode());
                        piece.putIntArray("Path", flat(points));
                        pieces.add(piece);
                    }
                }
            }
            for (GlobalStation station : graph.getPoints(EdgePointType.STATION)) {
                TrackNode a = graph.locateNode(station.edgeLocation.getFirst()), b = graph.locateNode(station.edgeLocation.getSecond());
                TrackEdge edge = a == null || b == null || graph.getConnectionsFrom(a) == null ? null : graph.getConnectionsFrom(a).get(b);
                if (edge == null || !level.dimension().equals(a.getLocation().getDimension()))
                    continue;
                double[] there = diagram.at(a, b, station.getLocationOn(edge));
                if (there == null)
                    continue;
                CompoundTag s = new CompoundTag();
                s.putString("Name", station.name);
                place(s, "At", there[0], there[1], SCALE);
                stations.add(s);
            }
        }
        ListTag portals = new ListTag();
        for (Diagram.Portal portal : diagram.portals()) {
            CompoundTag told = new CompoundTag();
            told.putString("Name", portal.name());
            place(told, "At", portal.x(), portal.y(), SCALE);
            told.putInt("Way", portal.way());
            portals.add(told);
        }
        tag.put("Tracks", pieces);
        tag.put("Stations", stations);
        tag.put("Portals", portals);
    }
}
