package com.clau.catenary.thirdrail;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.rail.TrackPiece;
import com.clau.catenary.rail.Tracks;
import com.simibubi.create.content.trains.track.FakeTrackBlock;
import com.simibubi.create.content.trains.track.ITrackBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;

/**
 * Where a third rail goes between two places beside a track: along the track, with a gap wherever another track crosses its
 * way or something stands there, and posts every now and then. Where there is no room at its ends, it begins later and ends
 * sooner. The same on both sides, so the client can show it beforehand.
 */
public final class RailLayout {
    /** Of the top of the rail, above the bottom of the track. */
    public static final double HEIGHT = 0.45;
    public static final double LONGEST = 128;
    private static final double STEP = 0.25;
    /** Distance between posts that is aimed for, and how far one may be moved to find room. */
    private static final double SECTION = 20, LEEWAY = 6;
    /** Pieces of rail shorter than this are left out. */
    private static final double SHORTEST = 1.5;
    /** From the rail to the middle of the post, which stands on the far side from the track. */
    private static final double POST_NEAREST = 0.28, POST_FARTHEST = 1.4, POST_ASIDE = 0.8;
    /** How far from the end of the rail its last post may stand, where there is no room for it at the very end. */
    private static final double POST_FROM_END = 3;

    /**
     * @param track in the middle of the track
     * @param rail  top of the third rail
     * @param out   the way from one to the other
     * @param along how far along the rail it is
     * @param live  whether there is rail here, and not a gap
     */
    public record Point(Vec3 track, Vec3 rail, Vec3 out, double along, boolean live) {
        Point without() {
            return new Point(track, rail, out, along, false);
        }
    }

    /** @param existing whether the post is there already */
    public record Post(int index, BlockPos pos, Direction facing, boolean existing) {
    }

    private final List<Point> points = new ArrayList<>();
    private final List<Post> posts = new ArrayList<>();
    @Nullable
    private String problem;

    private RailLayout() {
    }

    public List<Point> points() {
        return points;
    }

    public List<Post> posts() {
        return posts;
    }

    /** What keeps it from being laid, as the end of a translation key, or null if it can be. */
    @Nullable
    public String problem() {
        return problem;
    }

    public double length() {
        return points.isEmpty() ? 0 : points.getLast().along;
    }

    public int items() {
        return Math.max(1, (int) Math.ceil(length() - 0.01));
    }

    public int gaps() {
        int gaps = 0;
        for (int i = 1; i < points.size(); i++)
            if (points.get(i - 1).live && !points.get(i).live)
                gaps++;
        return gaps;
    }

    public static RailLayout between(Level level, Anchor from, Anchor to) {
        var layout = new RailLayout();
        layout.problem = layout.plan(level, from, to);
        return layout;
    }

    @Nullable
    private String plan(Level level, Anchor from, Anchor to) {
        if (from.post().isPresent() && from.post().equals(to.post()) || from.track().distanceTo(to.track()) < SHORTEST)
            return "too_short";
        if (from.track().distanceTo(to.track()) > LONGEST)
            return "too_long";
        var legs = Tracks.route(level, spots(level, from), spots(level, to), LONGEST);
        if (legs == null)
            return "no_way";
        // A post already stands on one side. Without one, the first click decides.
        Anchor side = from.post().isPresent() || to.post().isEmpty() ? from : to;
        if (!follow(legs, side, side == from))
            return "monorail";
        if (points.size() < 2 || length() < SHORTEST)
            return "too_short";
        // Where it goes on from another rail, the two have to meet.
        if (to.post().isPresent() && points.getLast().rail.distanceTo(to.rail()) > 0.5)
            return "other_side";
        cut(level, legs, from, to);
        // The rail begins where there is room for it, and that may be some way past the place that was clicked. So the rail
        // of a siding can be asked for from before the turnout: it begins where the rail of the main line leaves its way,
        // or once it is across the other track, and not a step later than it has to.
        int first = 0, last = points.size() - 1;
        while (first <= last && !points.get(first).live)
            first++;
        while (last > first && !points.get(last).live)
            last--;
        if (first > last)
            return "no_room";
        boolean wholeStart = first == 0, wholeEnd = last == points.size() - 1;
        keep(first, last);
        // A post that was clicked is only of use to an end that is still at it.
        return place(level, wholeStart ? from : null, wholeEnd ? to : null) ? null : "no_post";
    }

    /** Leaves out all before one point and after another one. */
    private void keep(int first, int last) {
        List<Point> kept = List.copyOf(points.subList(first, last + 1));
        points.clear();
        for (Point point : kept)
            points.add(new Point(point.track, point.rail, point.out, point.along - kept.getFirst().along, point.live));
    }

