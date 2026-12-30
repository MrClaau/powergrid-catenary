package com.clau.catenary.interlocking;

import com.simibubi.create.content.trains.graph.TrackEdge;
import com.simibubi.create.content.trains.graph.TrackGraph;
import com.simibubi.create.content.trains.graph.TrackNode;
import com.simibubi.create.content.trains.signal.SignalBoundary;
import com.simibubi.create.content.trains.signal.TrackEdgePoint;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Where everything on a railway is on the diagram of it that {@link Diagram} lays out: each piece of track of Create as
 * a line of cells, and so every signal, station, switch and train on it. A diagram is of all the track of some railways,
 * or only of the blocks of track that one signal manager works.
 * <p>
 * It tells the diagram what the places of the railway are: every signal, every node of the track where it parts or
 * ends, and the sections of track between them, each made of the pieces of track of Create it runs over.
 */
final class Schematic {
    /** How long a diagram is good for, in ticks: the track may have changed. */
    private static final int KEEP = 40;
    /** Signals nearer to each other than this along the track are one place, in blocks. */
    private static final double APART = 0.5;
    /** How far along a way that leaves a switch it looks to tell to which side it turns off, in blocks. */
    private static final double LOOK = 6;
    /** How long a level length of a section has to be for its trains to stand on it rather than on a longer slope, in cells. */
    private static final double LEVEL = 0.75;
    /** In a line: it is cut here, and what comes after is not joined to what came before. */
    static final double[] BREAK = {Double.NaN, Double.NaN};

    static boolean isBreak(double[] point) {
        return Double.isNaN(point[0]);
    }

    /** A piece of track as it is drawn. */
    private static final class Line {
        /** Where its places are, in blocks from its start, and how far along the line that is drawn, in cells. */
        final double[] stops, cells;
        /** The corners of the line that is drawn, and how far along it each one is. */
        final double[] xy, run;
        /** After which corners it is cut: the next one is elsewhere, and no farther along. */
        final boolean[] cut;
        /** Of the line of a piece of track: the section each length of it is of, where that is known. */
        Lot[] lots;

        /** @param gaps for each line the place of it that it is cut after, or -1 */
        Line(double[] stops, List<double[]> lines, int[] gaps) {
            this.stops = stops;
            cells = new double[stops.length];
            List<double[]> corners = new ArrayList<>();
            double along = 0;
            for (int i = 0; i < lines.size(); i++) {
                double[] line = lines.get(i);
                for (int k = 0; k + 1 < line.length; k += 2) {
                    double[] last = corners.isEmpty() ? null : corners.getLast();
                    if (k == 0) {
                        // It begins where the one before it ended, unless the track is cut just there.
                        if (last == null)
                            corners.add(new double[]{line[0], line[1], along, 0});
                        else if (Math.hypot(line[0] - last[0], line[1] - last[1]) > 1e-6) {
                            last[3] = 1;
                            corners.add(new double[]{line[0], line[1], along, 0});
                        }
                        continue;
                    }
                    if (gaps[i] == k / 2 - 1)
                        last[3] = 1;
                    else
                        along += Math.hypot(line[k] - line[k - 2], line[k + 1] - line[k - 1]);
                    corners.add(new double[]{line[k], line[k + 1], along, 0});
                }
                cells[i + 1] = along;
            }
            xy = new double[corners.size() * 2];
            run = new double[corners.size()];
            cut = new boolean[corners.size()];
            for (int i = 0; i < corners.size(); i++) {
                xy[2 * i] = corners.get(i)[0];
                xy[2 * i + 1] = corners.get(i)[1];
                run[i] = corners.get(i)[2];
                cut[i] = corners.get(i)[3] != 0;
            }
        }

        double length() {
            return stops[stops.length - 1];
        }

        double drawn() {
            return cells[cells.length - 1];
        }

        /** How far along the line that is drawn a place on the track is. */
        double cellsAt(double position) {
            int i = 0;
            while (i + 2 < stops.length && position > stops[i + 1])
                i++;
            double span = stops[i + 1] - stops[i];
            return cells[i] + (span < 1e-9 ? 0 : Math.clamp((position - stops[i]) / span, 0, 1) * (cells[i + 1] - cells[i]));
        }

