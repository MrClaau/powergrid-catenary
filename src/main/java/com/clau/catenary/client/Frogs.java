package com.clau.catenary.client;

import com.clau.catenary.interlocking.BladeRails;
import com.clau.catenary.interlocking.TurnoutView;
import com.clau.catenary.interlocking.Turnout;
import com.clau.catenary.interlocking.Way;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.function.DoubleUnaryOperator;

/**
 * What a switch on our track has past its blades, where a point machine works it: see {@link Turnout}. The frog, where
 * the two inner rails cross: each ends in the throat and goes on bent as a wing rail, and the two beyond start as one
 * nose between the wings, with the way of a flange left open on each side of it. A check rail inside each outer rail,
 * opposite the frog. And the long sleepers of a switch, which reach from the straight way under the curve for as long
 * as two rows of plain ones would lie over each other; the curve has none of its own there.
 */
final class Frogs {
    private static final double PIXEL = Turnout.PIXEL, GAUGE = Turnout.GAUGE, HEAD = Turnout.HEAD, WING = Turnout.WING;
    /** Above the floor of the track, as the rails of the track have them. */
    private static final double FOOT_FROM = 2 * PIXEL, WEB_FROM = 2.75 * PIXEL, HEAD_FROM = 4.25 * PIXEL, TOP_AT = 5.5 * PIXEL;
    private static final double FOOT_HALF = 1.75 * PIXEL, WEB_HALF = 0.5 * PIXEL;
    /** How far the end of a wing or check rail is bent away, and over what length; how much lower the tip of the nose is. */
    private static final double FLARE = 1.5 * PIXEL, FLARED = 0.35, LOW = 0.5 * PIXEL;
    private static final double EVERY = 0.25;

    private Frogs() {
    }

    /** A line along the track: where it is and what is to its right there. */
    private interface Line {
        Vec3 at(double along);

        Vec3 right(double along);
    }

    private static Line beside(Way way, DoubleUnaryOperator offset) {
        return new Line() {
            @Override
            public Vec3 at(double along) {
                return way.rail(along, offset.applyAsDouble(along));
            }

            @Override
            public Vec3 right(double along) {
                return way.right(along);
            }
        };
    }

    /** The steel it is drawn in. */
    record Steel(Brush top, Brush side, Brush web, Brush foot, Brush rod) {
        Steel lit(int light) {
            return new Steel(top.lit(light), side.lit(light), web.lit(light), foot.lit(light), rod.lit(light));
        }
    }

    /**
     * A length of rail along a line: head, web and foot.
     * @param head half the width of its head; the web and the foot are as much narrower and wider as those of a rail
     * @param foot half the width of its foot, or 0 for none
     */
    private static void rail(Steel steel, Line line, double from, double to, double head, double foot, boolean capFrom, boolean capTo) {
        if (to - from < 1e-4)
            return;
        double web = Math.min(WEB_HALF, head);
        double before = from;
        for (int i = 1; before < to - 1e-6; i++) {
            double here = Math.min(from + i * EVERY, to);
            if (to - here < 0.06)
                here = to;
            Vec3 a = line.at(before), b = line.at(here), ra = line.right(before), rb = line.right(here);
            boolean first = before == from && capFrom, last = here == to && capTo;
            Blades.length(steel.top(), steel.side(), a, ra, head, HEAD_FROM, TOP_AT, b, rb, head, HEAD_FROM, TOP_AT, first);
            Blades.length(null, steel.web(), a, ra, web, WEB_FROM, HEAD_FROM, b, rb, web, WEB_FROM, HEAD_FROM, first);
            if (foot > 0)
                Blades.length(steel.foot(), steel.foot(), a, ra, foot, FOOT_FROM, WEB_FROM, b, rb, foot, FOOT_FROM, WEB_FROM, first);
            if (last) {
                Blades.length(null, steel.side(), b, rb, head, HEAD_FROM, TOP_AT, a, ra, head, HEAD_FROM, TOP_AT, true);
                Blades.length(null, steel.web(), b, rb, web, WEB_FROM, HEAD_FROM, a, ra, web, WEB_FROM, HEAD_FROM, true);
            }
            before = here;
        }
    }

    /** How far the end of a wing is bent away where it stops, growing over its last stretch. */
    private static double flare(double along, double end) {
        return FLARE * Math.clamp((along - (end - FLARED)) / FLARED, 0, 1);
    }

    static void draw(TurnoutView machine, BladeRails rails, Steel steel) {
        Turnout turnout = machine.turnout();
        if (turnout == null || machine.world() == null)
            return;
        if (rails.frog() && turnout.frog != null)
            frog(machine, rails, turnout, steel);
        if (rails.bearers() > 0)
            bearers(machine, rails, turnout, steel);
    }

