package com.clau.catenary.interlocking;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Lays a railway out as the panel of a traffic control office shows it, and not as it lies on the ground. What counts
 * is what follows what: the places the traffic is worked by, as signals, switches and the ends of the track, stand one
 * step apart along a level line whatever the distance between them is, the two ways of a switch run side by side, and
 * a track that comes round to where it began is not drawn as a ring: it is cut there and laid out straight, with the
 * same letter at both ends, where a train goes off at one and comes on at the other.
 * <p>
 * It works on places and on the sections of track between them. A train going from left to right comes to each place
 * by one of its two sides and leaves by the other, which gives every section a way round; the sections that would
 * bring it back to where it has been, or to a place from its wrong side, are the ones that are cut.
 */
final class Diagram {
    /** How far apart two places stand along a track, in cells. Tracks side by side stand one cell apart. */
    static final int STEP = 2;
    /** How long the end of a track that is cut is drawn, in cells, and how far beyond it its name stands. */
    private static final double STUB = 1.5, NAME = 0.55;

    /** A piece of a section: track with nothing on it that the traffic is worked by. */
    static final class Stretch {
        /** How long it is on the ground, in blocks. */
        final double blocks;
        /** As it is drawn, in cells: x, y, x, y and so on. Set when it is laid out. */
        double[] line = new double[0];
        /** Where the track is cut, the line is in two parts: the place of it that the first part ends at, or -1. */
        int gap = -1;

        Stretch(double blocks) {
            this.blocks = Math.max(blocks, 1e-6);
        }

        /** How long it is drawn, in cells. */
        double length() {
            double length = 0;
            for (int i = 0; i + 3 < line.length; i += 2)
                if (i / 2 != gap)
                    length += Math.hypot(line[i + 2] - line[i], line[i + 3] - line[i + 1]);
            return length;
        }
    }

    /** A place the traffic is worked by: a signal, a switch, the end of a track. */
    static final class Point {
        /** Where it is on the ground: only to choose where to begin. */
        final double x, z;
        /** The sections at each of its two sides: a train that comes by one leaves by the other. */
        @SuppressWarnings("unchecked")
        private final List<End>[] sides = new List[]{new ArrayList<End>(), new ArrayList<End>()};
        /** The side a train going from left to right comes by, once it is known. */
        private int entry = -1;
        private int state, in, out, group = -1;
        private End found;
        private double column;
        private int row;
        private Track track;
        private boolean reached;

        Point(double x, double z) {
            this.x = x;
            this.z = z;
        }
    }

    /** A section of track from one place to the next, with nothing between them that the traffic is worked by. */
    static final class Section {
        private final Point[] at = new Point[2];
        private final int[] side = new int[2], lateral = new int[2];
        private final double[] wayX = new double[2], wayZ = new double[2];
        final List<Stretch> pieces;
        /** The end a train going from left to right comes on by, once it is known. */
        private int tail = -1;
        private boolean cut;
        private int lane;
        private boolean direct;

        /**
         * @param pieces from the first place to the second
         * @param sideFrom which of the two sides of the first place it is at, 0 or 1; likewise for the second
         * @param lateralFrom where it leaves the first place among the sections of that side, as one who leaves by
         *        it sees them: -1 to the left, 0 the straightest or the only one, 1 to the right; likewise for the second
         * @param wayX the way it leaves the first place on the ground, flat; likewise the way it leaves the second
         */
        Section(Point from, int sideFrom, int lateralFrom, double wayX, double wayZ, Point to, int sideTo, int lateralTo, double backX, double backZ, List<Stretch> pieces) {
            at[0] = from;
            at[1] = to;
            side[0] = sideFrom;
            side[1] = sideTo;
            lateral[0] = lateralFrom;
            lateral[1] = lateralTo;
            this.wayX[0] = wayX;
            this.wayZ[0] = wayZ;
            this.wayX[1] = backX;
            this.wayZ[1] = backZ;
            this.pieces = pieces;
            from.sides[sideFrom].add(new End(this, 0));
            to.sides[sideTo].add(new End(this, 1));
        }

