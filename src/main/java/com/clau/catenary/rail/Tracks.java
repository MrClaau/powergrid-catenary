package com.clau.catenary.rail;

import com.simibubi.create.content.trains.track.FakeTrackBlock;
import com.simibubi.create.content.trains.track.ITrackBlock;
import com.simibubi.create.content.trains.track.TrackBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.function.Predicate;

/** Tracks of Create and of its addons: those of Steam 'n' Rails extend the ones of Create. */
public final class Tracks {
    /** Create lets players raise this, curves beyond it are only found from near their ends. */
    private static final int LONGEST_CURVE = 48;

    private Tracks() {
    }

    /** Curves have no track blocks of their own, Create fills them with invisible ones. */
    public static boolean isTrack(Level level, BlockPos pos) {
        if (!level.isLoaded(pos))
            return false;
        var block = level.getBlockState(pos).getBlock();
        return block instanceof ITrackBlock || block instanceof FakeTrackBlock;
    }

    static boolean isTrackNear(Level level, BlockPos pos, int reach) {
        for (BlockPos near : BlockPos.betweenClosed(pos.offset(-reach, -reach, -reach), pos.offset(reach, reach, reach)))
            if (isTrack(level, near))
                return true;
        return false;
    }

    /**
     * The tracks that pass this close to a point: up to {@code side} away across, {@code below} under it and {@code above}
     * over it. It goes by their shape, so it also finds curves where Create could not put its invisible blocks, as where
     * the curve runs into ballast or crosses another track.
     */
    public static List<TrackPiece> piecesNear(Level level, Vec3 point, double side, double below, double above) {
        AABB box = new AABB(point.x - side, point.y - below, point.z - side, point.x + side, point.y + above, point.z + side);
        List<TrackPiece> near = new ArrayList<>();
        for (TrackPiece piece : piecesIn(level, box))
            if (passes(piece, point, side, below, above))
                near.add(piece);
        return near;
    }

    /** Whether the piece comes this close to the point, as in {@link #piecesNear}. */
    public static boolean passes(TrackPiece piece, Vec3 point, double side, double below, double above) {
        int steps = Math.max(2, (int) Math.ceil(piece.length() * 8));
        for (int i = 0; i <= steps; i++) {
            Vec3 at = piece.at((double) i / steps);
            if (at.subtract(point).horizontalDistanceSqr() <= side * side && at.y >= point.y - below && at.y <= point.y + above)
                return true;
        }
        return false;
    }