    private static int light(TurnoutView machine, Vec3 at) {
        BlockPos from = machine.origin();
        return LevelRenderer.getLightColor(machine.world(), BlockPos.containing(from.getX() + at.x, from.getY() + at.y + 0.6, from.getZ() + at.z));
    }

    private static void frog(TurnoutView machine, BladeRails rails, Turnout turnout, Steel steel) {
        Turnout.Frog frog = turnout.frog;
        Way main = turnout.main, branch = turnout.branch;
        double side = turnout.side;
        steel = steel.lit(light(machine, main.at(frog.noseMain())));
        // The inner rail of each way: towards the middle of its own way from it is the side its flange runs on.
        Line ofMain = beside(main, d -> side * GAUGE), ofBranch = beside(branch, d -> -side * GAUGE);
        // Each one up to the throat, then on as a wing beside the other one's line, bent away at its end.
        rail(steel, ofMain, rails.mainFrom(), frog.wingMain(), HEAD / 2, FOOT_HALF, false, false);
        rail(steel, beside(branch, d -> -side * (GAUGE - WING - flare(d, frog.wingEnd()))), frog.wing(), frog.wingEnd(), HEAD / 2, FOOT_HALF, false, true);
        rail(steel, ofBranch, rails.branchFrom(), frog.throat(), HEAD / 2, FOOT_HALF, false, false);
        rail(steel, beside(main, d -> side * (GAUGE - WING - flare(d, frog.wingEndMain()))), frog.throatMain(), frog.wingEndMain(), HEAD / 2, FOOT_HALF, false, true);

        // The nose: one piece of steel from the running edge of one rail to that of the other, lower at its tip.
        double before = frog.noseMain();
        Vec3[] edge = noseAt(turnout, before);
        for (int i = 1; before < frog.endMain() - 1e-6 && edge != null; i++) {
            double here = Math.min(frog.noseMain() + i * EVERY / 2, frog.endMain());
            Vec3[] next = noseAt(turnout, here);
            if (next == null)
                break;
            double lowA = LOW * Math.max(0, 1 - (before - frog.noseMain()) / 0.5), lowB = LOW * Math.max(0, 1 - (here - frog.noseMain()) / 0.5);
            Vec3 a = edge[0].add(edge[1]).scale(0.5), b = next[0].add(next[1]).scale(0.5);
            Vec3 ra = across(edge), rb = across(next);
            double halfA = edge[0].distanceTo(edge[1]) / 2, halfB = next[0].distanceTo(next[1]) / 2;
            boolean tip = before == frog.noseMain();
            Blades.length(steel.top(), steel.side(), a, ra, halfA, HEAD_FROM, TOP_AT - lowA, b, rb, halfB, HEAD_FROM, TOP_AT - lowB, tip);
            double webA = Math.max(0.3 * PIXEL, halfA - (HEAD / 2 - WEB_HALF)), webB = Math.max(0.3 * PIXEL, halfB - (HEAD / 2 - WEB_HALF));
            Blades.length(null, steel.web(), a, ra, webA, WEB_FROM, HEAD_FROM, b, rb, webB, WEB_FROM, HEAD_FROM, tip);
            double footA = halfA + (FOOT_HALF - HEAD / 2) * Math.min(1, halfA / (HEAD / 2)), footB = halfB + (FOOT_HALF - HEAD / 2) * Math.min(1, halfB / (HEAD / 2));
            Blades.length(steel.foot(), steel.foot(), a, ra, footA, FOOT_FROM, WEB_FROM, b, rb, footB, FOOT_FROM, WEB_FROM, tip);
            before = here;
            edge = next;
        }
        // And on as two rails, to where those of the track go on.
        rail(steel, ofMain, frog.endMain(), rails.mainTo(), HEAD / 2, FOOT_HALF, false, false);
        rail(steel, ofBranch, frog.end(), rails.branchTo(), HEAD / 2, FOOT_HALF, false, false);

        // A check rail inside each outer rail, opposite the gap, with both ends bent away.
        double length = Math.clamp(1.2 * (frog.end() - frog.throat()) + 1, 1.5, 3), clear = rails.heel() + 0.5;
        double onMain = (frog.throatMain() + frog.noseMain()) / 2, onBranch = (frog.throat() + frog.nose()) / 2;
        double mainFrom = Math.max(clear, onMain - length / 2), mainTo = Math.min(main.length - 0.1, onMain + length / 2);
        double branchFrom = Math.max(clear, onBranch - length / 2), branchTo = Math.min(branch.length - 0.1, onBranch + length / 2);
        rail(steel, beside(main, d -> -side * (GAUGE - WING - flare(d, mainTo) - flare(-d, -mainFrom))), mainFrom, mainTo, 0.75 * PIXEL, PIXEL, true, true);
        rail(steel, beside(branch, d -> side * (GAUGE - WING - flare(d, branchTo) - flare(-d, -branchFrom))), branchFrom, branchTo, 0.75 * PIXEL, PIXEL, true, true);
    }

