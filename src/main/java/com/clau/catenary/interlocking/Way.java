package com.clau.catenary.interlocking;

import net.minecraft.world.phys.Vec3;

/** The middle of one of the ways out of a fork, as a row of places: what a point machine tells of it. */
public final class Way {
    private final Vec3[] points;
    private final double[] along;
    public final double length;

    /** @param told x, y, z of each place, one after the other */
    public Way(float[] told) {
        points = new Vec3[told.length / 3];
        along = new double[points.length];
        for (int i = 0; i < points.length; i++) {
            points[i] = new Vec3(told[3 * i], told[3 * i + 1], told[3 * i + 2]);
            along[i] = i == 0 ? 0 : along[i - 1] + points[i].distanceTo(points[i - 1]);
        }
        length = points.length < 2 ? 0 : along[points.length - 1];
    }

    private int piece(double d) {
        int low = 0, high = Math.max(0, points.length - 2);
        while (low < high) {
            int middle = (low + high) >>> 1;
            if (along[middle + 1] < d)
                low = middle + 1;
            else
                high = middle;
        }
        return low;
    }

    public Vec3 at(double d) {
        int i = piece(d);
        double span = along[i + 1] - along[i];
        return span < 1e-6 ? points[i] : points[i].lerp(points[i + 1], Math.clamp((d - along[i]) / span, 0, 1));
    }

    /** To the right of the way it runs, flat and of length 1. */
    public Vec3 right(double d) {
        return right(piece(d));
    }

    private Vec3 right(int i) {
        Vec3 run = points[i + 1].subtract(points[i]);
        double flat = Math.hypot(run.x, run.z);
        return flat < 1e-6 ? new Vec3(1, 0, 0) : new Vec3(-run.z / flat, 0, run.x / flat);
    }

    /** A place beside the middle of the track: where a rail is, that far to the right. */
    public Vec3 rail(double d, double offset) {
        return at(d).add(right(d).scale(offset));
    }

    /**
     * Where a place is by this way, seen from above: how far along, and how far to its right. A place past its end
     * is told by its last stretch drawn on.
     */
    public double[] locate(Vec3 place) {
        double best = Double.MAX_VALUE, station = 0, beside = 0;
        for (int i = 0; i + 1 < points.length; i++) {
            double runX = points[i + 1].x - points[i].x, runZ = points[i + 1].z - points[i].z;
            double flat = Math.hypot(runX, runZ);
            if (flat < 1e-6)
                continue;
            double fromX = place.x - points[i].x, fromZ = place.z - points[i].z;
            double on = (fromX * runX + fromZ * runZ) / flat, off = (fromZ * runX - fromX * runZ) / flat;
            boolean last = i + 2 == points.length;
            double within = Math.clamp(on, 0, last ? Double.MAX_VALUE : flat);
            double far = Math.hypot(on - within, off);
            if (far < best - 1e-9) {
                best = far;
                station = along[i] + within * (along[i + 1] - along[i]) / flat;
                beside = off;
            }
        }
        return new double[]{station, beside};
    }

    /** How far it runs dead straight from its start, seen from above. */
    public double straight() {
        if (points.length < 2)
            return 0;
        Vec3 first = right(0);
        for (int i = 1; i + 1 < points.length; i++)
            if (first.distanceToSqr(right(i)) > 1e-5)
                return along[i];
        return length;
    }

    /** Whether it starts along a diagonal of the blocks rather than along a row of them. */
    public boolean diagonal() {
        if (points.length < 2)
            return false;
        Vec3 first = right(0);
        return Math.abs(Math.abs(first.x) - Math.abs(first.z)) < 0.2;
    }
}
