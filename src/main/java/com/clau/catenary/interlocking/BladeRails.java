package com.clau.catenary.interlocking;

import com.clau.catenary.track.RailwayTrackBlock;
import com.clau.catenary.track.Railway;
import com.simibubi.create.content.trains.graph.TrackGraph;
import com.simibubi.create.content.trains.graph.TrackNode;
import com.simibubi.create.content.trains.track.BezierConnection;
import com.simibubi.create.content.trains.track.TrackBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The parts of a switch on the track of this mod that its point machine draws, and what of the track they take the
 * place of. A real switch has two blades: each is the first length of the inner rail of one of the two ways, the rail
 * that lies between the two outer ones. It is planed thin at its tip, lies against the outer rail of the other way when
 * its own way is open and stands off it when it is not. Farther on those two inner rails cross, at the frog: see
 * {@link Turnout}. So where a point machine works a fork, those lengths of rail are not drawn with the track, and the
 * machine draws the blades and the frog instead; the outer rails stay as they are. And the curve that leaves has no
 * sleepers of its own for as long as they would lie over those of the straight way: the machine draws the long ones of
 * a switch.
 * <p>
 * Only on our track: the pieces and curves of the track of Create and of other mods are drawn whole, and nothing can
 * be drawn in the place of a rail that is still there.
 * @param heel       how far from the fork the blades stop moving, in blocks
 * @param side       1 if the other way leaves to the right of the normal one, -1 to the left, 0 if there are no blades
 * @param normal     how far the blade of the normal way reaches, which is where the rail drawn with the track goes on
 * @param mainFrom   from where to where the inner rail of the main way of the {@link Turnout} is not drawn for the
 *                   frog, and the same for the branch; all 0 if it has none
 * @param bearers    how far along the main way its sleepers are the long ones, or 0
 */