        /**
         * The place that far along the line: x, y, and the way the line runs there.
         * @param after at a corner, the way it runs after it and not before; where it is cut, the end after the cut
         */
        double[] place(double along, boolean after) {
            double[] way = {1, 0};
            int last = 0;
            for (int i = 0; i + 1 < run.length; i++) {
                double piece = run[i + 1] - run[i];
                if (cut[i] || piece < 1e-9)
                    continue;
                way = new double[]{(xy[2 * i + 2] - xy[2 * i]) / piece, (xy[2 * i + 3] - xy[2 * i + 1]) / piece};
                last = i + 1;
                if (along < run[i + 1] - 1e-9 || !after && along <= run[i + 1] + 1e-9) {
                    double t = Math.clamp((along - run[i]) / piece, 0, 1);
                    return new double[]{xy[2 * i] + (xy[2 * i + 2] - xy[2 * i]) * t, xy[2 * i + 1] + (xy[2 * i + 3] - xy[2 * i + 1]) * t, way[0], way[1]};
                }
            }
            return new double[]{xy[2 * last], xy[2 * last + 1], way[0], way[1]};
        }

        /** Which of its lengths a place on the track is in. */
        int lengthAt(double position) {
            int i = 0;
            while (i + 2 < stops.length && position > stops[i + 1])
                i++;
            return i;
        }

        /** The part of the line between two cuts that a place so far along it is in: where it begins and where it ends. */
        double[] span(double along) {
            double from = 0, to = drawn();
            for (int i = 0; i < run.length; i++)
                if (cut[i]) {
                    if (along <= run[i] + 1e-9) {
                        to = run[i];
                        break;
                    }
                    from = run[i];
                }
            return new double[]{from, to};
        }

        /**
         * Where a train in a part of the line stands: the ends of the longest straight length of it, and of a level one
         * rather than of a slope, as the berths on a panel are.
         */
        double[] berth(double from, double to) {
            double[] best = {from, to};
            double most = -1;
            for (int i = 0; i + 1 < run.length; ) {
                double piece = run[i + 1] - run[i];
                if (cut[i] || piece < 1e-9 || run[i + 1] <= from + 1e-9 || run[i] >= to - 1e-9) {
                    i++;
                    continue;
                }
                double wayX = (xy[2 * i + 2] - xy[2 * i]) / piece, wayY = (xy[2 * i + 3] - xy[2 * i + 1]) / piece;
                // As far as it goes on the same way.
                int end = i + 1;
                while (end + 1 < run.length && !cut[end] && run[end] < to - 1e-9) {
                    double next = run[end + 1] - run[end];
                    if (next > 1e-9 && ((xy[2 * end + 2] - xy[2 * end]) / next * wayX + (xy[2 * end + 3] - xy[2 * end + 1]) / next * wayY) < 1 - 1e-6)
                        break;
                    end++;
                }
                double a = Math.max(run[i], from), b = Math.min(run[end], to);
                double worth = b - a + (Math.abs(wayY) < 1e-6 && b - a >= LEVEL ? 1000 : 0);
                if (worth > most) {
                    most = worth;
                    best = new double[]{a, b};
                }
                i = end;
            }
            return best;
        }

        void part(double from, double to, List<double[]> into) {
            into.add(place(from, true));
            for (int i = 0; i < run.length; i++)
                if (run[i] > from + 1e-6 && run[i] < to - 1e-6) {
                    into.add(new double[]{xy[2 * i], xy[2 * i + 1]});
                    if (cut[i])
                        into.add(BREAK);
                }
            into.add(place(to, false));
        }
    }

    /**
     * The section a length of track is of.
     * @param whole the line of all the section, from its one end to the other
     * @param base how far along that line this length begins, or ends if it is {@code turned}
     * @param turned whether the track of this length runs against the section
     */
    private record Lot(Line whole, double base, boolean turned) {
    }

    private record Key(Line whole, double from) {
    }

    /**
     * Where the trains in one part of a section stand, as on the panel of a signal box: the panel shows which section
     * a train is in and not where in it, so a train stands still in the middle of its section and steps on to the next.
     * A section that was cut to lay the track out straight has two parts, and a train goes off the one and comes on the
     * other.
     */
    static final class Berth {
        private final Line whole;
        /** The part of the section, and the length of it the trains stand on, as far along the line of the section. */
        private final double from, to, a, b;
        /** How far along the section the train really is: where several share a berth, they stand in that order. */
        final double at;
        /** Whether the train runs against the way the section is drawn. */
        final boolean against;