    /** At a turnout a place can be on several tracks at once, and then the way decides which one it is. */
    private static List<Tracks.Spot> spots(Level level, Anchor anchor) {
        var spots = Tracks.spotsNear(level, anchor.track(), 0.3, piece -> piece.sleeper() > 0);
        if (spots.isEmpty())
            return spots;
        double nearest = spots.getFirst().at().distanceTo(anchor.track());
        return spots.stream().filter(spot -> spot.at().distanceTo(anchor.track()) < nearest + 0.1).toList();
    }

    private record Place(TrackPiece piece, double t, Vec3 right) {
    }

    /** @return false if part of the way has no sleepers */
    private boolean follow(List<Tracks.Leg> legs, Anchor side, boolean atStart) {
        List<Place> places = new ArrayList<>();
        for (var leg : legs) {
            if (leg.piece().sleeper() == 0)
                return false;
            if (leg.length() < 1e-4)
                continue;
            int steps = Math.max(1, (int) Math.ceil(leg.length() / STEP));
            for (int i = places.isEmpty() ? 0 : 1; i <= steps; i++) {
                double t = leg.from() + (leg.to() - leg.from()) * i / steps;
                Vec3 along = leg.piece().along(t).scale(leg.forwards() ? 1 : -1);
                places.add(new Place(leg.piece(), t, along.cross(leg.piece().up(t)).normalize()));
            }
        }
        if (places.isEmpty())
            return true;
        boolean right = side.out().dot((atStart ? places.getFirst() : places.getLast()).right) > 0;
        double along = 0;
        for (var place : places) {
            Vec3 track = place.piece.at(place.t), out = right ? place.right : place.right.scale(-1);
            Vec3 rail = Anchor.rail(track, place.piece.up(place.t), out, place.piece.sleeper());
            if (!points.isEmpty())
                along += rail.distanceTo(points.getLast().rail);
            points.add(new Point(track, rail, out, along, true));
        }
        return true;
    }

    private record Crossing(Vec3 at, double clearance) {
        boolean fouls(Vec3 rail) {
            return Math.abs(rail.y - HEIGHT - at.y) < 1 && rail.subtract(at).horizontalDistanceSqr() < clearance * clearance;
        }
    }

    /** Takes out what would be in the way of other trains, in a block, or on top of another third rail. */
    private void cut(Level level, List<Tracks.Leg> legs, Anchor from, Anchor to) {
        AABB box = new AABB(points.getFirst().rail, points.getFirst().rail);
        for (Point point : points)
            box = box.minmax(new AABB(point.rail, point.rail));
        List<Crossing> crossings = new ArrayList<>();
        for (TrackPiece piece : Tracks.piecesIn(level, box.inflate(2.5, 1.5, 2.5))) {
            if (legs.stream().anyMatch(leg -> leg.piece().same(piece)))
                continue;
            int steps = Math.max(2, (int) Math.ceil(piece.length() / STEP));
            for (int i = 0; i <= steps; i++)
                crossings.add(new Crossing(piece.at((double) i / steps), Math.max(0.6, piece.sleeper() - 0.02)));
        }
        AABB around = box.inflate(1);
        var rails = ThirdRailEntity.loaded(level).stream().filter(rail -> rail.getBoundingBox().intersects(around)).toList();
        double length = length();
        for (int i = 0; i < points.size(); i++) {
            Point point = points.get(i);
            // At a post it may go on from another one.
            boolean joined = from.post().isPresent() && point.along < 0.6 || to.post().isPresent() && point.along > length - 0.6;
            if (crossings.stream().anyMatch(crossing -> crossing.fouls(point.rail)) || isBlocked(level, point)
                    || !joined && rails.stream().anyMatch(rail -> rail.isNear(point.rail, 0.3)))
                points.set(i, point.without());
        }
        for (int i = 0; i < points.size(); i++) {
            int end = i;
            while (end < points.size() && points.get(end).live)
                end++;
            if (end > i && points.get(end - 1).along - points.get(i).along < SHORTEST)
                for (int k = i; k < end; k++)
                    points.set(k, points.get(k).without());
            i = end;
        }
    }

    private static boolean isBlocked(Level level, Point point) {
        Vec3 inside = point.rail.subtract(0, 0.12, 0);
        BlockPos pos = BlockPos.containing(inside);
        var state = level.getBlockState(pos);
        if (state.isAir() || state.getBlock() instanceof ITrackBlock || state.getBlock() instanceof FakeTrackBlock)
            return false;
        Vec3 local = inside.subtract(Vec3.atLowerCornerOf(pos));
        return state.getCollisionShape(level, pos).toAabbs().stream().anyMatch(box -> box.contains(local));
    }

