package com.clau.catenary.client;

import com.clau.catenary.light.HeadlightBlock;
import com.clau.catenary.light.LightColor;
import com.clau.catenary.light.LightKind;
import com.clau.catenary.light.TrainLightBlock;
import com.clau.catenary.light.TrainLightBlockEntity;
import dev.lambdaurora.lambdynlights.api.behavior.DynamicLightBehavior;
import dev.ryanhcode.sable.companion.SableCompanion;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * The cone of light in front of a lamp, for LambDynamicLights: long and narrow for a headlight, a mere glow for a marker. There is a class for each colour because
 * Contraption Lights tells the colour of a behaviour by its class, see contraptionlights/light_colors/train_lights.json.
 */
public abstract class Beam implements DynamicLightBehavior, LightSource {
    /**
     * @param reach    how far it gets when fully lit
     * @param dimReach how far it gets when it only just glows
     * @param start  half the width of the cone at the glass
     * @param spread how much wider it gets on each block
     * @param power  light level near the glass
     */
    private record Shape(double reach, double dimReach, double start, double spread, double power) {
    }

    private static final Shape HEADLIGHT = new Shape(32, 8, 0.7, 0.33, 15), MARKER = new Shape(4, 2, 0.6, 1, 5);
    /** Rays on each side of the cone that look for the first wall. */
    private static final int RAYS = 13;
    /** Ticks between two looks, and what makes up for the light being drawn anew. */
    private static final int PACE = 3;
    private static final double MOVED = 0.2, TURNED = 0.999;

    private final TrainLightBlockEntity light;
    private final LightColor color;
    private final Shape shape;
    private final BlockState looks;
    private volatile Cone cone;
    private volatile boolean changed;
    private volatile long seen;

    protected Beam(TrainLightBlockEntity light) {
        this.light = light;
        this.color = light.color();
        this.shape = light.kind() == LightKind.HEADLIGHT ? HEADLIGHT : MARKER;
        this.looks = light.getBlockState().setValue(TrainLightBlock.GLOW, 2);
        update(true);
    }

    static Beam of(TrainLightBlockEntity light) {
        return switch (light.color()) {
            case WHITE -> new White(light);
            case WARM -> new Warm(light);
            case ORANGE -> new Orange(light);
            case RED -> new Red(light);
            case GREEN -> new Green(light);
            case BLUE -> new Blue(light);
            case PURPLE -> new Purple(light);
        };
    }

    /** On every client tick, as long as the light is there. */
    void update(boolean first) {
        Level level = light.getLevel();
        seen = level.getGameTime();
        if (!first && (seen + light.getBlockPos().getX()) % PACE != 0)
            return;
        Vec3 local = light.getBlockPos().getCenter();
        Vec3 ahead = HeadlightBlock.ahead(light.getBlockState());
        Vec3 from = SableCompanion.INSTANCE.projectOutOfSubLevel(level, local);
        Vec3 to = SableCompanion.INSTANCE.projectOutOfSubLevel(level, local.add(ahead)).subtract(from).normalize();
        double reach = Mth.lerp(light.brightness(), shape.dimReach, shape.reach);
        Cone old = cone;
        // Even when standing still, now and then: somebody may have built a wall in front.
        if (old != null && old.reach == reach && old.from.distanceToSqr(from) < MOVED * MOVED && old.ahead.dot(to) > TURNED
                && seen % 40 >= PACE)
            return;
        Cone now = Cone.look(level, from, to, shape, reach);
        if (old != null && now.sameAs(old))
            return;
        cone = now;
        changed = true;
    }

