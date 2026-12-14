package com.clau.catenary.rail;

import com.simibubi.create.content.trains.track.BezierConnection;
import com.simibubi.create.content.trains.track.ITrackBlock;
import com.simibubi.create.content.trains.track.TrackBlockEntity;
import com.simibubi.create.content.trains.track.TrackMaterial;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** What trains run along: one axis of a track block, or a curve between two of them. Points on it are given by a t from 0 to 1. */
public final class TrackPiece {
    /** The same for the same piece, wherever it was found. */
    private final Object id;
    @Nullable
    private final BezierConnection curve;
    private final Vec3 start, end, up;
    private final TrackMaterial material;

    private TrackPiece(Object id, @Nullable BezierConnection curve, Vec3 start, Vec3 end, @Nullable Vec3 up, TrackMaterial material) {
        this.id = id;
        this.curve = curve;
        this.start = start;
        this.end = end;
        this.up = up;
        this.material = material;
    }

    private record Straight(BlockPos pos, int axis) {
    }

    private record Curve(BlockPos from, BlockPos to) {
    }

    static void addStraights(Level level, BlockPos pos, List<TrackPiece> pieces) {
        var state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof ITrackBlock track))
            return;
        Vec3 middle = Vec3.atBottomCenterOf(pos).add(0, track.getElevationAtCenter(level, pos, state), 0);
        var axes = track.getTrackAxes(level, pos, state);
        for (int i = 0; i < axes.size(); i++) {
            Vec3 half = axes.get(i).scale(0.5);
            if (half.horizontalDistanceSqr() > 1e-8)
                pieces.add(new TrackPiece(new Straight(pos.immutable(), i), null, middle.subtract(half), middle.add(half),
                        track.getUpNormal(level, pos, state).normalize(), track.getMaterial()));
        }
    }

    static void addCurves(TrackBlockEntity track, List<TrackPiece> pieces) {
        for (var curve : track.getConnections().values()) {
            var piece = of(curve);
            if (pieces.stream().noneMatch(piece::same))
                pieces.add(piece);
        }
    }

    /** Both ends know a curve, and each of them starts it at itself. Here it always starts at the same one. */
    static TrackPiece of(BezierConnection curve) {
        if (!curve.isPrimary())
            curve = curve.secondary();
        return new TrackPiece(new Curve(curve.bePositions.getFirst(), curve.bePositions.getSecond()), curve,
                curve.getPosition(0), curve.getPosition(1), null, curve.getMaterial());
    }

    public boolean same(TrackPiece other) {
        return id.equals(other.id);
    }

    public Object id() {
        return id;
    }

    public Vec3 at(double t) {
        return curve == null ? start.lerp(end, t) : curve.getPosition(t);
    }

    public Vec3 up(double t) {
        return curve == null ? up : curve.getNormal(t).normalize();
    }

    /** The way it runs, towards the end. */
    public Vec3 along(double t) {
        double from = Math.max(0, t - 0.005), to = Math.min(1, t + 0.005);
        return at(to).subtract(at(from)).normalize();
    }

    public double length() {
        return curve == null ? start.distanceTo(end) : curve.getLength();
    }

    /** From the middle to the tip of the sleepers. 0 if there are none, as on a monorail. */
    public double sleeper() {
        return switch (material.trackType.id.getPath()) {
            case "wide_gauge" -> 1.872;
            case "narrow_gauge" -> 0.934;
            case "monorail" -> 0;
            default -> 1.372;
        };
    }
}
