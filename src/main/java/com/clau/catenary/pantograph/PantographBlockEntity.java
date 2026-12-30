package com.clau.catenary.pantograph;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.contact.Collector;
import com.clau.catenary.contact.ContactWire;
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

public class PantographBlockEntity extends Collector {
    /** Height of the collector strip above the bottom of the block, folded and at full reach. */
    public static final double FOLDED = 0.5;
    public static final double REACH = 3.75;
    private static final double LOWEST_WIRE = 0.75;

    /** How fast the springs push the strip up, in blocks per tick. The wire pushes it down as fast as it has to. */
    private static final double RISE_SPEED = 0.12;
    private static final double FOLD_SPEED = 0.1;
    /** The arm gathers speed by this much each tick, and slows down before it arrives. */
    private static final double ACCELERATION = 0.012, SLOWEST = 0.02, EASING = 0.2;
    /** How far the strip may lag behind the wire before they part. */
    private static final double CONTACT_GAP = 0.05;

    private ContactWire.Hit hit;
    private double height = FOLDED;
    private double previousHeight = FOLDED;
    private double speed;
    /** In a ponder scene no wire can be found: how high the one it is shown under hangs, as the scene tells it. */
    private double shownWire = Double.NaN;

    public PantographBlockEntity(BlockPos pos, BlockState state) {
        super(PowerGridCatenary.PANTOGRAPH_BE.get(), pos, state, "pantograph");
    }

    @Override
    protected List<? extends INamedIconOptions> signals() {
        return List.of(PantographSignal.values());
    }

    public float height(float partialTicks) {
        return (float) Mth.lerp(partialTicks, previousHeight, height);
    }

    @Override
    protected Vec3 tip() {
        return frame().at(0, height, 0);
    }

    @Override
    protected void move() {
        previousHeight = height;
        if (!isUp()) {
            hit = null;
            height = Math.max(FOLDED, height - speed(FOLD_SPEED, height - FOLDED));
            return;
        }
        boolean touching = isTouching();
        hit = ContactWire.find(level, frame(), LOWEST_WIRE, REACH, hit == null ? null : hit.wire());
        double target = hit != null ? hit.height() : Double.isNaN(shownWire) ? REACH : shownWire;
        // On the wire the springs have to follow it at once.
        height = Math.min(target, height + (touching ? RISE_SPEED : speed(RISE_SPEED, target - height)));
        if (height == target)
            speed = 0;
    }

    private boolean isTouching() {
        return hit != null && hit.height() - height <= CONTACT_GAP;
    }

    private double speed(double fastest, double distance) {
        if (distance < 1e-6)
            return speed = 0;
        return speed = Math.min(Math.min(speed + ACCELERATION, fastest), SLOWEST + EASING * distance);
    }

    @Override
    @Nullable
    protected Conductor touching() {
        return isTouching() ? new Conductor(hit.wire(), hit.fraction()) : null;
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putDouble("Height", height);
        if (!Double.isNaN(shownWire))
            tag.putDouble("ShownWire", shownWire);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        // The client moves its own arm, only its first packet has to place it.
        if (tag.contains("Height") && (!clientPacket || height == FOLDED))
            height = previousHeight = tag.getDouble("Height");
        if (tag.contains("ShownWire"))
            shownWire = Math.clamp(tag.getDouble("ShownWire"), LOWEST_WIRE, REACH);
    }

    @Override
    protected AABB createRenderBoundingBox() {
        return new AABB(worldPosition).inflate(2.2, 0, 2.2).expandTowards(0, 3.5, 0);
    }
}