        private Point from() {
            return at[tail];
        }

        private Point to() {
            return at[1 - tail];
        }

        private double blocks() {
            double blocks = 0;
            for (Stretch piece : pieces)
                blocks += piece.blocks;
            return blocks;
        }

        /** Both its ends are switches, and it leaves and comes to them as the way that turns off: a loop, or a crossover. */
        private double weight() {
            return junction(at[0]) && junction(at[1]) && lateral[0] != 0 && lateral[1] != 0 ? 2 : 1;
        }
    }

    private record End(Section section, int end) {
    }

    /**
     * Where a track that was cut goes on: the same name stands where a train goes off and where it comes on again.
     * @param x where the name stands, in cells
     * @param way to which side of the end of its track it stands: -1 to the left of it, 1 to the right
     */
    record Portal(double x, double y, int way, String name) {
    }

    /** Places in a row, one after the other. */
    private static final class Track {
        final List<Point> points = new ArrayList<>();
        /** The section it leaves another track by, if any. */
        Section start;
        /** Whether it has its row. */
        boolean laid;
    }

    private Diagram() {
    }

    private static boolean junction(Point point) {
        return point.sides[0].size() + point.sides[1].size() > 2;
    }

    /** Draws every piece of every section, and tells where the track was cut. */
    static List<Portal> lay(List<Point> points, List<Section> sections) {
        List<Portal> portals = new ArrayList<>();
        if (points.isEmpty())
            return portals;
        // Most railways run more one way than the other: the diagram begins at the west of one, or at the north.
        double across = 0, down = 0;
        for (Section s : sections) {
            across += Math.abs(s.at[1].x - s.at[0].x);
            down += Math.abs(s.at[1].z - s.at[0].z);
        }
        boolean northFirst = down > across * 1.2;
        Comparator<Point> order = Comparator.comparingDouble((Point p) -> northFirst ? p.z : p.x).thenComparingDouble(p -> northFirst ? -p.x : p.z);

        // What hangs together is laid out together, the largest first.
        int groups = 0;
        for (Point p : points)
            if (p.group < 0) {
                ArrayDeque<Point> open = new ArrayDeque<>(List.of(p));
                p.group = groups;
                while (!open.isEmpty())
                    for (List<End> side : open.pop().sides)
                        for (End end : side) {
                            Point other = end.section.at[1 - end.end];
                            if (other.group < 0) {
                                other.group = groups;
                                open.push(other);
                            }
                        }
                groups++;
            }
        List<List<Point>> parts = new ArrayList<>();
        for (int i = 0; i < groups; i++)
            parts.add(new ArrayList<>());
        for (Point p : points)
            parts.get(p.group).add(p);
        parts.sort(Comparator.comparingInt((List<Point> part) -> -part.size()));

        int top = 0;
        int[] named = {0};
        for (List<Point> part : parts) {
            part.sort(order);
            List<Section> own = new ArrayList<>();
            for (Section s : sections)
                if (s.at[0].group == part.getFirst().group)
                    own.add(s);
            int height = part(part, own, northFirst, top, portals, named);
            top += height + 2;
        }
        return portals;
    }