        private Berth(Line whole, double[] span, double at, boolean against) {
            this.whole = whole;
            from = span[0];
            to = span[1];
            double[] stand = whole.berth(from, to);
            a = stand[0];
            b = stand[1];
            this.at = at;
            this.against = against;
        }

        /** The same for every train in the same part of the same section. */
        Object key() {
            return new Key(whole, from);
        }

        private double run(int place, int of) {
            return a + (b - a) * (place + 0.5) / Math.max(1, of);
        }

        /** Where the train stands: x, y, and the way it goes there. @param place which of the trains of this berth it is, by {@link #at} */
        double[] stand(int place, int of) {
            double[] here = whole.place(run(place, of), false);
            return against ? new double[]{here[0], here[1], -here[2], -here[3]} : here;
        }

        /** The line from where the train stands to the end of this part of its section, the way it goes. */
        List<double[]> lead(int place, int of) {
            List<double[]> line = new ArrayList<>();
            if (against) {
                whole.part(from, run(place, of), line);
                return new ArrayList<>(line.reversed());
            }
            whole.part(run(place, of), to, line);
            return line;
        }

        /** Whether the track goes on past the end of this part, the way the train goes, only at the other end of a cut. */
        boolean cutAhead() {
            return against ? from > 1e-9 : to < whole.drawn() - 1e-9;
        }
    }

    /**
     * The way a train goes on, told piece by piece from where the train is: what of it is past the part of its section
     * that the train is shown in. The train stands in the middle of that, so its way is drawn from there.
     */
    final class Trail {
        private final Berth berth;
        private final List<double[]> into;
        private boolean left;

        Trail(Berth berth, List<double[]> into) {
            this.berth = berth;
            this.into = into;
        }

        void add(TrackNode from, TrackNode to, double start, double end) {
            if (left) {
                path(from, to, start, end, into);
                return;
            }
            Line line = line(from, to);
            boolean back = line == null;
            if (back)
                line = line(to, from);
            if (line == null)
                return;
            double low = line.cellsAt(back ? line.length() - end : start), high = line.cellsAt(back ? line.length() - start : end);
            // Where it changes from one section to the next, or goes over a cut.
            List<Double> marks = new ArrayList<>(List.of(low, high));
            for (double mark : line.cells)
                if (mark > low + 1e-9 && mark < high - 1e-9)
                    marks.add(mark);
            for (int i = 0; i < line.run.length; i++)
                if (line.cut[i] && line.run[i] > low + 1e-9 && line.run[i] < high - 1e-9)
                    marks.add(line.run[i]);
            marks.sort(back ? java.util.Comparator.reverseOrder() : java.util.Comparator.naturalOrder());
            for (int i = 0; i + 1 < marks.size(); i++) {
                if (Math.abs(marks.get(i + 1) - marks.get(i)) < 1e-9)
                    continue;
                double middle = (marks.get(i) + marks.get(i + 1)) / 2;
                int length = 0;
                while (length + 2 < line.cells.length && middle > line.cells[length + 1])
                    length++;
                Lot lot = line.lots == null ? null : line.lots[length];
                double along = lot == null ? 0 : lot.base + (lot.turned ? line.cells[length + 1] - middle : middle - line.cells[length]);
                if (lot != null && lot.whole == berth.whole && along > berth.from && along < berth.to)
                    continue;
                // From here on it is past it.
                left = true;
                List<double[]> rest = new ArrayList<>();
                if (back) {
                    line.part(low, marks.get(i), rest);
                    into.addAll(rest.reversed());
                } else {
                    line.part(marks.get(i), high, rest);
                    into.addAll(rest);
                }
                return;
            }
        }
    }

    /** Where a section is hung on a place of the diagram: by which side of it, and how it leaves it. */
    private record Hook(Diagram.Point point, int side, int lateral, double wayX, double wayZ) {
    }

    /** A length of a piece of track with nothing on it: from one node, a signal or the other node to the next. */
    private static final class Atom {
        final TrackNode from, to;
        final Diagram.Stretch stretch;
        /** What each of its ends is at: a {@link Hook}, or the node the track only goes on through. */
        final Object[] ends = new Object[2];
        boolean taken, turned;

