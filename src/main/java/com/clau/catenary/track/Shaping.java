package com.clau.catenary.track;

import net.minecraft.world.phys.Vec3;

/**
 * The shape of a curve that joins two parallel tracks: a reverse curve to a railwayman, an S to Create.
 * <p>
 * Create draws every curve as one sweep between its two ends, pulled towards a point ahead of each end: its handle.
 * How far the handles reach is all that sets the shape, since the ends and the way they point are given by the track.
 * For an S Create has two rules. When the S is less than three times as long as it is wide, the handles reach so far
 * that the middle crosses over at half a right angle, however much room there is, with a tight bend at each end. From
 * three times on, they reach a third of the way, which leaves the middle nearly straight and puts all the turning in
 * two short bends near the ends.
 * <p>
 * A railway wants the opposite: the turning spread over the whole length, so that no part of it is tight. For every
 * length and width there is one reach that makes the tightest part of the S as wide as it can be, and it sits very
 * close to four tenths of the length plus a seventh of the width. That is what the track of this mod uses: the tightest
 * part comes out about a third wider than with the track of Create, and a short S no longer crosses at 45 degrees.
 * Where the two ends are and how they point does not change, so it is laid, broken and run over as ever.
 */
public final class Shaping {
    /** The reach of the handles, as a part of the length of the S and of its width. */
    public static final double ALONG = 0.40, ACROSS = 0.14;
    /** Create lays no S shorter than twice its width, and a shorter one from elsewhere is left as it comes. */
    private static final double LEAST = 1.9;
    /** Where the curve of ours that this thread is working out starts. */
    private static final ThreadLocal<Vec3> OURS = new ThreadLocal<>();

    private Shaping() {
    }

    /** A curve is about to be worked out: of our track if it is given where it starts, of another if not. */
    public static void begin(Vec3 start) {
        if (start == null)
            OURS.remove();
        else
            OURS.set(start);
    }

    public static void end() {
        OURS.remove();
    }

    /**
     * How far the handles of this curve reach, or 0 to leave it as Create has it: for the curves of other tracks, and
     * for those of ours that are not a level S, which are the turns and the slopes.
     */
    public static double handle(Vec3 end1, Vec3 end2, Vec3 axis1, Vec3 axis2) {
        Vec3 ours = OURS.get();
        if (ours == null || !ours.equals(end1))
            return 0;
        if (Math.abs(axis1.y) > 1e-6 || Math.abs(end2.y - end1.y) > 1e-6 || axis1.add(axis2).lengthSqr() > 1e-6)
            return 0;
        return handle(end2.x - end1.x, end2.z - end1.z, axis1.x, axis1.z);
    }

    /** The same from one end to the other and the way the first end points, which is of length one. */
    public static double handle(double dx, double dz, double ax, double az) {
        double along = Math.abs(dx * ax + dz * az), across = Math.abs(dx * az - dz * ax);
        if (across < 1e-3 || along < LEAST * across)
            return 0;
        return ALONG * along + ACROSS * across;
    }
}