    /** Lays out track that hangs together, from a row on. @return how many rows it took, less one */
    private static int part(List<Point> points, List<Section> sections, boolean northFirst, int top, List<Portal> portals, int[] named) {
        // Which way round: from the ends of the track first, each time as far as it goes.
        List<Point> found = new ArrayList<>();
        Point first = null;
        for (Point p : points)
            if (p.entry < 0 && (p.sides[0].isEmpty() || p.sides[1].isEmpty())) {
                if (first == null)
                    first = p;
                walk(p, p.sides[0].isEmpty() ? 0 : 1, found);
            }
        // What is left has no end to begin at.
        while (true) {
            Point root = null;
            int entry = 0;
            // What leads into the track that is laid out already comes before it.
            for (Point p : points) {
                if (p.entry >= 0)
                    continue;
                for (int side = 0; side < 2 && root == null; side++)
                    for (End link : p.sides[side]) {
                        Point other = link.section.at[1 - link.end];
                        if (other.entry >= 0 && other.entry == link.section.side[1 - link.end]) {
                            root = p;
                            entry = 1 - side;
                            break;
                        }
                    }
                if (root != null)
                    break;
            }
            if (root == null) {
                // A ring is cut where it is longest: it begins at one end of that section and ends at the other, and runs
                // towards the east if it can.
                Section longest = null;
                for (Section s : sections)
                    if (s.at[0].entry < 0 && s.at[1].entry < 0 && s.at[0] != s.at[1] && (longest == null || s.blocks() > longest.blocks()))
                        longest = s;
                if (longest != null) {
                    int from = -(northFirst ? longest.wayZ[1] : longest.wayX[1]) > -(northFirst ? longest.wayZ[0] : longest.wayX[0]) ? 1 : 0;
                    root = longest.at[from];
                    entry = longest.side[from];
                } else
                    for (Point p : points)
                        if (p.entry < 0) {
                            // A ring with one place on it.
                            End ahead = p.sides[0].getFirst();
                            root = p;
                            entry = (northFirst ? ahead.section.wayZ[ahead.end] : ahead.section.wayX[ahead.end]) >= 0 ? 1 : 0;
                            break;
                        }
            }
            if (root == null)
                break;
            if (first == null)
                first = root;
            walk(root, entry, found);
        }
        for (Section s : sections)
            if (s.tail < 0) {
                // Come to from the wrong side at both ends.
                s.tail = 0;
                s.cut = true;
            }

        // How far along: each place after the ones before it, the tracks that only join the rest as late as they can.
        for (Section s : sections)
            if (!s.cut) {
                s.from().out++;
                s.to().in++;
            }
        List<Point> sorted = new ArrayList<>();
        ArrayDeque<Point> open = new ArrayDeque<>();
        Map<Point, Integer> waiting = new HashMap<>();
        for (Point p : found) {
            waiting.put(p, p.in);
            if (p.in == 0)
                open.add(p);
        }
        while (!open.isEmpty()) {
            Point p = open.poll();
            sorted.add(p);
            for (End link : p.sides[1 - p.entry]) {
                Section s = link.section;
                if (s.cut || s.from() != p || link.end != s.tail)
                    continue;
                Point q = s.to();
                q.column = Math.max(q.column, p.column + s.weight());
                if (waiting.merge(q, -1, Integer::sum) == 0)
                    open.add(q);
            }
        }
        first.reached = true;
        for (Point p : sorted)
            if (p.reached)
                for (End link : p.sides[1 - p.entry])
                    if (!link.section.cut && link.end == link.section.tail)
                        link.section.to().reached = true;
        for (Point p : sorted.reversed())
            if (!p.reached && p.out > 0) {
                double latest = Double.MAX_VALUE;
                for (End link : p.sides[1 - p.entry])
                    if (!link.section.cut && link.end == link.section.tail)
                        latest = Math.min(latest, link.section.to().column - link.section.weight());
                p.column = latest;
            }
        // Between two switches, the places of a track stand evenly, however many the track beside it has.
        for (Point p : sorted)
            if (!(p.in == 1 && p.out == 1))
                for (End link : p.sides[1 - p.entry]) {
                    if (link.section.cut || link.end != link.section.tail)
                        continue;
                    List<Point> chain = new ArrayList<>();
                    List<Double> weights = new ArrayList<>();
                    Section s = link.section;
                    double whole = 0;
                    while (true) {
                        whole += s.weight();
                        weights.add(whole);
                        Point q = s.to();
                        chain.add(q);
                        if (!(q.in == 1 && q.out == 1) || chain.size() > sorted.size())
                            break;
                        Section next = null;
                        for (End on : q.sides[1 - q.entry])
                            if (!on.section.cut && on.end == on.section.tail)
                                next = on.section;
                        if (next == null)
                            break;
                        s = next;
                    }
                    Point last = chain.getLast();
                    for (int i = 0; i + 1 < chain.size(); i++)
                        chain.get(i).column = p.column + (last.column - p.column) * weights.get(i) / whole;
                }
        double least = Double.MAX_VALUE;
        for (Point p : found)
            least = Math.min(least, p.column);
        for (Point p : found)
            p.column -= least;

        // Which row: a track goes on level through its places, and the way that turns off at a switch gets a row of its own.
        List<Track> tracks = new ArrayList<>();
        for (Point q : found) {
            Section by = q.found == null ? null : q.found.section;
            Point p = by == null ? null : by.from();
            // A track goes on through a place it comes straight to; where it comes into another from a side, that one begins.
            if (p != null && by.lateral[by.tail] == 0 && by.lateral[1 - by.tail] == 0 && p.track.points.getLast() == p)
                q.track = p.track;
            else {
                q.track = new Track();
                q.track.start = by;
                tracks.add(q.track);
            }
            q.track.points.add(q);
        }
        Map<Integer, List<double[]>> taken = new HashMap<>();
        int lowest = 0, highest = 0;
        boolean any = false;
        for (Track track : tracks) {
            Point head = track.points.getFirst(), tail = track.points.getLast();
            // Where it joins a track that has its row already.
            Section joins = null;
            for (End link : tail.sides[1 - tail.entry])
                if (!link.section.cut && link.end == link.section.tail && link.section.lateral[link.end] == 0 && link.section.to().track != track)
                    joins = link.section;
            // A track that begins at a crossover begins where that comes to it; one that turns off another, where it turns off.
            double from = track.start == null ? head.column - (stub(head, true) ? OPEN : 0.45)
                    : track.start.lateral[1 - track.start.tail] != 0 ? head.column - (stub(head, true) ? OPEN : 0.2) : track.start.from().column + 0.25;
            double to = joins != null ? joins.to().column - 0.25 : tail.column + (stub(tail, false) ? OPEN : 0.45);
            int anchor, sign;
            if (track.start != null) {
                // It turns off the track it comes from, to that side; or that one comes into it from a side, and it is the
                // straight one: seen from here that side is the other way round.
                anchor = track.start.from().row;
                sign = track.start.lateral[track.start.tail] != 0 ? track.start.lateral[track.start.tail] : track.start.lateral[1 - track.start.tail];
            } else if (joins != null && joins.to().track.laid) {
                Point target = joins.to();
                anchor = target.row;
                int lateral = joins.lateral[1 - joins.tail];
                sign = -lateral;
                // It goes straight on into the other track: on the same row if it can be, and else on the far side of what turns off there.
                if (lateral == 0 && !free(taken, anchor, from, to))
                    for (End link : target.sides[target.entry])
                        if (link.section != joins && link.section.lateral[link.end] != 0)
                            sign = link.section.lateral[link.end];
            } else {
                anchor = any ? highest + 2 : 0;
                sign = 0;
            }
            int row = anchor;
            if (sign != 0 || !free(taken, row, from, to)) {
                int way = sign == 0 ? 1 : sign;
                row = Integer.MIN_VALUE;
                for (int turn = 0; turn < 2 && row == Integer.MIN_VALUE; turn++, way = -way)
                    for (int d = 1; d <= 16; d++)
                        if (free(taken, anchor + way * d, from, to)) {
                            row = anchor + way * d;
                            break;
                        }
                if (row == Integer.MIN_VALUE)
                    row = anchor + way;
            }
            taken.computeIfAbsent(row, r -> new ArrayList<>()).add(new double[]{from, to});
            for (Point p : track.points)
                p.row = row;
            track.laid = true;
            lowest = any ? Math.min(lowest, row) : row;
            highest = any ? Math.max(highest, row) : row;
            any = true;
        }
        // The sections that join two tracks, and are of neither.
        for (Section s : sections) {
            if (s.cut)
                continue;
            Point p = s.from(), q = s.to();
            boolean offFrom = s.lateral[s.tail] != 0, offTo = s.lateral[1 - s.tail] != 0;
            if (p.row != q.row) {
                // It leaves a switch on a slope and goes on level, or comes level to a slope into one; a crossover is all slope.
                s.direct = offFrom && offTo;
                s.lane = offFrom || !offTo && q.found != null && q.found.section == s ? q.row : p.row;
            } else if (offFrom && offTo) {
                // A loop: off its track and back to it.
                int way = s.lateral[s.tail], row = p.row + way;
                for (int d = 1; d <= 16; d++)
                    if (free(taken, p.row + way * d, p.column + 0.25, q.column - 0.25)) {
                        row = p.row + way * d;
                        break;
                    }
                taken.computeIfAbsent(row, r -> new ArrayList<>()).add(new double[]{p.column + 0.25, q.column - 0.25});
                s.lane = row;
            } else
                s.lane = p.row;
        }

        // And drawn.
        int before = portals.size();
        for (Section s : sections) {
            List<double[]> line = new ArrayList<>();
            Point p = s.from();
            double px = p.column * STEP, py = p.row;
            if (!s.cut)
                line.add(new double[]{px, py});
            if (s.cut) {
                // Half of it goes off its first place to a name, and the other half comes on to its second from the same name.
                String name = name(named[0]++);
                line = stub(p, s, s.tail, name, portals);
                line.add(null);
                line.addAll(stub(s.to(), s, 1 - s.tail, name, portals).reversed());
            } else {
                Point q = s.to();
                double qx = q.column * STEP, qy = q.row, lane = s.lane, room = qx - px;
                if (!s.direct) {
                    double up = Math.abs(lane - py), down = Math.abs(lane - qy);
                    if (up + down > room) {
                        up *= room / (up + down);
                        down = room - up;
                    }
                    if (up > 0 && up < room)
                        line.add(new double[]{px + up, lane});
                    if (down > 0 && down < room - up)
                        line.add(new double[]{qx - down, lane});
                }
                line.add(new double[]{qx, qy});
            }
            if (s.tail == 1)
                line = line.reversed();
            share(line, s.pieces);
        }
        // All of it below what was laid out before.
        double upmost = Double.MAX_VALUE, downmost = -Double.MAX_VALUE;
        for (Section s : sections)
            for (Stretch piece : s.pieces)
                for (int i = 1; i < piece.line.length; i += 2) {
                    upmost = Math.min(upmost, piece.line[i]);
                    downmost = Math.max(downmost, piece.line[i]);
                }
        if (upmost > downmost)
            return 0;
        int shift = top - (int) Math.floor(upmost);
        for (Section s : sections)
            for (Stretch piece : s.pieces)
                for (int i = 1; i < piece.line.length; i += 2)
                    piece.line[i] += shift;
        for (int i = before; i < portals.size(); i++) {
            Portal portal = portals.get(i);
            portals.set(i, new Portal(portal.x, portal.y + shift, portal.way, portal.name));
        }
        return (int) Math.ceil(downmost - upmost);
    }