        Atom(TrackNode from, TrackNode to, double blocks) {
            this.from = from;
            this.to = to;
            stretch = new Diagram.Stretch(blocks);
        }
    }

    private record Made(long when, List<UUID> railways, Set<UUID> section, Schematic diagram) {
    }

    private static final Map<ServerLevel, Map<BlockPos, Made>> MADE = new WeakHashMap<>();

    private final Map<TrackNode, Map<TrackNode, Line>> lines = new IdentityHashMap<>();
    private List<Diagram.Portal> portals = List.of();
    private int version;

    private Schematic() {
    }

    /**
     * The diagram that the block at {@code at} shows.
     * @param section the blocks of track to draw, or {@code null} for all the track of the railways
     */
    static Schematic of(ServerLevel level, BlockPos at, Collection<TrackGraph> railways, Set<UUID> section) {
        long now = level.getGameTime();
        Map<BlockPos, Made> made = MADE.computeIfAbsent(level, l -> new HashMap<>());
        made.values().removeIf(m -> now - m.when > 1200 || now < m.when);
        List<UUID> ids = railways.stream().map(g -> g.id).toList();
        Made last = made.get(at);
        if (last != null && now - last.when < KEEP && last.railways.equals(ids) && java.util.Objects.equals(last.section, section))
            return last.diagram;
        Schematic diagram = new Schematic();
        diagram.draw(level, railways, section);
        made.put(at.immutable(), new Made(now, ids, section == null ? null : Set.copyOf(section), diagram));
        return diagram;
    }

    /** Changes whenever anything is drawn elsewhere: what a screen has of the track is then out of date. */
    int version() {
        return version;
    }

    /** Where the track was cut to lay it out straight: the names that stand at the two ends of each cut. */
    List<Diagram.Portal> portals() {
        return portals;
    }

    private static final Comparator<TrackNode> ORDER = Comparator.comparingDouble((TrackNode n) -> n.getLocation().getLocation().x)
            .thenComparingDouble(n -> n.getLocation().getLocation().z).thenComparingDouble(n -> n.getLocation().getLocation().y);

    private static Vec3 flat(Vec3 way) {
        Vec3 flat = way.multiply(1, 0, 1);
        return flat.lengthSqr() < 1e-9 ? new Vec3(1, 0, 0) : flat.normalize();
    }