    /** @param from where the rail begins if a post may stand there already, and so for its end */
    private boolean place(Level level, @Nullable Anchor from, @Nullable Anchor to) {
        Set<BlockPos> taken = new HashSet<>();
        Post first = end(level, 0, 1, from, taken), last = end(level, points.size() - 1, -1, to, taken);
        if (first == null || last == null || first.index >= last.index)
            return false;
        posts.add(first);
        int sections = Math.max(1, (int) Math.round(length() / SECTION));
        for (int i = 1; i < sections; i++) {
            double ideal = length() * i / sections;
            // Without room for one the section just gets longer.
            IntStream.range(first.index + 1, last.index).filter(k -> Math.abs(points.get(k).along - ideal) < LEEWAY)
                    .filter(k -> points.get(k - 1).live && points.get(k).live && points.get(k + 1).live).boxed()
                    .sorted(Comparator.comparingDouble(k -> Math.abs(points.get(k).along - ideal)))
                    .map(k -> Optional.ofNullable(post(level, k, null, taken))).flatMap(Optional::stream)
                    .findFirst().ifPresent(posts::add);
        }
        posts.add(last);
        return true;
    }

    /**
     * The post at one end of the rail. In the fork of a turnout the other track is where it would stand, and then it stands
     * a little way along the rail, which goes on past it: otherwise the rail would have to begin that much later.
     *
     * @param step 1 to look on from the first point, -1 to look back from the last one
     */
    @Nullable
    private Post end(Level level, int index, int step, @Nullable Anchor anchor, Set<BlockPos> taken) {
        for (int i = index; i >= 0 && i < points.size() && points.get(i).live
                && Math.abs(points.get(i).along - points.get(index).along) <= POST_FROM_END; i += step) {
            Post post = post(level, i, i == index ? anchor : null, taken);
            if (post != null)
                return post;
        }
        return null;
    }

    @Nullable
    private Post post(Level level, int index, @Nullable Anchor anchor, Set<BlockPos> taken) {
        if (anchor != null && anchor.post().isPresent())
            return new Post(index, anchor.post().get(), Direction.NORTH, true);
        Point point = points.get(index);
        Vec3 out = new Vec3(point.out.x, 0, point.out.z).normalize(), along = new Vec3(-out.z, 0, out.x);
        Direction facing = Direction.getNearest(out.x, 0, out.z);
        BlockPos near = BlockPos.containing(point.rail.x, point.track.y + 0.1, point.rail.z), best = null;
        double nearest = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(near.offset(-1, 0, -1), near.offset(1, 0, 1))) {
            Vec3 body = RailPostBlock.middle(pos, facing).subtract(point.rail).multiply(1, 0, 1);
            double away = body.dot(out), aside = Math.abs(body.dot(along));
            if (away < POST_NEAREST || away > POST_FARTHEST || aside > POST_ASIDE || away + aside >= nearest || taken.contains(pos)
                    || !level.isLoaded(pos) || !level.getBlockState(pos).canBeReplaced() || !level.getFluidState(pos).isEmpty()
                    || isInTheWay(level, pos, facing))
                continue;
            nearest = away + aside;
            best = pos.immutable();
        }
        if (best == null)
            return null;
        taken.add(best);
        return new Post(index, best, facing, false);
    }

    private static boolean isInTheWay(Level level, BlockPos pos, Direction facing) {
        Vec3 body = RailPostBlock.middle(pos, facing);
        return Tracks.spotsNear(level, body, 2.2, piece -> true).stream()
                .anyMatch(spot -> spot.at().subtract(body).horizontalDistance() < Math.max(0.8, spot.piece().sleeper() + 0.25));
    }

    /** Puts everything into the world. Only on the server, and only if there is no {@link #problem()}. */
    public void lay(Level level) {
        for (Post post : posts)
            if (!post.existing) {
                level.setBlockAndUpdate(post.pos, PowerGridCatenary.RAIL_POST.get().defaultBlockState()
                        .setValue(HorizontalElectricBlock.HORIZONTAL_FACING, post.facing));
                Point point = points.get(post.index);
                if (level.getBlockEntity(post.pos) instanceof RailPostBlockEntity be)
                    be.setAnchor(new Anchor(point.track, point.rail, Optional.of(post.pos)));
            }
        int used = 0;
        for (int i = 1; i < posts.size(); i++) {
            Post from = posts.get(i - 1), to = posts.get(i);
            // The first and the last piece reach to the ends of the rail, also where their posts stand short of them.
            int start = i == 1 ? 0 : from.index, end = i == posts.size() - 1 ? points.size() - 1 : to.index;
            int until = i == posts.size() - 1 ? items() : (int) Math.round(points.get(to.index).along);
            level.addFreshEntity(ThirdRailEntity.create(level, from.pos, to.pos, points.subList(start, end + 1), Math.max(1, until - used)));
            used = until;
        }
    }
}