    @Override
    public double lightAtPos(BlockPos pos, double falloff) {
        return cone.at(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
    }

    @Override
    public BoundingBox getBoundingBox() {
        return cone.box;
    }

    @Override
    public boolean hasChanged() {
        boolean was = changed;
        changed = false;
        return was;
    }

    @Override
    public boolean isRemoved() {
        Level level = light.getLevel();
        // A light whose chunk is gone no longer ticks.
        if (!light.isRemoved() && light.glow() > 0 && light.color() == color && level != null && Math.abs(level.getGameTime() - seen) <= 40)
            return false;
        ALL.remove(this);
        return true;
    }

    @Override
    public List<BlockPos> cells() {
        return cone.cells;
    }

    @Override
    public BlockState looks() {
        return looks;
    }

    /** It is read by the threads that build the chunks, so it never changes. */
    private record Cone(Vec3 from, Vec3 ahead, Vec3 right, Vec3 up, Shape shape, double reach, float[] walls, BoundingBox box,
                        List<BlockPos> cells) {
        static Cone look(Level level, Vec3 from, Vec3 ahead, Shape shape, double reach) {
            Vec3 right = (Math.abs(ahead.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).cross(ahead).normalize();
            Vec3 up = ahead.cross(right).normalize();
            float[] walls = new float[RAYS * RAYS];
            double side = shape.start + shape.spread * reach;
            Vec3 min = from, max = from;
            var pos = new BlockPos.MutableBlockPos();
            Set<BlockPos> cells = new LinkedHashSet<>();
            for (int i = 0; i < RAYS; i++)
                for (int j = 0; j < RAYS; j++) {
                    // Over each block ahead, so that all rays get to the same distance.
                    Vec3 ray = ahead.add(right.scale(shape.spread * slope(i))).add(up.scale(shape.spread * slope(j)));
                    // The colour comes from the middle of the beam and from all that it hits.
                    boolean middle = i == RAYS / 2 && j == RAYS / 2, sample = Math.hypot(slope(i), slope(j)) < 1;
                    BlockPos open = null;
                    double along = 1;
                    for (int step = 0; along < reach; along += 0.75, step++) {
                        pos.set(from.x + ray.x * along, from.y + ray.y * along, from.z + ray.z * along);
                        BlockState state = level.getBlockState(pos);
                        if (state.isSolidRender(level, pos)) {
                            if (sample && open != null)
                                cells.add(open);
                            break;
                        }
                        open = state.getLightEmission(level, pos) == 0 && state.getCollisionShape(level, pos).isEmpty() ? pos.immutable() : null;
                        if (middle && step % 3 == 0 && open != null)
                            cells.add(open);
                    }
                    walls[i * RAYS + j] = (float) along;
                }
            for (int i = -1; i <= 1; i += 2)
                for (int j = -1; j <= 1; j += 2) {
                    Vec3 corner = from.add(ahead.scale(reach)).add(right.scale(i * side)).add(up.scale(j * side));
                    min = new Vec3(Math.min(min.x, corner.x), Math.min(min.y, corner.y), Math.min(min.z, corner.z));
                    max = new Vec3(Math.max(max.x, corner.x), Math.max(max.y, corner.y), Math.max(max.z, corner.z));
                }
            return new Cone(from, ahead, right, up, shape, reach, walls, new BoundingBox(
                    Mth.floor(min.x) - 1, Mth.floor(min.y) - 1, Mth.floor(min.z) - 1, Mth.ceil(max.x) + 1, Mth.ceil(max.y) + 1, Mth.ceil(max.z) + 1), List.copyOf(cells));
        }

        private static double slope(int i) {
            return 2.0 * i / (RAYS - 1) - 1;
        }

        boolean sameAs(Cone other) {
            return reach == other.reach && from.distanceToSqr(other.from) < 1e-4 && ahead.dot(other.ahead) > 0.99999
                    && java.util.Arrays.equals(walls, other.walls);
        }

        double at(double x, double y, double z) {
            double dx = x - from.x, dy = y - from.y, dz = z - from.z;
            double along = dx * ahead.x + dy * ahead.y + dz * ahead.z;
            if (along < 0 || along > reach)
                return 0;
            double sideways = dx * right.x + dy * right.y + dz * right.z, upwards = dx * up.x + dy * up.y + dz * up.z;
            double width = shape.start + shape.spread * along;
            double off = Math.sqrt(sideways * sideways + upwards * upwards) / width;
            if (off >= 1 || hidden(along, sideways, upwards))
                return 0;
            double part = along / reach;
            return shape.power * (0.4 + 0.6 * reach / shape.reach) * Math.min(1, 1.2 - 1.2 * part * part) * Math.min(1, 2.2 * (1 - off));
        }

        /** Behind a wall, as far as the rays around this point can tell. */
        private boolean hidden(double along, double sideways, double upwards) {
            double scale = (RAYS - 1) / 2.0 / shape.spread / Math.max(along, 1);
            int i = Mth.clamp((int) Math.round(sideways * scale + (RAYS - 1) / 2.0), 0, RAYS - 1);
            int j = Mth.clamp((int) Math.round(upwards * scale + (RAYS - 1) / 2.0), 0, RAYS - 1);
            float wall = 0;
            for (int a = Math.max(0, i - 1); a <= Math.min(RAYS - 1, i + 1); a++)
                for (int b = Math.max(0, j - 1); b <= Math.min(RAYS - 1, j + 1); b++)
                    wall = Math.max(wall, walls[a * RAYS + b]);
            return along > wall + 1.5;
        }
    }

    static final class White extends Beam {
        White(TrainLightBlockEntity light) {
            super(light);
        }
    }

    static final class Warm extends Beam {
        Warm(TrainLightBlockEntity light) {
            super(light);
        }
    }

    static final class Orange extends Beam {
        Orange(TrainLightBlockEntity light) {
            super(light);
        }
    }

    static final class Red extends Beam {
        Red(TrainLightBlockEntity light) {
            super(light);
        }
    }

    static final class Green extends Beam {
        Green(TrainLightBlockEntity light) {
            super(light);
        }
    }

    static final class Blue extends Beam {
        Blue(TrainLightBlockEntity light) {
            super(light);
        }
    }

    static final class Purple extends Beam {
        Purple(TrainLightBlockEntity light) {
            super(light);
        }
    }
}