    private void draw(ServerLevel level, Collection<TrackGraph> railways, Set<UUID> section) {
        List<Diagram.Point> points = new ArrayList<>();
        List<Diagram.Section> sections = new ArrayList<>();
        List<Runnable> then = new ArrayList<>();
        Map<Diagram.Stretch, Lot> lots = new IdentityHashMap<>();
        for (TrackGraph graph : railways) {
            // The track that is drawn, always in the same order: the diagram must not change from one look to the next.
            List<TrackNode> nodes = new ArrayList<>();
            for (var location : graph.getNodes()) {
                TrackNode node = graph.locateNode(location);
                if (node != null && level.dimension().equals(location.getDimension()) && graph.getConnectionsFrom(node) != null)
                    nodes.add(node);
            }
            nodes.sort(ORDER);
            Map<TrackNode, List<TrackNode>> next = new IdentityHashMap<>();
            for (TrackNode node : nodes) {
                List<TrackNode> ways = new ArrayList<>();
                for (var way : graph.getConnectionsFrom(node).entrySet()) {
                    var back = graph.getConnectionsFrom(way.getKey());
                    if (way.getKey() != node && !way.getValue().isInterDimensional() && back != null && back.get(node) != null
                            && (section == null || within(graph, way.getValue(), section) || within(graph, back.get(node), section)))
                        ways.add(way.getKey());
                }
                ways.sort(ORDER);
                if (!ways.isEmpty())
                    next.put(node, ways);
            }

            // The places: every node that is not just the join of two pieces of track.
            Map<TrackNode, Map<TrackNode, Hook>> hooks = new IdentityHashMap<>();
            for (TrackNode node : nodes)
                if (next.containsKey(node) && !through(graph, node, next.get(node)))
                    hooks.put(node, place(graph, node, next.get(node), points));

            // The lengths of track between them, and the signals on the way.
            List<Atom> atoms = new ArrayList<>();
            Map<TrackNode, List<Atom>> joined = new IdentityHashMap<>();
            for (TrackNode node : nodes)
                for (TrackNode to : next.getOrDefault(node, List.of())) {
                    if (ORDER.compare(node, to) > 0 || ORDER.compare(node, to) == 0 && System.identityHashCode(node) > System.identityHashCode(to))
                        continue;
                    TrackEdge edge = graph.getConnectionsFrom(node).get(to);
                    double length = Math.max(edge.getLength(), 1e-6);
                    List<Double> stops = new ArrayList<>(List.of(0d));
                    edge.getEdgeData().getPoints().stream().filter(p -> p instanceof SignalBoundary)
                            .map((TrackEdgePoint p) -> p.getLocationOn(edge)).sorted().forEach(at -> {
                                if (at - stops.getLast() > APART && length - at > APART)
                                    stops.add(at);
                            });
                    stops.add(length);
                    List<Atom> own = new ArrayList<>();
                    Hook before = null;
                    for (int i = 0; i + 1 < stops.size(); i++) {
                        Atom atom = new Atom(node, to, stops.get(i + 1) - stops.get(i));
                        if (i == 0)
                            atom.ends[0] = hooks.containsKey(node) ? hooks.get(node).get(to) : node;
                        else
                            atom.ends[0] = before;
                        if (i + 2 == stops.size())
                            atom.ends[1] = hooks.containsKey(to) ? hooks.get(to).get(node) : to;
                        else {
                            // A signal: the track before it is at one side of it, the track after it at the other.
                            Vec3 at = edge.getPosition(graph, stops.get(i + 1) / length), way = flat(edge.getDirectionAt(stops.get(i + 1)));
                            Diagram.Point point = new Diagram.Point(at.x, at.z);
                            points.add(point);
                            atom.ends[1] = new Hook(point, 0, 0, -way.x, -way.z);
                            before = new Hook(point, 1, 0, way.x, way.z);
                        }
                        for (Object end : atom.ends)
                            if (end instanceof TrackNode joint)
                                joined.computeIfAbsent(joint, n -> new ArrayList<>()).add(atom);
                        own.add(atom);
                    }
                    atoms.addAll(own);
                    double[] places = stops.stream().mapToDouble(Double::doubleValue).toArray();
                    then.add(() -> {
                        List<double[]> drawn = new ArrayList<>();
                        int[] gaps = new int[own.size()];
                        for (int i = 0; i < own.size(); i++) {
                            Diagram.Stretch stretch = own.get(i).stretch;
                            if (stretch.line.length < 4)
                                return;
                            double[] line = stretch.line;
                            gaps[i] = stretch.gap;
                            if (own.get(i).turned) {
                                // It was laid out from its far end.
                                line = new double[stretch.line.length];
                                for (int k = 0; k < line.length; k += 2) {
                                    line[k] = stretch.line[line.length - 2 - k];
                                    line[k + 1] = stretch.line[line.length - 1 - k];
                                }
                                gaps[i] = stretch.gap < 0 ? -1 : line.length / 2 - 2 - stretch.gap;
                            }
                            drawn.add(line);
                        }
                        Line line = new Line(places, drawn, gaps);
                        line.lots = new Lot[own.size()];
                        for (int i = 0; i < own.size(); i++) {
                            Lot lot = lots.get(own.get(i).stretch);
                            line.lots[i] = lot == null ? null : new Lot(lot.whole, lot.base, own.get(i).turned);
                        }
                        lines.computeIfAbsent(node, n -> new IdentityHashMap<>()).put(to, line);
                    });
                }

            // The sections: from each place on over the joins to the next one.
            for (Atom atom : atoms)
                for (int end = 0; end < 2; end++)
                    if (!atom.taken && atom.ends[end] instanceof Hook)
                        section(atom, end, joined, sections);
            // What is left is track that comes round to itself with nothing on it: a place is made of one of its joins.
            for (Atom atom : atoms)
                if (!atom.taken && atom.ends[0] instanceof TrackNode joint && next.containsKey(joint) && next.get(joint).size() == 2) {
                    Map<TrackNode, Hook> made = place(graph, joint, next.get(joint), points);
                    for (Atom at : joined.getOrDefault(joint, List.of()))
                        for (int end = 0; end < 2; end++)
                            if (at.ends[end] == joint)
                                at.ends[end] = made.get(end == 0 ? at.to : at.from);
                    section(atom, 0, joined, sections);
                }
        }
        portals = List.copyOf(Diagram.lay(points, sections));
        // Each section as a whole: where the trains in it stand.
        for (Diagram.Section drawn : sections) {
            int count = drawn.pieces.size();
            if (count == 0 || drawn.pieces.stream().anyMatch(piece -> piece.line.length < 4))
                continue;
            double[] stops = new double[count + 1];
            int[] gaps = new int[count];
            List<double[]> pieces = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                stops[i + 1] = stops[i] + drawn.pieces.get(i).blocks;
                gaps[i] = drawn.pieces.get(i).gap;
                pieces.add(drawn.pieces.get(i).line);
            }
            Line whole = new Line(stops, pieces, gaps);
            for (int i = 0; i < count; i++)
                lots.put(drawn.pieces.get(i), new Lot(whole, whole.cells[i], false));
        }
        then.forEach(Runnable::run);
        int hash = 17;
        for (Diagram.Section drawn : sections)
            for (Diagram.Stretch stretch : drawn.pieces)
                hash = hash * 31 + java.util.Arrays.hashCode(stretch.line);
        version = hash * 31 + portals.hashCode();
    }

    /** Whether the track only goes on through a node: one piece comes to it, and one leaves it the other way. */
    private static boolean through(TrackGraph graph, TrackNode node, List<TrackNode> ways) {
        if (ways.size() != 2)
            return false;
        Vec3 one = flat(graph.getConnectionsFrom(node).get(ways.get(0)).getDirectionAt(0)), other = flat(graph.getConnectionsFrom(node).get(ways.get(1)).getDirectionAt(0));
        return one.dot(other) < 0;
    }

    /** Makes a place of a node: which side of it each piece of track is at, and which of those of a side goes straight on. */
    private static Map<TrackNode, Hook> place(TrackGraph graph, TrackNode node, List<TrackNode> ways, List<Diagram.Point> points) {
        Vec3 here = node.getLocation().getLocation();
        Diagram.Point point = new Diagram.Point(here.x, here.z);
        points.add(point);
        Vec3[] way = new Vec3[ways.size()];
        double[] off = new double[ways.size()];
        int[] side = new int[ways.size()];
        for (int i = 0; i < way.length; i++) {
            TrackEdge edge = graph.getConnectionsFrom(node).get(ways.get(i));
            way[i] = flat(edge.getDirectionAt(0));
            side[i] = way[i].dot(way[0]) >= 0 ? 0 : 1;
            // How far to the right of the way it leaves by it is a little on.
            double length = Math.max(edge.getLength(), 1e-6);
            Vec3 on = edge.getPosition(graph, Math.min(1, LOOK / length)).subtract(edge.getPosition(graph, 0)).multiply(1, 0, 1);
            Vec3 straight = side[i] == 0 ? way[0] : way[0].scale(-1);
            off[i] = on.lengthSqr() < 1e-9 ? 0 : (on.x * -straight.z + on.z * straight.x) / on.length();
        }
        Map<TrackNode, Hook> hooks = new IdentityHashMap<>();
        for (int i = 0; i < way.length; i++) {
            int straightest = i;
            for (int k = 0; k < way.length; k++)
                if (side[k] == side[i] && Math.abs(off[k]) < Math.abs(off[straightest]) - 1e-6)
                    straightest = k;
            int lateral = straightest == i || Math.abs(off[i] - off[straightest]) < 1e-6 ? 0 : off[i] > off[straightest] ? 1 : -1;
            hooks.put(ways.get(i), new Hook(point, side[i], lateral, way[i].x, way[i].z));
        }
        return hooks;
    }

    private static void section(Atom atom, int end, Map<TrackNode, List<Atom>> joined, List<Diagram.Section> into) {
        Hook from = (Hook) atom.ends[end];
        List<Diagram.Stretch> pieces = new ArrayList<>();
        while (true) {
            atom.taken = true;
            atom.turned = end == 1;
            pieces.add(atom.stretch);
            Object far = atom.ends[1 - end];
            if (far instanceof Hook to) {
                into.add(new Diagram.Section(from.point, from.side, from.lateral, from.wayX, from.wayZ, to.point, to.side, to.lateral, to.wayX, to.wayZ, pieces));
                return;
            }
            Atom on = null;
            for (Atom other : joined.getOrDefault((TrackNode) far, List.of()))
                if (other != atom && !other.taken)
                    on = other;
            if (on == null)
                return;
            end = on.ends[0] == far ? 0 : 1;
            atom = on;
        }
    }

    /** Whether any of a piece of track is of one of the blocks. */
    private static boolean within(TrackGraph graph, TrackEdge edge, Set<UUID> section) {
        List<Double> cuts = new ArrayList<>(List.of(0d));
        edge.getEdgeData().getPoints().stream().filter(p -> p instanceof SignalBoundary).map((TrackEdgePoint p) -> p.getLocationOn(edge)).sorted().forEach(cuts::add);
        cuts.add(edge.getLength());
        for (int i = 0; i + 1 < cuts.size(); i++) {
            UUID group = edge.getEdgeData().getGroupAtPosition(graph, (cuts.get(i) + cuts.get(i + 1)) / 2);
            if (group != null && section.contains(group))
                return true;
        }
        return false;
    }

    private Line line(TrackNode from, TrackNode to) {
        var ways = lines.get(from);
        return ways == null ? null : ways.get(to);
    }

    /** Whether a piece of track is on the diagram. */
    boolean has(TrackNode from, TrackNode to) {
        return line(from, to) != null || line(to, from) != null;
    }

    /**
     * Where a place on the track is: x, y, and the way a train going from {@code from} to {@code to} runs there, or
     * {@code null} if that track is not on the diagram.
     * @param position in blocks from {@code from}
     */
    double[] at(TrackNode from, TrackNode to, double position) {
        Line line = line(from, to);
        if (line != null)
            return line.place(line.cellsAt(position), false);
        line = line(to, from);
        if (line == null)
            return null;
        double[] place = line.place(line.cellsAt(line.length() - position), true);
        return new double[]{place[0], place[1], -place[2], -place[3]};
    }

    /**
     * Where a train at a place on the track is shown, see {@link Berth}; {@code null} if that is not known, as on track
     * that is not on the diagram.
     * @param position in blocks from {@code from}, the way the train goes
     */
    Berth berth(TrackNode from, TrackNode to, double position) {
        Line line = line(from, to);
        boolean back = line == null;
        if (back)
            line = line(to, from);
        if (line == null || line.lots == null)
            return null;
        double place = back ? line.length() - position : position;
        int length = line.lengthAt(place);
        Lot lot = line.lots[length];
        if (lot == null)
            return null;
        double cells = line.cellsAt(place);
        double along = lot.base + (lot.turned ? line.cells[length + 1] - cells : cells - line.cells[length]);
        return new Berth(lot.whole, lot.whole.span(along), along, back != lot.turned);
    }

    /** The way a train goes on from its berth, to be told piece by piece from where the train is; see {@link Trail}. */
    Trail trail(Berth berth, List<double[]> into) {
        return new Trail(berth, into);
    }

    /**
     * The place so many cells along the track from a node, over the joins of its pieces: a piece of track may be drawn
     * very short. It ends where the track parts or ends, if that is nearer.
     */
    double[] along(TrackGraph graph, TrackNode from, TrackNode to, double cells) {
        double[] place = null;
        for (int piece = 0; piece < 64; piece++) {
            Line line = line(from, to);
            boolean back = line == null;
            if (back)
                line = line(to, from);
            if (line == null)
                return place;
            double drawn = line.drawn();
            place = back ? line.place(Math.max(0, drawn - cells), true) : line.place(Math.min(cells, drawn), false);
            var ways = graph.getConnectionsFrom(to);
            if (cells <= drawn + 1e-9 || ways == null || ways.size() != 2)
                return place;
            cells -= drawn;
            TrackNode on = null;
            for (TrackNode way : ways.keySet())
                if (way != from)
                    on = way;
            from = to;
            to = on;
        }
        return place;
    }

    /** Adds the line of a piece of track between two places on it, each as x and y, with {@link #BREAK} where it is cut. */
    void path(TrackNode from, TrackNode to, double start, double end, List<double[]> into) {
        Line line = line(from, to);
        if (line != null) {
            line.part(line.cellsAt(start), line.cellsAt(end), into);
            return;
        }
        line = line(to, from);
        if (line == null)
            return;
        List<double[]> back = new ArrayList<>();
        line.part(line.cellsAt(line.length() - end), line.cellsAt(line.length() - start), back);
        into.addAll(back.reversed());
    }
}
