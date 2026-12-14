package com.clau.catenary.thirdrail;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.contact.Collector;
import com.clau.catenary.contact.Frame;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Rides on the side of a train and rubs on the third rail beside it. Its arm slides in and out, because in a bend the middle
 * of a carriage is farther in than its ends.
 */
public class ShoeBlockEntity extends Collector {
    /** How far from its usual place a rail may be for the shoe to go and get it. */
    private static final double SWAY = 0.9, HABIT = 0.03;
    /** How far out from the middle of the block the shoe can get, and how far below and above its bottom. */
    private static final double NEAREST = -0.9, FARTHEST = 2.2, LOWEST = -2.1, HIGHEST = 0.8;
    /** How far it is lifted off the rail while it is retracted. */
    private static final double LIFT = 0.2;
    /** Where it waits until it meets its first rail: at the height of the wheels, if the block is level with the top of them. */
    private static final double IDLE_OUT = 0.6, IDLE_HEIGHT = -0.35;
    /** How fast it moves, in blocks per tick, and how fast it can follow a rail it is already on. */
    private static final double SPEED = 0.1, FOLLOW = 0.5;
    /** Without a rail under it, the shoe hangs this much lower, so that the next one lifts it. */
    private static final double HANG = 0.1;
    /** The shoe and the rail are wide enough to touch without being in line. */
    private static final double CONTACT_GAP = 0.06, OVERLAP = 0.12;

    @Nullable
    private ThirdRailEntity.Touch touch;
    private double out = IDLE_OUT, height = IDLE_HEIGHT;
    private double previousOut = out, previousHeight = height;
    /** Where the last rail was. */
    private double railOut = IDLE_OUT, railHeight = IDLE_HEIGHT;
    private boolean touching;
    /** Where the rail usually is, or NaN if it has never met one. Without a rail it waits for the next one there. */
    private double usualOut = Double.NaN;
    private double usualHeight = IDLE_HEIGHT - LIFT;

    public ShoeBlockEntity(BlockPos pos, BlockState state) {
        super(PowerGridCatenary.SHOE_BE.get(), pos, state, "shoe");
    }

    @Override
    protected List<? extends INamedIconOptions> signals() {
        return List.of(ShoeSignal.values());
    }

    public double out(float partialTicks) {
        return Mth.lerp(partialTicks, previousOut, out);
    }

    /** Of the bottom of the shoe above the bottom of the block. */
    public double height(float partialTicks) {
        return Mth.lerp(partialTicks, previousHeight, height);
    }

    /** Of the rail above the bottom of the block, without the ups and downs of the moment: the beam of the shoe is fixed above it. */
    public double usualHeight() {
        return usualHeight;
    }

    /** Where the rail usually is, like {@link #out}, or where the shoe waits for its first one. */
    public double usualOut() {
        return Double.isNaN(usualOut) ? IDLE_OUT : usualOut;
    }

    @Override
    protected Vec3 tip() {
        return frame().at(out, height, 0);
    }

    @Override
    protected void move() {
        previousOut = out;
        previousHeight = height;
        touch = isUp() ? find(frame()) : null;
        if (touch != null) {
            railOut = touch.out();
            railHeight = touch.height();
        }
        if (touching && touch != null) {
            usualOut = Double.isNaN(usualOut) ? railOut : Mth.lerp(HABIT, usualOut, railOut);
            usualHeight = Mth.lerp(HABIT, usualHeight, railHeight);
        }
        double towardsOut = !isUp() ? IDLE_OUT : touch != null ? railOut : Double.isNaN(usualOut) ? IDLE_OUT : usualOut;
        double towardsHeight = touch != null ? railHeight : isUp() && railHeight != IDLE_HEIGHT ? railHeight - HANG : usualHeight + LIFT;
        double speed = touching && touch != null ? FOLLOW : SPEED;
        // It goes out above the rail before it comes down on it, and off it before it goes back in.
        if (Math.abs(towardsOut - out) > OVERLAP && !touching)
            towardsHeight = Math.max(height, touch != null ? Math.min(HIGHEST, railHeight + 0.1) : height);
        out = approach(out, towardsOut, speed);
        // The rail pushes it up at once.
        height = touch != null && height < railHeight && Math.abs(out - railOut) < OVERLAP ? railHeight : approach(height, towardsHeight, speed);
        touching = touch != null && Math.abs(out - railOut) <= OVERLAP && Math.abs(height - railHeight) <= CONTACT_GAP;
    }

    private static double approach(double from, double to, double step) {
        return from + Math.clamp(to - from, -step, step);
    }

    /** Of two rails, as on either side of the joint between them, it stays with the one that is nearer to the shoe. */
    @Nullable
    private ThirdRailEntity.Touch find(Frame frame) {
        ThirdRailEntity.Touch nearest = null;
        double distance = Double.MAX_VALUE;
        for (var rail : ThirdRailEntity.loaded(level)) {
            var here = rail.touch(frame);
            if (here == null || here.out() < NEAREST || here.out() > FARTHEST || here.height() < LOWEST || here.height() > HIGHEST
                    || Math.abs(here.out() - usualOut) > SWAY)
                continue;
            double away = Math.abs(here.out() - out) + Math.abs(here.height() - height);
            if (away < distance) {
                distance = away;
                nearest = here;
            }
        }
        return nearest;
    }

    @Override
    @Nullable
    protected Conductor touching() {
        return touching && touch != null ? new Conductor(touch.rail(), touch.fraction()) : null;
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putDouble("Out", out);
        tag.putDouble("Height", height);
        tag.putDouble("RailOut", railOut);
        tag.putDouble("UsualOut", usualOut);
        tag.putDouble("UsualHeight", usualHeight);
        tag.putDouble("RailHeight", railHeight);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        // The client moves its own shoe, only its first packet has to place it.
        if (!tag.contains("RailOut") || clientPacket && (out != IDLE_OUT || height != IDLE_HEIGHT))
            return;
        out = previousOut = tag.getDouble("Out");
        height = previousHeight = tag.getDouble("Height");
        railOut = tag.getDouble("RailOut");
        railHeight = tag.getDouble("RailHeight");
        if (tag.contains("UsualHeight"))
            usualHeight = tag.getDouble("UsualHeight");
        usualOut = tag.contains("UsualOut") ? tag.getDouble("UsualOut") : Double.NaN;
    }

    @Override
    protected AABB createRenderBoundingBox() {
        return new AABB(worldPosition).inflate(2, 0, 2).expandTowards(0, LOWEST, 0);
    }
}