    /** Goes on from a place as far as the track goes, each section the way it is come to. */
    private static void walk(Point root, int entry, List<Point> found) {
        root.entry = entry;
        root.state = 1;
        found.add(root);
        ArrayDeque<Point> stack = new ArrayDeque<>(List.of(root));
        Map<Point, Integer> next = new HashMap<>();
        while (!stack.isEmpty()) {
            Point p = stack.peek();
            // The straightest way first: that is the track that goes on, the others turn off it.
            List<End> ways = p.sides[1 - p.entry].stream().sorted(Comparator.comparingInt((End e) -> Math.abs(e.section.lateral[e.end]))).toList();
            int i = next.merge(p, 1, Integer::sum) - 1;
            if (i >= ways.size()) {
                p.state = 2;
                stack.pop();
                continue;
            }
            End link = ways.get(i);
            Section s = link.section;
            if (s.tail >= 0)
                continue;
            Point q = s.at[1 - link.end];
            int side = s.side[1 - link.end];
            s.tail = link.end;
            if (q.entry < 0) {
                q.entry = side;
                q.state = 1;
                q.found = link;
                found.add(q);
                stack.push(q);
            } else if (q.entry != side || q.state != 2)
                // Back to where it has been, or to a place from its wrong side.
                s.cut = true;
        }
    }

