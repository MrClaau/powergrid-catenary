package com.clau.catenary.client;

import com.clau.catenary.interlocking.BladeRails;
import com.clau.catenary.track.Sleepers;
import com.simibubi.create.content.trains.track.BezierConnection;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The rails of our track that are not drawn, because a point machine draws the blade of a switch in their place: see
 * {@link BladeRails}. What each machine in sight tells is kept here, and each switch stand of another mod, see
 * {@link OtherStands}, where the models of the pieces of track and the curves ask as they are drawn; that is on other
 * threads too.
 */
public final class HiddenRails {
    /** From the middle of our track to the middle of a rail, in blocks. */
    public static final double GAUGE = 15.5 / 16;
    /** By piece of track: 1 for the rail on the lower side of its line, 2 for the other, 3 for both. */
    static final Map<BlockPos, Integer> BLOCKS = new ConcurrentHashMap<>();
    private static final Map<Sleepers.Curve, BladeRails.Turn> TURNS = new ConcurrentHashMap<>();
    private static final Map<BlockPos, BladeRails> MACHINES = new HashMap<>();
    /** What was worked out for a curve, for the way round that it is drawn. */
    private static final Map<Sleepers.Curve, Range> RANGES = new ConcurrentHashMap<>();

    /**
     * The pieces of a curve whose rail is not drawn, counted as it is drawn.
     * @param drawnFrom the end the curve is drawn from, which this was worked out for
     * @param first     which of its two rails: the one Create calls the first
     * @param spans     the first piece without it and the first with it again, and so on
     * @param tiesFrom  the first piece without a sleeper, and the first with one again
     */
    record Range(BlockPos drawnFrom, boolean first, int[] spans, int tiesFrom, int tiesTo) {
        boolean rail(int piece) {
            for (int i = 0; i + 1 < spans.length; i += 2)
                if (piece >= spans[i] && piece < spans[i + 1])
                    return true;
            return false;
        }

        boolean tie(int piece) {
            return piece >= tiesFrom && piece < tiesTo;
        }
    }

    private HiddenRails() {
    }

    /** A machine tells its blades, or with {@code null} that it is gone. */
    public static void set(BlockPos machine, BladeRails rails) {
        BladeRails before = rails == null || rails.none() ? MACHINES.remove(machine) : MACHINES.put(machine.immutable(), rails);
        if (before == null && (rails == null || rails.none()) || rails != null && rails.equals(before))
            return;
        Set<BlockPos> changed = new HashSet<>(BLOCKS.keySet());
        TURNS.values().forEach(turn -> changed.add(turn.forkEnd()));
        TURNS.values().forEach(turn -> changed.add(turn.farEnd()));
        BLOCKS.clear();
        TURNS.clear();
        RANGES.clear();
        for (BladeRails each : MACHINES.values()) {
            for (var piece : each.pieces())
                BLOCKS.merge(piece.pos(), piece.rails(), (a, b) -> a | b);
            for (var turn : each.turns())
                TURNS.put(Sleepers.Curve.of(turn.forkEnd(), turn.farEnd()), turn);
        }
        changed.addAll(BLOCKS.keySet());
        TURNS.values().forEach(turn -> changed.add(turn.forkEnd()));
        TURNS.values().forEach(turn -> changed.add(turn.farEnd()));
        TrackLooks.redraw(changed);
    }

    /** Where the machines and stands that told their blades are. */
    static java.util.List<BlockPos> tellers() {
        return java.util.List.copyOf(MACHINES.keySet());
    }

    static void clear() {
        MACHINES.clear();
        BLOCKS.clear();
        TURNS.clear();
        RANGES.clear();
    }

    /** The pieces of this curve whose rail is not drawn, or {@code null}: nearly always. */
    static Range of(BezierConnection curve) {
        if (TURNS.isEmpty())
            return null;
        BlockPos drawnFrom = curve.bePositions.getFirst();
        Sleepers.Curve key = Sleepers.Curve.of(drawnFrom, curve.bePositions.getSecond());
        BladeRails.Turn turn = TURNS.get(key);
        if (turn == null)
            return null;
        Range range = RANGES.get(key);
        if (range == null || !range.drawnFrom().equals(drawnFrom)) {
            range = work(curve, turn);
            RANGES.put(key, range);
        }
        return range;
    }

    private static Range work(BezierConnection curve, BladeRails.Turn turn) {
        boolean fromFirst = curve.bePositions.getFirst().equals(turn.forkEnd());
        int count = curve.getSegmentCount(), ties = Math.min(count, turn.ties());
        int[] spans = new int[turn.spans().size() / 2 * 2];
        for (int i = 0; i + 1 < spans.length; i += 2) {
            int from = Math.clamp(turn.spans().get(i), 0, count), to = Math.clamp(turn.spans().get(i + 1), 0, count);
            // Counted from the other end where it is drawn from there.
            spans[i] = fromFirst ? from : count - to;
            spans[i + 1] = fromFirst ? to : count - from;
        }
        // Which of its rails Create calls the first is told by its own normal, at the end the blade starts from.
        Vec3 along = null, normal = null;
        for (BezierConnection.Segment segment : curve)
            if (along == null || !fromFirst) {
                along = segment.derivative;
                normal = segment.normal;
            }
        boolean first = true;
        if (along != null && normal != null) {
            Vec3 travel = fromFirst ? along : along.reverse();
            Vec3 right = new Vec3(-travel.z, 0, travel.x);
            first = normal.dot(right) > 0 == turn.right();
        }
        return new Range(curve.bePositions.getFirst(), first, spans, fromFirst ? 0 : count - ties, fromFirst ? ties : count);
    }
}
