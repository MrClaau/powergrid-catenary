package com.clau.catenary.client;

import com.clau.catenary.track.RailwayTrackBlock;
import com.simibubi.create.content.trains.track.TrackBlock;
import com.simibubi.create.content.trains.track.TrackShape;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Where our track goes from the flat onto a slope of blocks, or off one. Create lays such a slope a block up for a
 * block along, and the pieces meet at a plain corner: the flat one ends, the slanted one starts. A railway never has
 * a corner in its rails: where the gradient changes they are bent to a curve in the upright plane, a vertical curve,
 * hollow at the foot of the slope and rounded at its top. So the pieces on both sides of such a corner are drawn
 * bent: over three quarters of a block each, the rails rise by the square of how far along they are, which takes
 * them from one gradient to the other with no corner. It is only how they are drawn: a wheel still turns the corner
 * that Create laid, three pixels from the rail at most.
 * <p>
 * At the foot the rails are lifted, and a sleeper lifted with them would hang in the air: so there the bottom of a
 * sleeper stays where it was and only its top goes up, as a deeper sleeper. At the top everything is lowered, into
 * the block that holds the track up.
 */
final class Bends {
    /** How far to each side of the corner the track is bent, in blocks. */
    private static final double REACH = 12 / 16.0;
    /** The tops of the rails of a slope meet those of the flat this far before the face between the two blocks, going up. */
    private static final double BEFORE = 0.726 / 16;
    /** A face longer than this along the track is a rail, and is cut to follow the bend; shorter ones are leant over whole. */
    private static final double LONG = 5 / 16.0;
    private static final int CUTS = 6;
    /** How thick a sleeper is, and how far below the corner of the rails the bottoms of the sleepers of a slope are where they leave the floor. */
    private static final double SLEEPER = 2 / 16.0, UNDER = 2.28 / 16;

    private Bends() {
    }

    /**
     * A corner between the flat and a slope.
     * @param up    the way the slope rises, seen from above
     * @param at    where the corner is, measured along that way from the corner of the block
     * @param foot  whether it is the foot of the slope: the track is lifted there; at the top it is lowered
     */
    record Bend(Direction up, double at, boolean foot) {
        double lift(double x, double y, double z) {
            double past = x * up.getStepX() + z * up.getStepZ() - at, far = Math.abs(past);
            if (far >= REACH)
                return 0;
            double lift = (REACH - far) * (REACH - far) / (4 * REACH);
            if (!foot)
                return -lift;
            // What is on the floor stays there, what is a sleeper's height above it goes all the way up.
            double above = y - Math.max(0, past - UNDER);
            return lift * Math.clamp(above / SLEEPER, 0, 1);
        }
    }

    /** The way a slanted piece of track rises, or {@code null} for one that is not. */
    private static Direction rise(BlockState state) {
        if (!(state.getBlock() instanceof RailwayTrackBlock) || !state.hasProperty(TrackBlock.SHAPE))
            return null;
        var axes = state.getValue(TrackBlock.SHAPE).getAxes();
        if (axes.size() != 1 || Math.abs(axes.getFirst().y) < 1e-6)
            return null;
        Vec3 axis = axes.getFirst();
        return Direction.getNearest(axis.x * Math.signum(axis.y), 0, axis.z * Math.signum(axis.y));
    }

    /** Whether it is a plain flat piece of our track along that line. */
    private static boolean flat(BlockState state, Direction.Axis axis) {
        if (!(state.getBlock() instanceof RailwayTrackBlock) || !state.hasProperty(TrackBlock.SHAPE))
            return false;
        TrackShape shape = state.getValue(TrackBlock.SHAPE);
        return shape == (axis == Direction.Axis.X ? TrackShape.XO : TrackShape.ZO);
    }

    /** Along a way: the face of a block that is behind, going that way, and the one ahead. */
    private static double behind(Direction way) {
        return way.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 0 : -1;
    }

    /** The corners that a piece of our track is part of; nearly always none. */
    static List<Bend> of(BlockGetter level, BlockPos pos, BlockState state) {
        if (!state.hasProperty(TrackBlock.SHAPE))
            return List.of();
        List<Bend> bends = null;
        Direction rise = rise(state);
        if (rise != null) {
            // A slope: flat track before its foot, and flat track a block up after its top.
            if (flat(level.getBlockState(pos.relative(rise.getOpposite())), rise.getAxis()))
                (bends = new ArrayList<>(2)).add(new Bend(rise, behind(rise) - BEFORE, true));
            if (flat(level.getBlockState(pos.relative(rise).above()), rise.getAxis()))
                (bends == null ? bends = new ArrayList<>(1) : bends).add(new Bend(rise, behind(rise) + 1 - BEFORE, false));
        } else {
            TrackShape shape = state.getValue(TrackBlock.SHAPE);
            if (shape != TrackShape.XO && shape != TrackShape.ZO)
                return List.of();
            for (Direction end : shape == TrackShape.XO ? new Direction[]{Direction.WEST, Direction.EAST} : new Direction[]{Direction.NORTH, Direction.SOUTH}) {
                // Flat track: a slope that starts past one of its ends, or one that comes up to it from below.
                if (rise(level.getBlockState(pos.relative(end))) == end)
                    (bends == null ? bends = new ArrayList<>(2) : bends).add(new Bend(end, behind(end) + 1 - BEFORE, true));
                else if (rise(level.getBlockState(pos.relative(end).below())) == end.getOpposite())
                    (bends == null ? bends = new ArrayList<>(2) : bends).add(new Bend(end.getOpposite(), behind(end.getOpposite()) - BEFORE, false));
            }
        }
        return bends == null ? List.of() : bends;
    }