    /** How much room the end of a track that is cut takes beside its place, with its name, in places. */
    private static final double OPEN = (STUB + 2 * NAME) / STEP;

    /** Whether a track that is cut goes level off a place, by the side a train comes to it by or by the other. */
    private static boolean stub(Point point, boolean entry) {
        for (End link : point.sides[entry ? point.entry : 1 - point.entry])
            if (link.section.cut && link.section.lateral[link.end] == 0)
                return true;
        return false;
    }

    /** The end of a track that is cut, from its place out to where it is open, and its name there. */
    private static List<double[]> stub(Point point, Section section, int end, String name, List<Portal> portals) {
        double x = point.column * STEP, y = point.row;
        int way = section.side[end] == point.entry ? -1 : 1, aside = section.lateral[end] * way;
        List<double[]> line = new ArrayList<>();
        line.add(new double[]{x, y});
        if (aside != 0)
            line.add(new double[]{x + way, y + aside});
        double[] open = {x + way * (STUB + (aside != 0 ? 0.5 : 0)), y + aside};
        line.add(open);
        portals.add(new Portal(open[0] + way * NAME, open[1], way, name));
        return line;
    }

    private static boolean free(Map<Integer, List<double[]>> taken, int row, double from, double to) {
        for (double[] span : taken.getOrDefault(row, List.of()))
            if (from < span[1] && to > span[0])
                return false;
        return true;
    }

