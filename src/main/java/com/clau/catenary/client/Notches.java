package com.clau.catenary.client;

import com.clau.catenary.track.RailwayTrackBlock;
import com.simibubi.create.content.trains.track.TrackBlock;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Where two of our tracks cross on the level, a diamond crossing. A wheel has a flange on its inner side that hangs
 * below the top of the rail, and to go over the rails of the other track that flange needs a way through them: so
 * each rail of a real crossing has a groove cut across its head, beside each rail it crosses, on the inner side of
 * that rail. Create draws the four rails one through the other, whole. Here the heads of our rails are cut where the
 * flanges of the other track pass: eight grooves in a crossing, two at each place where two rails meet.
 * <p>
 * The rails meet up to two and a half blocks from the block of the crossing, in the plain pieces around it, so each
 * piece of our track looks for crossings near it and cuts its own rails.
 */
final class Notches {
    private static final double PIXEL = 1 / 16.0, GAUGE = 15.5 * PIXEL;
    /** The head of a rail: half its width, and from where up it is, on a piece that lies flat. */
    private static final double HEAD_HALF = PIXEL, HEAD_FROM = 4.25 * PIXEL, HEAD_TOP = 5.5 * PIXEL;
    /** The groove for a flange: how wide, and how far its middle is from the middle of its track. */
    private static final double WIDE = 1.75 * PIXEL, MIDDLE = GAUGE - HEAD_HALF - WIDE / 2;
    /** How many blocks away a crossing is looked for. */
    private static final int NEAR = 3;

    private Notches() {
    }

    /**
     * The way of the flanges along one rail of a track that crosses: a strip along that track.
     * @param x      the middle of the block of the crossing, from the corner of the piece that is cut
     * @param dx     the way the track runs
     * @param beside how far the middle of the strip is to the side of the middle of the track
     * @param reach  no rails of the crossing meet farther from its middle than this
     */
    record Groove(double x, double z, double dx, double dz, double beside, double reach) {
        /** How far a place is from the middle of the strip, to one side or the other. */
        double from(double px, double pz) {
            return (pz - z) * dx - (px - x) * dz - beside;
        }
    }

