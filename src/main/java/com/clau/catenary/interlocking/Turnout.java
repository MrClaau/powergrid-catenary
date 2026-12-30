package com.clau.catenary.interlocking;

import net.minecraft.world.phys.Vec3;

/**
 * The shape of a switch on our track, worked out from the middle of its two ways: where its rails cross, and what a
 * real switch has there.
 * <p>
 * A switch has four rails. The two outer ones, the stock rails, run unbroken: one straight, one curved. The two inner
 * ones start as the blades, go on as the closure rails and cross each other at the frog. There a wheel on one of them
 * has to get its flange through the other, so neither can run on: both end short of the place, in the throat, and the
 * two rails beyond start together as one point of steel, the nose. Each of the rails that end is bent to run on a
 * little way beside the nose, a flange's width from it, as a wing rail: it carries the wheel over the gap. And because
 * a wheel is not held sideways while it crosses that gap, each stock rail has a short check rail inside it opposite the
 * frog, which holds the other wheel of the axle and with it the whole axle to its way.
 * <p>
 * The sleepers of a switch are long ones, under both ways at once, for as long as two rows of plain ones would overlap.
 * <p>
 * All of it is told by the "main" way, the straight one of the two, and the "branch" that leaves it to one side. The
 * server works it out to know which rails and sleepers of the track to leave out, and the client to draw what stands
 * in their place: both from the same rows of numbers, so that they agree.
 */
public final class Turnout {
    public static final double PIXEL = 1 / 16.0;
    /** From the middle of our track to the middle of a rail. */
    public static final double GAUGE = 15.5 * PIXEL;
    /** How wide the head of a rail is, the way a flange needs beside it, and so how far a wing or check rail is from its rail, middle to middle. */
    public static final double HEAD = 2 * PIXEL, FLANGE = 1.75 * PIXEL, WING = HEAD + FLANGE;
    /** How wide the nose is where it starts. */
    public static final double TIP = 0.75 * PIXEL;
    /** The nose is one piece until its two rails are this far apart, middle to middle: from there their feet are clear of each other. */
    private static final double WHOLE = 3.5 * PIXEL;
    /** From the middle of the track to the end of a sleeper. */
    public static final double SLEEPER = 22 * PIXEL;
    private static final double STEP = 0.125;

    public final Way main, branch;
    public final boolean mainIsNormal;
    /** To which side of the main way the branch leaves: 1 to the right, -1 to the left. */
    public final int side;
    /** The middle of the branch and its two rails, the inner one being the one that crosses a rail of the main way. */
    public final Trace middle, inner, outer;
    /** The line a wing rail follows beside the inner rail of the branch. */
    public final Trace wing;
    /** Where its rails cross, or {@code null}: where the ways told are too short to see it. */
    public final Frog frog;
    /** How far along the branch two rows of sleepers would overlap, or 0 where that cannot be told. */
    public final double shared;

    /**
     * Where things are along each way, in blocks from the fork.
     * @param throat      along the branch: where its inner rail ends and goes on beside the main way as a wing
     * @param throatMain  the same place along the main way
     * @param wing        along the branch: where the wing of the main way's inner rail starts beside the branch
     * @param wingMain    along the main way: where that rail ends to become it
     * @param nose        where the nose starts, along the branch and along the main way
     * @param end         where the nose is two rails again
     * @param wingEnd     along the branch: how far the wing beside it goes
     * @param wingEndMain along the main way: how far the wing beside it goes
     */
    public record Frog(double throat, double throatMain, double wing, double wingMain, double nose, double noseMain,
                       double end, double endMain, double wingEnd, double wingEndMain) {
    }