    /** Every track that may come into the box, straight, diagonal and curved ones alike. */
    public static List<TrackPiece> piecesIn(Level level, AABB box) {
        List<TrackPiece> pieces = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ)))
            if (level.isLoaded(pos))
                TrackPiece.addStraights(level, pos, pieces);
        // A curve belongs to the track blocks at its ends, and those can be far away.
        AABB wide = box.inflate(LONGEST_CURVE, 0, LONGEST_CURVE);
        for (int cx = SectionPos.blockToSectionCoord(wide.minX); cx <= SectionPos.blockToSectionCoord(wide.maxX); cx++)
            for (int cz = SectionPos.blockToSectionCoord(wide.minZ); cz <= SectionPos.blockToSectionCoord(wide.maxZ); cz++) {
                if (!level.hasChunk(cx, cz))
                    continue;
                LevelChunk chunk = level.getChunk(cx, cz);
                for (var be : chunk.getBlockEntities().values())
                    if (be instanceof TrackBlockEntity track)
                        for (var curve : track.getConnections().values())
                            // Both ends know the curve, one of them is enough.
                            if (curve.isPrimary() && curve.getBounds().inflate(1).intersects(box))
                                pieces.add(TrackPiece.of(curve));
            }
        return pieces;
    }

    /** A point in the middle of a track and the level direction it runs in there. */
    public record Point(Vec3 at, Vec3 along) {
    }

    /** Points along every track in the box, a quarter of a block apart. */
    public static List<Point> pointsIn(Level level, AABB box) {
        List<Point> points = new ArrayList<>();
        for (TrackPiece piece : piecesIn(level, box)) {
            int steps = Math.max(1, (int) Math.ceil(piece.length() * 4));
            Vec3 last = piece.at(0);
            for (int i = 0; i <= steps; i++) {
                Vec3 next = piece.at((double) i / steps);
                Vec3 along = (i == 0 ? piece.along(0) : next.subtract(last)).multiply(1, 0, 1);
                if (box.contains(next) && along.lengthSqr() > 1e-8)
                    points.add(new Point(next, along.normalize()));
                last = next;
            }
        }
        return points;
    }

    /** A place on a track. */
    public record Spot(TrackPiece piece, double t) {
        public Vec3 at() {
            return piece.at(t);
        }
    }

    /** The place nearest to a point on each track that comes this close to it, the nearest one first. */
    public static List<Spot> spotsNear(Level level, Vec3 point, double reach, Predicate<TrackPiece> wanted) {
        List<Spot> spots = new ArrayList<>();
        for (TrackPiece piece : piecesIn(level, new AABB(point, point).inflate(reach, reach + 0.6, reach)))
            if (wanted.test(piece)) {
                var spot = nearest(piece, point);
                if (spot.at().distanceTo(point) <= reach)
                    spots.add(spot);
            }
        spots.sort(Comparator.comparingDouble(spot -> spot.at().distanceToSqr(point)));
        return spots;
    }

    private static Spot nearest(TrackPiece piece, Vec3 point) {
        double step = 1 / Math.max(2, Math.ceil(piece.length() * 4)), best = 0;
        for (double t = 0; t <= 1 + 1e-9; t += step)
            if (piece.at(t).distanceToSqr(point) < piece.at(best).distanceToSqr(point))
                best = t;
        for (; step > 1e-5; step /= 2)
            for (int side = -1; side <= 1; side += 2) {
                double t = Math.clamp(best + side * step / 2, 0, 1);
                if (piece.at(t).distanceToSqr(point) < piece.at(best).distanceToSqr(point))
                    best = t;
            }
        return new Spot(piece, Math.clamp(best, 0, 1));
    }

    /** Part of a piece of track, backwards if it ends at a smaller t than it starts at. */
    public record Leg(TrackPiece piece, double from, double to) {
        public double length() {
            return Math.abs(to - from) * piece.length();
        }

        public boolean forwards() {
            return to >= from;
        }

        /** The level direction it leads in at one of its two ends. */
        Vec3 heading(double t) {
            Vec3 along = piece.along(t).multiply(1, 0, 1).normalize();
            return forwards() ? along : along.scale(-1);
        }
    }

    private record Way(Leg leg, @Nullable Way before, double length) {
    }

    private record Arrival(Object piece, boolean forwards) {
    }

    /**
     * The shortest way for a train from one place to another, without turning around: at a turnout it cannot go from one
     * branch into the other. Several places to start from or to arrive at are as good as one another.
     *
     * @return null if there is none within the limit
     */
    @Nullable
    public static List<Leg> route(Level level, List<Spot> from, List<Spot> to, double limit) {
        Map<Object, Spot> goals = new HashMap<>();
        for (Spot goal : to)
            goals.put(goal.piece().id(), goal);
        PriorityQueue<Way> open = new PriorityQueue<>(Comparator.comparingDouble(Way::length));
        Way best = null;
        for (Spot start : from) {
            Spot goal = goals.get(start.piece().id());
            if (goal != null) {
                Leg leg = new Leg(start.piece(), start.t(), goal.t());
                if (best == null || leg.length() < best.length)
                    best = new Way(leg, null, leg.length());
            }
            for (int end = 0; end <= 1; end++) {
                // Right at the end of a piece there still has to be a bit of it, which tells the way it leaves.
                double t = Math.abs(start.t() - end) < 1e-6 ? end == 1 ? 1 - 1e-6 : 1e-6 : start.t();
                Leg leg = new Leg(start.piece(), t, end);
                open.add(new Way(leg, null, leg.length()));
            }
        }
        Set<Arrival> done = new HashSet<>();
        while (!open.isEmpty()) {
            Way way = open.poll();
            if (way.length > limit || best != null && way.length >= best.length)
                break;
            if (!done.add(new Arrival(way.leg.piece().id(), way.leg.forwards())))
                continue;
            Vec3 at = way.leg.piece().at(way.leg.to()), heading = way.leg.heading(way.leg.to());
            for (TrackPiece next : piecesAt(level, at))
                for (int end = 0; end <= 1; end++) {
                    if (!meets(next.at(end), at) || next.same(way.leg.piece()))
                        continue;
                    Leg leg = new Leg(next, end, 1 - end);
                    if (leg.heading(end).dot(heading) < 0.7)
                        continue;
                    Spot goal = goals.get(next.id());
                    if (goal != null) {
                        Leg last = new Leg(next, end, goal.t());
                        double length = way.length + last.length();
                        if (length <= limit && (best == null || length < best.length))
                            best = new Way(last, way, length);
                    }
                    open.add(new Way(leg, way, way.length + leg.length()));
                }
        }
        if (best == null)
            return null;
        List<Leg> legs = new ArrayList<>();
        for (Way way = best; way != null; way = way.before)
            legs.addFirst(way.leg);
        return legs;
    }

    /** Tracks whose ends meet may be at slightly different heights, where one of them starts to climb. */
    private static boolean meets(Vec3 a, Vec3 b) {
        return a.subtract(b).horizontalDistanceSqr() < 0.01 && Math.abs(a.y - b.y) < 0.6;
    }

    private static List<TrackPiece> piecesAt(Level level, Vec3 end) {
        List<TrackPiece> pieces = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        for (double x : new double[]{-0.1, 0.1})
            for (double z : new double[]{-0.1, 0.1})
                for (double y : new double[]{-0.6, 0.1, 0.6}) {
                    BlockPos pos = BlockPos.containing(end.x + x, end.y + y, end.z + z);
                    if (!seen.add(pos) || !level.isLoaded(pos))
                        continue;
                    TrackPiece.addStraights(level, pos, pieces);
                    if (level.getBlockEntity(pos) instanceof TrackBlockEntity track)
                        TrackPiece.addCurves(track, pieces);
                }
        return pieces;
    }
}