    /** The grooves that may cut a piece of our track: those of the crossings near it. Nearly always none. */
    static List<Groove> of(BlockGetter level, BlockPos pos, BlockState state) {
        if (!(state.getBlock() instanceof RailwayTrackBlock) || !state.hasProperty(TrackBlock.SHAPE))
            return List.of();
        for (Vec3 axis : state.getValue(TrackBlock.SHAPE).getAxes())
            if (Math.abs(axis.y) > 1e-6)
                return List.of();
        List<Groove> grooves = null;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int dx = -NEAR; dx <= NEAR; dx++)
            for (int dz = -NEAR; dz <= NEAR; dz++) {
                BlockState there = dx == 0 && dz == 0 ? state : level.getBlockState(at.setWithOffset(pos, dx, 0, dz));
                if (there.getBlock() != state.getBlock() || !there.hasProperty(TrackBlock.SHAPE))
                    continue;
                List<Vec3> axes = there.getValue(TrackBlock.SHAPE).getAxes();
                if (axes.size() != 2)
                    continue;
                Vec3 one = axes.get(0).multiply(1, 0, 1).normalize(), other = axes.get(1).multiply(1, 0, 1).normalize();
                double cos = Math.abs(one.dot(other)), sin = Math.sqrt(Math.max(0, 1 - cos * cos));
                if (sin < 0.3)
                    continue;
                double reach = GAUGE * Math.sqrt(2 * (1 + cos)) / sin + 3 * PIXEL;
                if (grooves == null)
                    grooves = new ArrayList<>(4);
                for (Vec3 way : new Vec3[]{one, other})
                    for (int side = -1; side <= 1; side += 2)
                        grooves.add(new Groove(dx + 0.5, dz + 0.5, way.x, way.z, side * MIDDLE, reach));
            }
        return grooves == null ? List.of() : grooves;
    }

    /** The faces of a piece, with the heads of its rails cut where the grooves pass. */
    static List<BakedQuad> cut(List<BakedQuad> quads, List<Groove> grooves) {
        var rail = TrackLooks.rail();
        List<BakedQuad> out = new ArrayList<>(quads.size() + 16);
        List<int[]> ends = new ArrayList<>();
        for (BakedQuad quad : quads) {
            if (quad.getSprite() != rail || !head(quad)) {
                out.add(quad);
                continue;
            }
            List<int[]> parts = List.of(quad.getVertices());
            ends.clear();
            for (Groove groove : grooves) {
                List<int[]> left = new ArrayList<>(2);
                for (int[] part : parts)
                    cut(part, groove, quad.getDirection() == Direction.UP, left, ends);
                parts = left;
            }
            for (int[] part : parts)
                out.add(part == quad.getVertices() ? quad : new BakedQuad(part, quad.getTintIndex(), quad.getDirection(), quad.getSprite(), quad.isShade(), quad.hasAmbientOcclusion()));
            // The cut ends of the head, each seen from the groove.
            for (int[] end : ends) {
                int stride = end.length / 4;
                double nx = Float.intBitsToFloat(end[stride + 2]) - Float.intBitsToFloat(end[2]), nz = -(Float.intBitsToFloat(end[stride]) - Float.intBitsToFloat(end[0]));
                Direction faces = Direction.getNearest(nx, 0, nz);
                out.add(new BakedQuad(end, quad.getTintIndex(), faces, quad.getSprite(), quad.isShade(), quad.hasAmbientOcclusion()));
                int[] back = end.clone();
                System.arraycopy(end, stride, back, 3 * stride, stride);
                System.arraycopy(end, 3 * stride, back, stride, stride);
                out.add(new BakedQuad(back, quad.getTintIndex(), faces.getOpposite(), quad.getSprite(), quad.isShade(), quad.hasAmbientOcclusion()));
            }
        }
        return out;
    }

    /** Whether a face of a rail is one of its head: the top, the two sides or the underside of it. */
    private static boolean head(BakedQuad quad) {
        int[] vertices = quad.getVertices();
        int stride = vertices.length / 4;
        float top = 0;
        for (int i = 0; i < 4; i++) {
            float y = Float.intBitsToFloat(vertices[i * stride + 1]);
            if (y < HEAD_FROM - 1e-4)
                return false;
            top = Math.max(top, y);
        }
        // The top of the web is as high as the underside of the head, and looks up.
        return quad.getDirection() != Direction.UP || top > HEAD_TOP - 1e-4;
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

    /** What is left of a face when a groove goes across it: the part before and the part after, or all of it, or nothing. */
    private static void cut(int[] vertices, Groove groove, boolean top, List<int[]> out, List<int[]> ends) {
        int stride = vertices.length / 4;
        double half = WIDE / 2;
        double[] from = new double[4];
        boolean above = true, below = true, inside = true;
        for (int i = 0; i < 4; i++) {
            from[i] = groove.from(Float.intBitsToFloat(vertices[i * stride]), Float.intBitsToFloat(vertices[i * stride + 2]));
            above &= from[i] > half - 1e-5;
            below &= from[i] < -half + 1e-5;
            inside &= Math.abs(from[i]) < half + 1e-5;
        }
        if (above || below) {
            out.add(vertices);
            return;
        }
        // Its two long sides, each from one end of the face to the other.
        int first = distance(vertices, 0, 1) + distance(vertices, 2, 3) > distance(vertices, 1, 2) + distance(vertices, 3, 0) ? 0 : 1;
        int a0 = first, a1 = (first + 1) % 4, b1 = (first + 2) % 4, b0 = (first + 3) % 4;
        double alongA = from[a1] - from[a0], alongB = from[b1] - from[b0];
        if (Math.abs(alongA) < 1e-6 || Math.abs(alongB) < 1e-6) {
            // It runs along the groove: in it, or beside it.
            if (!inside)
                out.add(vertices);
            return;
        }
        double inA = Math.clamp(Math.min((-half - from[a0]) / alongA, (half - from[a0]) / alongA), 0, 1), outA = Math.clamp(Math.max((-half - from[a0]) / alongA, (half - from[a0]) / alongA), 0, 1);
        double inB = Math.clamp(Math.min((-half - from[b0]) / alongB, (half - from[b0]) / alongB), 0, 1), outB = Math.clamp(Math.max((-half - from[b0]) / alongB, (half - from[b0]) / alongB), 0, 1);
        // Only where the two tracks of that crossing do meet: the strip goes on, the other track may not.
        double middle = (inA + outA + inB + outB) / 4;
        double mx = 0, mz = 0;
        for (int[] side : new int[][]{{a0, a1}, {b0, b1}}) {
            mx += (Float.intBitsToFloat(vertices[side[0] * stride]) * (1 - middle) + Float.intBitsToFloat(vertices[side[1] * stride]) * middle) / 2;
            mz += (Float.intBitsToFloat(vertices[side[0] * stride + 2]) * (1 - middle) + Float.intBitsToFloat(vertices[side[1] * stride + 2]) * middle) / 2;
        }
        if (Math.hypot(mx - groove.x(), mz - groove.z()) > groove.reach()) {
            out.add(vertices);
            return;
        }
        if (inA > 1e-4 || inB > 1e-4) {
            int[] part = vertices.clone();
            mix(vertices, part, a1, a0, a1, inA);
            mix(vertices, part, b1, b0, b1, inB);
            out.add(part);
            if (top)
                ends.add(end(part, a1, b1));
        }
        if (outA < 1 - 1e-4 || outB < 1 - 1e-4) {
            int[] part = vertices.clone();
            mix(vertices, part, a0, a0, a1, outA);
            mix(vertices, part, b0, b0, b1, outB);
            out.add(part);
            if (top)
                ends.add(end(part, b0, a0));
        }
    }

    /** The end of a head that was cut: from the edge of its top between two corners, down to its underside. */
    private static int[] end(int[] top, int one, int other) {
        int stride = top.length / 4;
        int[] end = new int[top.length];
        for (int i = 0; i < 4; i++) {
            System.arraycopy(top, (i == 0 || i == 3 ? one : other) * stride, end, i * stride, stride);
            if (i >= 2)
                end[i * stride + 1] = Float.floatToRawIntBits((float) (Float.intBitsToFloat(end[i * stride + 1]) - (HEAD_TOP - HEAD_FROM)));
            // No slant of its own to be lit by: the way it faces says how.
            if (stride > 7)
                end[i * stride + 7] = 0;
        }
        return end;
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