public record BladeRails(float heel, int side, float normal, float reverse, List<Piece> pieces, List<Turn> turns,
                         float mainFrom, float mainTo, float branchFrom, float branchTo, float bearers) {
    /** A piece of track with a rail that is not drawn: 1 for the one on the lower side of its line, 2 for the other. */
    public record Piece(BlockPos pos, int rails) {
    }

    /**
     * A curve with a rail that is not drawn over some of its pieces, counted from one end.
     * @param right whether it is the rail to the right, going from that end
     * @param spans the first piece without it and the first with it again, and so on
     * @param ties  how many of its first sleepers are not drawn either
     */
    public record Turn(BlockPos forkEnd, BlockPos farEnd, boolean right, List<Integer> spans, int ties) {
        /** How many pieces from that end have no rail, before the first that has. */
        public int pieces() {
            return spans.size() >= 2 && spans.getFirst() == 0 ? spans.get(1) : 0;
        }
    }

    public static final BladeRails NONE = new BladeRails(0, 0, 0, 0, List.of(), List.of(), 0, 0, 0, 0, 0);
    /** A blade ends where its rail is this far from the one it lies against; never shorter than the least, nor longer than the most. */
    private static final double APART = 0.5, LEAST = 3, MOST = 6;
    /** What it worked out last, which is asked for again and again while nothing changes. */
    private static float[] lastNormal, lastReverse;
    private static Turnout lastTurnout;

    public boolean none() {
        return side == 0;
    }

    public boolean frog() {
        return mainTo > mainFrom && branchTo > branchFrom;
    }

    /** The shape of the switch that these two ways make; the same one for as long as it is asked with the same ways. */
    public static synchronized Turnout turnout(float[] normalLine, float[] reverseLine, int side) {
        if (lastTurnout == null || !Arrays.equals(normalLine, lastNormal) || !Arrays.equals(reverseLine, lastReverse)
                || (lastTurnout.mainIsNormal ? side : -side) != lastTurnout.side) {
            lastTurnout = new Turnout(normalLine, reverseLine, side);
            lastNormal = normalLine.clone();
            lastReverse = reverseLine.clone();
        }
        return lastTurnout;
    }

    /** To which side of the normal way the other one leaves, or 0. */
    static int side(Way normal, Way reverse) {
        double reach = Math.min(Math.min(normal.length, reverse.length), MOST);
        if (reach < 1)
            return 0;
        Vec3 apart = reverse.at(reach).subtract(normal.at(reach));
        return (int) Math.signum(apart.dot(normal.right(reach)));
    }

    /** @param normalLine the middle of each way, as the machine tells it */
    static BladeRails of(Level level, Junction junction, float[] normalLine, float[] reverseLine, double gauge) {
        Way normal = new Way(normalLine), reverse = new Way(reverseLine);
        double reach = Math.min(Math.min(normal.length, reverse.length), MOST);
        int side = side(normal, reverse);
        if (gauge <= 0 || side == 0)
            return NONE;
        gauge = Turnout.GAUGE;
        double heel = reach;
        for (double d = 0.5; d < reach; d += 0.25)
            if (normal.rail(d, side * gauge).distanceTo(reverse.rail(d, side * gauge)) >= APART) {
                heel = d;
                break;
            }
        heel = Math.clamp(heel, Math.min(LEAST, reach), reach);
        Turnout turnout = turnout(normalLine, reverseLine, side);
        // The rail of each way that lies between the outer ones: on the side the other way is.
        Trail first = trail(level, junction.graph(), junction.fork(), junction.normal().next(), normal.length, side > 0);
        Trail second = trail(level, junction.graph(), junction.fork(), junction.reverse().next(), reverse.length, side < 0);
        double firstBlade = first.cover(0, heel), secondBlade = second.cover(0, heel);
        if (firstBlade < 1 || secondBlade < 1 || first.foreign(heel) || second.foreign(heel))
            return NONE;

        Trail main = turnout.mainIsNormal ? first : second, branch = turnout.mainIsNormal ? second : first;
        double mainBlade = turnout.mainIsNormal ? firstBlade : secondBlade, branchBlade = turnout.mainIsNormal ? secondBlade : firstBlade;
        float mainFrom = 0, mainTo = 0, branchFrom = 0, branchTo = 0;
        Turnout.Frog frog = turnout.frog;
        if (frog != null && Math.min(frog.wingMain(), frog.throatMain()) > mainBlade - 1e-3 && frog.throat() > branchBlade - 1e-3
                && main.reaches(frog.endMain()) && branch.reaches(frog.end())) {
            double[] onMain = main.span(Math.min(frog.wingMain(), frog.throatMain()), frog.endMain());
            double[] onBranch = branch.span(frog.throat(), frog.end());
            main.cover(onMain[0], onMain[1]);
            branch.cover(onBranch[0], onBranch[1]);
            mainFrom = (float) Math.max(onMain[0], mainBlade);
            mainTo = (float) onMain[1];
            branchFrom = (float) Math.max(onBranch[0], branchBlade);
            branchTo = (float) onBranch[1];
        }
        // Long sleepers: while those of the branch would lie over those of the main way, where that one is plain
        // straight track on the flat and the branch a curve.
        float bearers = 0;
        double shared = Math.min(turnout.shared, branch.curved());
        if (shared > 1) {
            double onMain = turnout.middle.station(shared);
            if (turnout.main.straight() >= onMain - 1e-3 && main.plain(onMain) && flat(turnout.main, onMain) && flat(turnout.branch, shared)) {
                bearers = (float) onMain;
                branch.bare(shared);
            }
        }
        List<Piece> pieces = new ArrayList<>();
        List<Turn> turns = new ArrayList<>();
        first.tell(pieces, turns);
        second.tell(pieces, turns);
        return new BladeRails((float) Math.min(heel, Math.min(firstBlade, secondBlade)), side, (float) firstBlade, (float) secondBlade,
                List.copyOf(pieces), List.copyOf(turns), mainFrom, mainTo, branchFrom, branchTo, bearers);
    }

    /** How long the two ways have to be told for these parts to be drawn, in blocks. */
    static double needs(BladeRails rails, float[] normalLine, float[] reverseLine) {
        double far = 0;
        if (!rails.none()) {
            Turnout turnout = turnout(normalLine, reverseLine, rails.side());
            Turnout.Frog frog = turnout.frog;
            if (rails.frog() && frog != null)
                far = Math.max(Math.max(frog.end(), frog.endMain()), Math.max(frog.wingEnd(), frog.wingEndMain()));
            if (rails.bearers() > 0)
                far = Math.max(far, Math.max(rails.bearers(), turnout.shared));
            far = Math.max(far, Math.max(Math.max(rails.mainTo(), rails.branchTo()), Math.max(rails.normal(), rails.reverse())));
        }
        return far + 2.5;
    }

    private static boolean flat(Way way, double until) {
        double level = way.at(0).y;
        for (double d = 0; d <= until; d += 0.5)
            if (Math.abs(way.at(d).y - level) > 1e-3)
                return false;
        return true;
    }

    /** One piece of track or of a curve along a way, from where to where it lies, and whether its rail is left out. */
    private static final class Step {
        final BlockPos pos;
        final int rail;
        final BezierConnection turn;
        final boolean fromFirst;
        final int index, count;
        final double from, to;
        boolean hidden, bare;

        Step(BlockPos pos, int rail, BezierConnection turn, boolean fromFirst, int index, int count, double from, double to) {
            this.pos = pos;
            this.rail = rail;
            this.turn = turn;
            this.fromFirst = fromFirst;
            this.index = index;
            this.count = count;
            this.from = from;
            this.to = to;
        }
    }

    /** A way from the fork on, piece by piece, for as long as it is our track. */
    private static final class Trail {
        final List<Step> steps = new ArrayList<>();
        final boolean right;
        /** Where track that is not ours begins, or -1. */
        double foreign = -1;

        Trail(boolean right) {
            this.right = right;
        }

        double end() {
            return steps.isEmpty() ? 0 : steps.getLast().to;
        }

        boolean reaches(double station) {
            return end() >= station - 1e-3;
        }

        boolean foreign(double before) {
            return foreign >= 0 && foreign < before - 1e-3;
        }

        /** The whole pieces that a stretch touches: from where to where they lie. */
        double[] span(double from, double to) {
            double first = to, last = from;
            for (Step step : steps)
                if (step.to > from + 1e-3 && step.from < to - 1e-3) {
                    first = Math.min(first, step.from);
                    last = Math.max(last, step.to);
                }
            return new double[]{first, last};
        }

        /** Leaves out the rail of the pieces that a stretch touches. @return where the last of them ends */
        double cover(double from, double to) {
            double done = 0;
            for (Step step : steps)
                if (step.to > from + 1e-3 && step.from < to - 1e-3) {
                    step.hidden = true;
                    done = Math.max(done, step.to);
                }
            return done;
        }

        /** How far it is a curve from its start. */
        double curved() {
            double until = 0;
            for (Step step : steps) {
                if (step.turn == null)
                    break;
                until = step.to;
            }
            return until;
        }

        /** Whether it is plain pieces of track that far. */
        boolean plain(double until) {
            if (!reaches(until))
                return false;
            for (Step step : steps)
                if (step.from < until - 1e-3 && step.turn != null)
                    return false;
            return true;
        }

        /** Leaves out the sleepers of the curve whose middle is before that. */
        void bare(double until) {
            for (Step step : steps)
                if (step.turn != null && (step.from + step.to) / 2 < until)
                    step.bare = true;
        }

        void tell(List<Piece> pieces, List<Turn> turns) {
            Map<BezierConnection, List<Step>> curves = new LinkedHashMap<>();
            for (Step step : steps) {
                if (step.turn != null)
                    curves.computeIfAbsent(step.turn, turn -> new ArrayList<>()).add(step);
                else if (step.hidden)
                    pieces.add(new Piece(step.pos, step.rail));
            }
            curves.forEach((turn, all) -> {
                List<Integer> spans = new ArrayList<>();
                int ties = 0;
                for (Step step : all) {
                    if (step.bare && step.index == ties)
                        ties++;
                    if (!step.hidden)
                        continue;
                    if (!spans.isEmpty() && spans.getLast() == step.index)
                        spans.set(spans.size() - 1, step.index + 1);
                    else {
                        spans.add(step.index);
                        spans.add(step.index + 1);
                    }
                }
                if (spans.isEmpty() && ties == 0)
                    return;
                boolean fromFirst = all.getFirst().fromFirst;
                turns.add(new Turn(turn.bePositions.get(fromFirst), turn.bePositions.get(!fromFirst), right, List.copyOf(spans), ties));
            });
        }
    }

    /**
     * Along one way from the fork, over whole pieces of track and whole pieces of curve.
     * @param right whether the rail in question is the one to the right, going from the fork
     */
    private static Trail trail(Level level, TrackGraph graph, TrackNode from, TrackNode to, double want, boolean right) {
        Trail trail = new Trail(right);
        double done = 0;
        for (int edges = 0; edges < 24 && done < want - 1e-3; edges++) {
            var ways = graph.getConnectionsFrom(from);
            var edge = ways == null ? null : ways.get(to);
            if (edge == null)
                break;
            if (edge.getTrackMaterial() != Railway.TRACK) {
                trail.foreign = done;
                break;
            }
            double length = edge.getLength();
            Vec3 start = from.getLocation().getLocation(), end = to.getLocation().getLocation();
            if (edge.isTurn()) {
                var turn = edge.getTurn();
                int count = Math.max(1, turn.getSegmentCount());
                double each = length / count;
                boolean fromFirst = turn.starts.getFirst().distanceToSqr(start) <= turn.starts.getSecond().distanceToSqr(start);
                for (int i = 0; i < count; i++)
                    trail.steps.add(new Step(null, 0, turn, fromFirst, i, count, done + i * each, done + (i + 1) * each));
                done += length;
            } else {
                Vec3 run = end.subtract(start);
                int count = (int) Math.round(Math.max(Math.abs(run.x), Math.abs(run.z)));
                if (count < 1)
                    break;
                double each = length / count;
                Vec3 across = new Vec3(-run.z, 0, run.x).scale(right ? 1 : -1);
                boolean whole = true;
                for (int i = 0; i < count; i++) {
                    Vec3 middle = start.add(run.scale((i + 0.5) / count));
                    BlockPos pos = BlockPos.containing(middle.x, middle.y + 0.25, middle.z);
                    BlockState state = level.getBlockState(pos);
                    if (!(state.getBlock() instanceof RailwayTrackBlock)) {
                        trail.foreign = done;
                        whole = false;
                        break;
                    }
                    var axes = state.getValue(TrackBlock.SHAPE).getAxes();
                    if (axes.size() != 1) {
                        whole = false;
                        break;
                    }
                    Vec3 axis = axes.getFirst();
                    trail.steps.add(new Step(pos, across.x * -axis.z + across.z * axis.x > 0 ? 2 : 1, null, false, i, count, done, done + each));
                    done += each;
                }
                if (!whole)
                    break;
            }
            var next = graph.getConnectionsFrom(to);
            if (next == null || next.size() != 2)
                break;
            for (var way : next.keySet())
                if (way != from) {
                    from = to;
                    to = way;
                    break;
                }
        }
        return trail;
    }

    CompoundTag write() {
        CompoundTag tag = new CompoundTag();
        tag.putFloat("Heel", heel);
        tag.putInt("Side", side);
        tag.putFloat("Normal", normal);
        tag.putFloat("Reverse", reverse);
        tag.putLongArray("Pieces", pieces.stream().mapToLong(piece -> piece.pos().asLong()).toArray());
        tag.putIntArray("Rails", pieces.stream().mapToInt(Piece::rails).toArray());
        ListTag list = new ListTag();
        for (Turn turn : turns) {
            CompoundTag one = new CompoundTag();
            one.putLong("Fork", turn.forkEnd().asLong());
            one.putLong("Far", turn.farEnd().asLong());
            one.putIntArray("Spans", turn.spans().stream().mapToInt(Integer::intValue).toArray());
            one.putInt("Ties", turn.ties());
            one.putBoolean("Right", turn.right());
            list.add(one);
        }
        tag.put("Turns", list);
        tag.putFloat("MainFrom", mainFrom);
        tag.putFloat("MainTo", mainTo);
        tag.putFloat("BranchFrom", branchFrom);
        tag.putFloat("BranchTo", branchTo);
        tag.putFloat("Bearers", bearers);
        return tag;
    }

    static BladeRails read(CompoundTag tag) {
        int side = Integer.signum(tag.getInt("Side"));
        if (side == 0)
            return NONE;
        long[] at = tag.getLongArray("Pieces");
        int[] rails = tag.getIntArray("Rails");
        List<Piece> pieces = new ArrayList<>();
        for (int i = 0; i < at.length && i < rails.length; i++)
            pieces.add(new Piece(BlockPos.of(at[i]), rails[i] & 3));
        List<Turn> turns = new ArrayList<>();
        ListTag list = tag.getList("Turns", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag one = list.getCompound(i);
            List<Integer> spans = new ArrayList<>();
            for (int span : one.getIntArray("Spans"))
                spans.add(span);
            turns.add(new Turn(BlockPos.of(one.getLong("Fork")), BlockPos.of(one.getLong("Far")), one.getBoolean("Right"), List.copyOf(spans), one.getInt("Ties")));
        }
        return new BladeRails(tag.getFloat("Heel"), side, tag.getFloat("Normal"), tag.getFloat("Reverse"), List.copyOf(pieces), List.copyOf(turns),
                tag.getFloat("MainFrom"), tag.getFloat("MainTo"), tag.getFloat("BranchFrom"), tag.getFloat("BranchTo"), tag.getFloat("Bearers"));
    }
}
