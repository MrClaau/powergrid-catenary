package com.clau.catenary.thirdrail;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.contact.Frame;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;
import org.patryk3211.powergrid.electricity.wire.IWireEndpoint;
import org.patryk3211.powergrid.electricity.wire.WireEntity;
import org.patryk3211.powergrid.utility.IComplexRaycast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * The third rail between two posts. To Power Grid it is one more wire. It keeps the line it follows itself, so it does not
 * depend on the track once it is laid. In its gaps there is no rail to touch, but the current goes on through a cable.
 */
public class ThirdRailEntity extends WireEntity implements IComplexRaycast {
    /** Before a gap the rail bends down, so that the shoes slide onto it from below. */
    private static final double RAMP = 1.2, RAMP_DEPTH = 0.12;
    /** How far around the middle of the top somebody is touching it. */
    private static final double THICKNESS = 0.08;
    /**
     * Cosine of the greatest angle between a rail and the carriage of a shoe that rides on it. A carriage is the chord of a
     * bend: in the tightest one the ends of a short carriage point forty degrees away from the rail beside them, and those
     * of a long one more than sixty. So this only leaves out rails that run across the train.
     */
    private static final double ACROSS = 0.3;
    /** Half the length of the sole of a shoe: it is still on a rail when its middle is this far past the end of it. */
    private static final double SOLE = 0.25;
    private static final Map<Level, Set<ThirdRailEntity>> LOADED = Collections.synchronizedMap(new WeakHashMap<>());

    /** A stretch without gaps, from one distance along the rail to another. */
    public record Run(double from, double to) {
    }

    /** Along the top of the rail, from the position of the entity. */
    private Vec3[] path;
    /** Whether there is rail between a point of the path and the next one. */
    private boolean[] live;
    private double[] along;
    private final List<Run> runs = new ArrayList<>();
    private boolean joinedStart, joinedEnd;

    public ThirdRailEntity(EntityType<?> type, Level level) {
        super(type, level);
    }

    /** All that are loaded. Only to be used on the thread of the level. */
    public static Set<ThirdRailEntity> loaded(Level level) {
        return LOADED.getOrDefault(level, Set.of());
    }

    public static ThirdRailEntity create(Level level, BlockPos from, BlockPos to, List<RailLayout.Point> points, int items) {
        var rail = new ThirdRailEntity(PowerGridCatenary.THIRD_RAIL_ENTITY.get(), level);
        rail.setItem(PowerGridCatenary.THIRD_RAIL.get(), items);
        rail.setEndpoint1(new BlockWireEndpoint(from, 0));
        rail.setEndpoint2(new BlockWireEndpoint(to, 0));
        Vec3 origin = points.get(points.size() / 2).rail();
        List<Vec3> path = new ArrayList<>();
        List<Boolean> live = new ArrayList<>();
        for (int i = 0; i < points.size(); i++) {
            Vec3 at = points.get(i).rail().subtract(origin);
            boolean here = i > 0 && points.get(i - 1).live() && points.get(i).live();
            int last = path.size() - 1;
            // Straight stretches need no points in between.
            if (last >= 1 && live.getLast() == here && isStraight(path.get(last - 1), path.get(last), at)) {
                path.set(last, at);
                continue;
            }
            if (i > 0)
                live.add(here);
            path.add(at);
        }
        rail.setPos(origin);
        rail.setPath(path.toArray(Vec3[]::new), live);
        rail.setOldPosAndRot();
        return rail;
    }

    private static boolean isStraight(Vec3 a, Vec3 b, Vec3 c) {
        return b.subtract(a).normalize().dot(c.subtract(b).normalize()) > 1 - 1e-7;
    }

    private void setPath(Vec3[] path, List<Boolean> live) {
        this.path = path;
        this.live = new boolean[live.size()];
        along = new double[path.length];
        runs.clear();
        double start = 0;
        for (int i = 0; i < this.live.length; i++) {
            this.live[i] = live.get(i);
            along[i + 1] = along[i] + path[i].distanceTo(path[i + 1]);
            if (this.live[i] && (i == 0 || !this.live[i - 1]))
                start = along[i];
            if (this.live[i] && (i == this.live.length - 1 || !live.get(i + 1)))
                runs.add(new Run(start, along[i + 1]));
        }
        setBoundingBox(makeBoundingBox());
    }

    public boolean hasPath() {
        return path != null && path.length > 1;
    }

    public double length() {
        return along[along.length - 1];
    }

    public List<Run> runs() {
        return runs;
    }

    /** Where the rail is at some distance along it, without the ramps, in the world. */
    public Vec3 at(double distance) {
        int i = segment(distance);
        return position().add(path[i].lerp(path[i + 1], (distance - along[i]) / (along[i + 1] - along[i])));
    }

    public Vec3 direction(double distance) {
        int i = segment(distance);
        return path[i + 1].subtract(path[i]).normalize();
    }