    /** @param side to which side of the normal way the other one leaves */
    public Turnout(float[] normalLine, float[] reverseLine, int side) {
        Way normal = new Way(normalLine), reverse = new Way(reverseLine);
        // The main way is the straight one; the normal one if both are, or neither.
        mainIsNormal = normal.straight() >= Math.min(reverse.straight(), 4) - 1e-6;
        main = mainIsNormal ? normal : reverse;
        branch = mainIsNormal ? reverse : normal;
        this.side = mainIsNormal ? side : -side;
        middle = new Trace(0);
        inner = new Trace(-GAUGE);
        outer = new Trace(GAUGE);
        wing = new Trace(-(GAUGE - WING));
        frog = frog();
        double overlap = middle.reach(2 * SLEEPER);
        shared = overlap > 0 ? overlap : 0;
    }

    private Frog frog() {
        double throat = inner.reach(GAUGE - WING), wingFrom = wing.reach(GAUGE);
        double nose = inner.reach(GAUGE - HEAD + TIP), end = inner.reach(GAUGE + WHOLE);
        if (throat <= 0 || wingFrom <= 0 || nose <= throat || end <= nose)
            return null;
        double endMain = inner.station(end), noseMain = inner.station(nose);
        if (end > branch.length - 0.3 || endMain > main.length - 0.3)
            return null;
        // The wings go on beside the nose for a good part of it.
        double past = Math.max(0.5, 0.7 * (end - nose));
        return new Frog(throat, inner.station(throat), wingFrom, wing.station(wingFrom), nose, noseMain, end, endMain,
                Math.min(nose + past, branch.length), Math.min(noseMain + past, main.length));
    }

    /**
     * A line that goes with the branch, a fixed way to one side of its middle, as it is seen from the main way: for
     * each place along the branch, how far along the main way that is and how far to the side.
     */
    public final class Trace {
        /** From the middle of the branch, towards the side it leaves the main way by. */
        private final double offset;
        private final double[] station, beside;

        private Trace(double offset) {
            this.offset = offset;
            int count = branch.length < STEP || main.length < STEP ? 0 : (int) Math.floor(branch.length / STEP) + 1;
            station = new double[count];
            beside = new double[count];
            for (int i = 0; i < count; i++) {
                double[] at = main.locate(at(i * STEP));
                station[i] = at[0];
                beside[i] = side * at[1];
            }
        }

        /** Where it is, that far along the branch. */
        public Vec3 at(double along) {
            return branch.rail(along, side * offset);
        }

        /** How far along the branch it first is that far to the side of the middle of the main way, or -1 if never. */
        public double reach(double want) {
            for (int i = 1; i < beside.length; i++)
                if (beside[i] >= want) {
                    double step = beside[i] - beside[i - 1];
                    return (i - 1 + (step < 1e-9 ? 1 : Math.clamp((want - beside[i - 1]) / step, 0, 1))) * STEP;
                }
            return -1;
        }

        private double read(double[] values, double along) {
            if (values.length == 0)
                return 0;
            double at = Math.clamp(along / STEP, 0, values.length - 1);
            int i = Math.min((int) at, values.length - 2);
            return i < 0 ? values[0] : values[i] + (values[i + 1] - values[i]) * (at - i);
        }

        /** How far along the main way it is, that far along the branch. */
        public double station(double along) {
            return read(station, along);
        }

        /** How far to the side of the middle of the main way it is there. */
        public double beside(double along) {
            return read(beside, along);
        }

        /** How far along the branch it is where the main way is that far along, or -1 if it does not get there. */
        public double back(double mainStation) {
            for (int i = 1; i < station.length; i++)
                if (station[i] >= mainStation) {
                    double step = station[i] - station[i - 1];
                    return (i - 1 + (step < 1e-9 ? 1 : Math.clamp((mainStation - station[i - 1]) / step, 0, 1))) * STEP;
                }
            return -1;
        }
    }

    /** A rail of the main way: the inner one, on the side the branch leaves by, or the outer one. */
    public Vec3 mainRail(double along, boolean inner, double towardsMiddle) {
        return main.rail(along, side * (inner ? 1 : -1) * (GAUGE - towardsMiddle));
    }
}