    /** The two edges of the nose where the main way is that far along: the one of its own rail and the one of the branch's. */
    private static Vec3[] noseAt(Turnout turnout, double onMain) {
        double onBranch = turnout.inner.back(onMain);
        if (onBranch < 0)
            return null;
        return new Vec3[]{turnout.main.rail(onMain, turnout.side * (GAUGE - HEAD / 2)), turnout.branch.rail(onBranch, -turnout.side * (GAUGE - HEAD / 2))};
    }

    private static Vec3 across(Vec3[] edge) {
        Vec3 flat = new Vec3(edge[1].x - edge[0].x, 0, edge[1].z - edge[0].z);
        return flat.lengthSqr() < 1e-10 ? new Vec3(1, 0, 0) : flat.normalize();
    }

    /** The long sleepers: each one of the straight way goes on under the curve, and holds its rails with clips of its own. */
    private static void bearers(TurnoutView machine, BladeRails rails, Turnout turnout, Steel steel) {
        Way main = turnout.main, branch = turnout.branch;
        double side = turnout.side;
        // As the sleepers lie on a piece of track: two to a block along a row of blocks, three to a block along a diagonal.
        boolean diagonal = main.diagonal();
        double every = diagonal ? Math.sqrt(2) / 3 : 0.5, first = every / 2;
        double blade = turnout.mainIsNormal ? rails.reverse() : rails.normal();
        BlockPos from = machine.origin();
        // The first sleeper of its own that the branch has lies askew, square to the branch: its far end reaches back
        // towards the switch, and the long sleepers stop short of it.
        double last = rails.bearers(), end = turnout.middle.back(last);
        if (end >= 0) {
            double square = Math.abs(branch.right(end).dot(main.right(last)));
            last -= Turnout.SLEEPER * Math.sqrt(Math.max(0, 1 - square * square)) + 4.5 * PIXEL;
        }
        for (double d = first; d < last; d += every) {
            double onBranch = turnout.middle.back(d);
            if (onBranch < 0)
                break;
            double apart = turnout.middle.beside(onBranch);
            if (apart < PIXEL)
                continue;
            Vec3 middle = main.at(d), right = main.right(d).scale(side), up = new Vec3(0, PIXEL, 0);
            BlockState look = TrackLooks.BLOCKS.get(BlockPos.containing(from.getX() + middle.x, from.getY() + middle.y + 0.25, from.getZ() + middle.z));
            int light = light(machine, middle.add(right.scale(Turnout.SLEEPER + apart / 2)));
            Brush wood = steel.rod().lit(light).with(look == null ? TrackLooks.sleeper() : TrackLooks.face(look, Direction.UP));
            // In lengths of a block, so that each shows the whole face of its block.
            for (double done = 0; done < apart - 1e-4; done += 1) {
                Vec3 a = middle.add(right.scale(Turnout.SLEEPER + done)).add(up), b = middle.add(right.scale(Turnout.SLEEPER + Math.min(apart, done + 1))).add(up);
                wood.bar(a, b, 2 * PIXEL, 4 * PIXEL);
            }
            // The rails of the branch, where they are clear of those of the straight way and of the blade.
            Brush clip = steel.rod().lit(light);
            for (Turnout.Trace rail : new Turnout.Trace[]{turnout.outer, turnout.inner}) {
                double there = rail.back(d);
                if (there < 0)
                    continue;
                double beside = rail.beside(there);
                if (rail == turnout.inner ? there < blade + 0.1 || Math.abs(beside - GAUGE) < 6 * PIXEL : beside - GAUGE < 5 * PIXEL)
                    continue;
                // The rail lies askew on the sleeper: its foot is that much wider along it.
                double square = Math.abs(branch.right(there).dot(main.right(d)));
                double reach = FOOT_HALF / Math.max(0.5, square) + 0.6 * PIXEL;
                Vec3 along = new Vec3(-right.z, 0, right.x).scale(PIXEL);
                for (int k = -1; k <= 1; k += 2) {
                    Vec3 at = middle.add(right.scale(beside + k * reach)).add(0, 2.3 * PIXEL, 0);
                    clip.bar(at.subtract(along), at.add(along), 0.6 * PIXEL, PIXEL);
                }
            }
        }
    }
}