    private int segment(double distance) {
        int i = 0;
        while (i < live.length - 1 && along[i + 1] < distance)
            i++;
        return i;
    }

    /** Distances along a run where the line bends, and others in between so that they are not farther apart than this. */
    public List<Double> stops(Run run, double apart) {
        List<Double> stops = new ArrayList<>(List.of(run.from));
        for (double point : along) {
            if (point <= run.from + 1e-6 || point > run.to + 1e-6)
                continue;
            double last = stops.getLast();
            int steps = (int) Math.ceil((point - last) / apart - 1e-6);
            for (int i = 1; i <= steps; i++)
                stops.add(last + (point - last) * i / steps);
        }
        return stops;
    }

    /** How far the rail is bent down at some distance along it. */
    public double drop(Run run, double distance) {
        double end = Double.MAX_VALUE;
        if (isOpenStart(run))
            end = distance - run.from;
        if (isOpenEnd(run))
            end = Math.min(end, run.to - distance);
        return RAMP_DEPTH * Math.clamp(1 - end / RAMP, 0, 1);
    }

    /** Whether the rail ends there, and does not go on as another one on the same post. */
    public boolean isOpenStart(Run run) {
        return run.from > 1e-6 || !joinedStart;
    }

    public boolean isOpenEnd(Run run) {
        return run.to < length() - 1e-6 || !joinedEnd;
    }

    public boolean isNear(Vec3 point, double reach) {
        if (!hasPath() || !getBoundingBox().inflate(reach).contains(point))
            return false;
        Vec3 local = point.subtract(position());
        for (int i = 0; i < live.length; i++)
            if (live[i] && nearest(path[i], path[i + 1], local).distanceToSqr(local) < reach * reach)
                return true;
        return false;
    }

    /**
     * How far along the rail the place is that is nearest to a point in the world. A post can stand a little way from the end
     * of its rail, and this is where it feeds it.
     */
    public double beside(Vec3 point) {
        Vec3 local = point.subtract(position());
        double beside = 0, least = Double.MAX_VALUE;
        for (int i = 0; i < live.length; i++) {
            Vec3 near = nearest(path[i], path[i + 1], local);
            if (near.distanceToSqr(local) < least) {
                least = near.distanceToSqr(local);
                beside = along[i] + near.distanceTo(path[i]);
            }
        }
        return beside;
    }

    private static Vec3 nearest(Vec3 a, Vec3 b, Vec3 point) {
        Vec3 line = b.subtract(a);
        return a.add(line.scale(Math.clamp(point.subtract(a).dot(line) / Math.max(1e-9, line.lengthSqr()), 0, 1)));
    }

    /**
     * Where a shoe meets the rail.
     *
     * @param fraction 0 at the first end of the rail, 1 at the other one
     * @param out      how far out from the shoe's block
     * @param height   above the bottom of that block
     */
    public record Touch(ThirdRailEntity rail, double fraction, double out, double height) {
    }

    /**
     * The place of the rail right beside a block that looks out from a train, wherever that is: whether it is within reach
     * is for the shoe to say.
     */
    @Nullable
    public Touch touch(Frame frame) {
        if (!hasPath() || isOverheated() || !getBoundingBox().inflate(3).contains(frame.base()))
            return null;
        Vec3 base = frame.base().subtract(position());
        Touch touch = null;
        double least = Double.MAX_VALUE;
        for (int i = 0; i < live.length; i++) {
            if (!live[i])
                continue;
            Vec3 a = path[i].subtract(base), b = path[i + 1].subtract(base);
            double before = a.dot(frame.side()), after = b.dot(frame.side()), length = a.distanceTo(b);
            if (length < 1e-9 || Math.abs(after - before) < ACROSS * length)
                continue;
            // Where it passes the middle of the shoe, or else the end of it that is still under the sole.
            double t = Math.clamp(before / (before - after), 0, 1);
            Vec3 point = a.lerp(b, t);
            double past = Math.abs(point.dot(frame.side())), out = point.dot(frame.forward());
            // On a tight bend of a long rail the same plane can be crossed again far away, so the nearest place counts.
            if (past > SOLE || Math.abs(out) > 3 || past + Math.abs(out) * 1e-3 >= least)
                continue;
            double distance = along[i] + (along[i + 1] - along[i]) * t;
            for (Run run : runs)
                if (distance >= run.from - 1e-6 && distance <= run.to + 1e-6) {
                    least = past + Math.abs(out) * 1e-3;
                    touch = new Touch(this, distance / length(), out, point.dot(frame.up()) - drop(run, distance));
                    break;
                }
        }
        return touch;
    }

    @Override
    public void tick() {
        super.tick();
        if (tickCount % 20 == 1) {
            joinedStart = isJoined(getEndpoint1());
            joinedEnd = isJoined(getEndpoint2());
        }
        if (level().isClientSide && hasPath() && !isOverheated() && getTemperature() >= overheatTemperature - 50) {
            Vec3 at = at(random.nextDouble() * length());
            level().addParticle(ParticleTypes.SMOKE, at.x, at.y, at.z, 0, 0.05, 0);
        }
    }