    private static String name(int number) {
        String name = "";
        do {
            name = (char) ('A' + number % 26) + name;
            number = number / 26 - 1;
        } while (number >= 0);
        return name;
    }

    /**
     * Gives each piece of a section its part of the line, by how long it is on the ground.
     * @param line with {@code null} where it is cut: the two parts of it are not joined
     */
    private static void share(List<double[]> line, List<Stretch> pieces) {
        double whole = 0;
        for (Stretch piece : pieces)
            whole += piece.blocks;
        int cut = line.indexOf(null);
        List<double[]> corners = new ArrayList<>(line);
        if (cut >= 0)
            corners.remove(cut);
        double[] run = new double[corners.size()];
        for (int i = 1; i < run.length; i++)
            run[i] = run[i - 1] + (i == cut ? 0 : Math.hypot(corners.get(i)[0] - corners.get(i - 1)[0], corners.get(i)[1] - corners.get(i - 1)[1]));
        double drawn = run[run.length - 1], gone = 0;
        for (Stretch piece : pieces) {
            double from = gone / whole * drawn, to = (gone + piece.blocks) / whole * drawn;
            gone += piece.blocks;
            List<double[]> part = new ArrayList<>();
            part.add(place(corners, run, from, true));
            piece.gap = -1;
            for (int i = 0; i < run.length; i++)
                if (run[i] > from + 1e-9 && run[i] < to - 1e-9) {
                    if (i == cut)
                        piece.gap = part.size() - 1;
                    part.add(corners.get(i));
                }
            part.add(place(corners, run, to, false));
            piece.line = new double[part.size() * 2];
            for (int i = 0; i < part.size(); i++) {
                piece.line[2 * i] = part.get(i)[0];
                piece.line[2 * i + 1] = part.get(i)[1];
            }
        }
    }

    /** The place that far along a line. @param after where the line is cut just there, the end after the cut and not the one before */
    private static double[] place(List<double[]> line, double[] run, double along, boolean after) {
        for (int i = 0; i + 1 < run.length; i++) {
            double piece = run[i + 1] - run[i];
            if (piece > 1e-9 && (along < run[i + 1] - 1e-9 || !after && along <= run[i + 1] + 1e-9)) {
                double t = Math.clamp((along - run[i]) / piece, 0, 1);
                return new double[]{line.get(i)[0] + (line.get(i + 1)[0] - line.get(i)[0]) * t, line.get(i)[1] + (line.get(i + 1)[1] - line.get(i)[1]) * t};
            }
        }
        return line.getLast().clone();
    }
}