    /** The faces of a piece, bent at its corners. */
    static List<BakedQuad> bend(List<BakedQuad> quads, List<Bend> bends) {
        List<BakedQuad> bent = new ArrayList<>(quads.size() + 32);
        for (BakedQuad quad : quads) {
            List<int[]> parts = List.of(quad.getVertices());
            for (Bend bend : bends) {
                List<int[]> cut = new ArrayList<>();
                for (int[] part : parts)
                    cut(part, bend, cut);
                parts = cut;
            }
            for (int[] part : parts) {
                int[] vertices = part.clone();
                int stride = vertices.length / 4;
                for (int i = 0; i < 4; i++) {
                    float x = Float.intBitsToFloat(vertices[i * stride]), y = Float.intBitsToFloat(vertices[i * stride + 1]), z = Float.intBitsToFloat(vertices[i * stride + 2]);
                    double lift = 0;
                    for (Bend bend : bends)
                        lift += bend.lift(x, y, z);
                    if (lift != 0)
                        vertices[i * stride + 1] = Float.floatToRawIntBits((float) (y + lift));
                }
                bent.add(new BakedQuad(vertices, quad.getTintIndex(), quad.getDirection(), quad.getSprite(), quad.isShade(), quad.hasAmbientOcclusion()));
            }
        }
        return bent;
    }

    private static double along(int[] vertices, int corner, Bend bend) {
        int stride = vertices.length / 4;
        return Float.intBitsToFloat(vertices[corner * stride]) * bend.up().getStepX() + Float.intBitsToFloat(vertices[corner * stride + 2]) * bend.up().getStepZ();
    }

    private static double distance(int[] vertices, int a, int b) {
        int stride = vertices.length / 4;
        double sum = 0;
        for (int k = 0; k < 3; k++) {
            double d = Float.intBitsToFloat(vertices[a * stride + k]) - Float.intBitsToFloat(vertices[b * stride + k]);
            sum += d * d;
        }
        return Math.sqrt(sum);
    }

    /** A face that runs along the track through a bend is cut across where the bend is, into short lengths; any other is kept whole. */
    private static void cut(int[] vertices, Bend bend, List<int[]> out) {
        // Its two long sides are the ones that run along the track: from corner "first" to the next, and the one opposite.
        int first = distance(vertices, 0, 1) + distance(vertices, 2, 3) > distance(vertices, 1, 2) + distance(vertices, 3, 0) ? 0 : 1;
        int a0 = first, a1 = (first + 1) % 4, b1 = (first + 2) % 4, b0 = (first + 3) % 4;
        double fromA = along(vertices, a0, bend), toA = along(vertices, a1, bend), fromB = along(vertices, b0, bend), toB = along(vertices, b1, bend);
        double low = Math.min(Math.min(fromA, toA), Math.min(fromB, toB)), high = Math.max(Math.max(fromA, toA), Math.max(fromB, toB));
        if (Math.abs(toA - fromA) < LONG || Math.abs(toB - fromB) < LONG || high <= bend.at() - REACH || low >= bend.at() + REACH) {
            out.add(vertices);
            return;
        }
        boolean rising = toA > fromA;
        double before = 0, beforeB = 0;
        for (int k = -CUTS; k <= CUTS + 1; k++) {
            double plane = bend.at() + (rising ? k : -k) * REACH / CUTS;
            double here = k > CUTS ? 1 : Math.clamp((plane - fromA) / (toA - fromA), 0, 1), hereB = k > CUTS ? 1 : Math.clamp((plane - fromB) / (toB - fromB), 0, 1);
            if (here - before > 1e-4 || hereB - beforeB > 1e-4) {
                int[] part = vertices.clone();
                mix(vertices, part, a0, a0, a1, before);
                mix(vertices, part, a1, a0, a1, here);
                mix(vertices, part, b1, b0, b1, hereB);
                mix(vertices, part, b0, b0, b1, beforeB);
                out.add(part);
                before = here;
                beforeB = hereB;
            }
        }
    }

    /** Puts a corner of a face somewhere along one of its sides: where it is, and what of its picture it shows. */
    private static void mix(int[] from, int[] to, int corner, int a, int b, double part) {
        int stride = from.length / 4;
        for (int k : new int[]{0, 1, 2, 4, 5}) {
            float one = Float.intBitsToFloat(from[a * stride + k]), other = Float.intBitsToFloat(from[b * stride + k]);
            to[corner * stride + k] = Float.floatToRawIntBits((float) (one + (other - one) * part));
        }
    }
}