    private boolean isJoined(@Nullable IWireEndpoint end) {
        for (var other : loaded(level()))
            if (end != null && other != this && (end.equals(other.getEndpoint1()) || end.equals(other.getEndpoint2())))
                return true;
        return false;
    }

    @Override
    public void onAddedToLevel() {
        super.onAddedToLevel();
        show();
    }

    /** The shoes of its level find it from now on. Also for a rail that is drawn without being in its level, as in a scene of Ponder. */
    public void show() {
        LOADED.computeIfAbsent(level(), level -> Collections.newSetFromMap(new WeakHashMap<>())).add(this);
    }

    @Override
    public void onRemovedFromLevel() {
        super.onRemovedFromLevel();
        LOADED.getOrDefault(level(), new HashSet<>()).remove(this);
    }

    @Override
    public void endpointRemoved(IWireEndpoint endpoint) {
        if (endpoint.equals(getEndpoint1()) || endpoint.equals(getEndpoint2()))
            kill();
    }

    /** Posts that are left without any rail or wire go as well. */
    @Override
    public void remove(RemovalReason reason) {
        super.remove(reason);
        if (reason.shouldDestroy() && !level().isClientSide)
            for (var end : new IWireEndpoint[]{getEndpoint1(), getEndpoint2()})
                if (end instanceof BlockWireEndpoint post && level().isLoaded(post.getPos()))
                    level().scheduleTick(post.getPos(), PowerGridCatenary.RAIL_POST.get(), 2);
    }

    @Override
    protected AABB makeBoundingBox() {
        if (!hasPath())
            return super.makeBoundingBox();
        AABB box = new AABB(path[0], path[0]);
        for (Vec3 point : path)
            box = box.minmax(new AABB(point, point));
        return box.inflate(0.12).expandTowards(0, -RailLayout.HEIGHT, 0).move(position());
    }

    @Override
    public AABB getDeSabledBB() {
        return getBoundingBox();
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 192 * 192;
    }

    /** Power Grid gives a shock to whoever touches a bare wire. */
    @Override
    protected boolean isConnectedTo(LivingEntity entity) {
        if (!hasPath() || !super.isConnectedTo(entity))
            return false;
        AABB body = entity.getBoundingBox().inflate(THICKNESS).move(position().scale(-1));
        for (int i = 0; i < live.length; i++)
            if (live[i] && (body.contains(path[i]) || body.clip(path[i], path[i + 1]).isPresent()))
                return true;
        return false;
    }

    /** For the crosshair: the point of the rail that a look from one place to another meets. */
    @Override
    @Nullable
    public Vec3 raycast(Vec3 from, Vec3 to) {
        if (!hasPath())
            return null;
        Vec3 start = from.subtract(position()), look = to.subtract(from);
        double best = 2;
        for (int i = 0; i < live.length; i++) {
            if (!live[i])
                continue;
            // The middle of the rail is a little below its top.
            Vec3 a = path[i].subtract(0, 0.1, 0), line = path[i + 1].subtract(path[i]), between = start.subtract(a);
            double ll = look.lengthSqr(), rr = line.lengthSqr(), lr = look.dot(line), lb = look.dot(between), rb = line.dot(between);
            double even = ll * rr - lr * lr;
            double t = even < 1e-9 ? 0 : Math.clamp((lr * rb - rr * lb) / even, 0, 1);
            double s = Math.clamp((lr * t + rb) / rr, 0, 1);
            t = Math.clamp((lr * s - lb) / ll, 0, 1);
            if (t < best && start.add(look.scale(t)).distanceTo(a.add(line.scale(s))) < 0.14)
                best = t;
        }
        return best > 1 ? null : from.add(look.scale(best));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (!hasPath())
            return;
        int[] data = new int[path.length * 4];
        for (int i = 0; i < path.length; i++) {
            data[4 * i] = Float.floatToIntBits((float) path[i].x);
            data[4 * i + 1] = Float.floatToIntBits((float) path[i].y);
            data[4 * i + 2] = Float.floatToIntBits((float) path[i].z);
            data[4 * i + 3] = i < live.length && live[i] ? 1 : 0;
        }
        tag.putIntArray("Path", data);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        int[] data = tag.getIntArray("Path");
        if (data.length < 8) {
            kill();
            return;
        }
        Vec3[] path = new Vec3[data.length / 4];
        List<Boolean> live = new ArrayList<>();
        for (int i = 0; i < path.length; i++) {
            path[i] = new Vec3(Float.intBitsToFloat(data[4 * i]), Float.intBitsToFloat(data[4 * i + 1]), Float.intBitsToFloat(data[4 * i + 2]));
            if (i < path.length - 1)
                live.add(data[4 * i + 3] == 1);
        }
        setPath(path, live);
    }
}
