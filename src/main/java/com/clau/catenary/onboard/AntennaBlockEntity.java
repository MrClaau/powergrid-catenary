package com.clau.catenary.onboard;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.balise.BaliseBlockEntity;
import com.clau.catenary.linking.Linkable;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import dev.ryanhcode.sable.companion.SableCompanion;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The balise antenna under a train: it reads each balise it goes over, if it goes the way the balise looks, and hands
 * what it says to the EVC it is linked to. It has to be low, near the rails: within {@link #HEIGHT} blocks of them.
 */
public class AntennaBlockEntity extends SmartBlockEntity implements Linkable, IHaveGoggleInformation {
    /** How far to the side of a balise it still reads it, and how high above it. */
    public static final double REACH = 1.25, HEIGHT = 3.5;
    private BlockPos evc;
    private Vec3 last;
    /** The balises it read lately, so that it reads each once when it goes over; with the tick it read them. */
    private final Map<BlockPos, Long> read = new HashMap<>();
    private int count;

    public AntennaBlockEntity(BlockPos pos, BlockState state) {
        super(PowerGridCatenary.ANTENNA_BE.get(), pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
    }

    @Override
    public Boolean link(BlockPos pos, BlockEntity other) {
        if (!(other instanceof EvcBlockEntity))
            return null;
        evc = pos.equals(evc) ? null : pos.immutable();
        notifyUpdate();
        return evc != null;
    }

    public EvcBlockEntity evc() {
        return evc != null && level.isLoaded(evc) && level.getBlockEntity(evc) instanceof EvcBlockEntity unit ? unit : null;
    }

    /** Where it is in the world now, even on a train of Loconautics. */
    public Vec3 where() {
        return SableCompanion.INSTANCE.projectOutOfSubLevel(level, Vec3.atBottomCenterOf(worldPosition));
    }

    @Override
    public void tick() {
        super.tick();
        if (level.isClientSide)
            return;
        Vec3 now = where();
        Vec3 from = last == null ? now : last;
        last = now;
        sweep(from, now);
    }

    /** Reads what it went over, going from one point of the world to another in a tick. Public for the tests. */
    public void sweep(Vec3 from, Vec3 now) {
        long tick = level.getGameTime();
        read.values().removeIf(t -> tick - t > 40);
        Vec3 moved = now.subtract(from);
        if (moved.lengthSqr() < 1e-6)
            return;
        Vec3 middle = from.lerp(now, 0.5);
        for (BaliseBlockEntity balise : Balises.near(level, middle, REACH + moved.length() / 2 + 0.5))
            pass(balise, from, now, moved, tick);
    }

    private void pass(BaliseBlockEntity balise, Vec3 from, Vec3 now, Vec3 moved, long tick) {
        Vec3 spot = balise.spot(), facing = balise.facing();
        if (spot == null || facing == null || read.containsKey(balise.getBlockPos()))
            return;
        if (Math.abs(now.y - spot.y) > HEIGHT)
            return;
        // How near it went to the balise, on the way it moved this tick.
        Vec3 flat = new Vec3(moved.x, 0, moved.z);
        double length2 = flat.lengthSqr();
        Vec3 rel = new Vec3(spot.x - from.x, 0, spot.z - from.z);
        double t = length2 < 1e-9 ? 0 : Math.clamp(rel.dot(flat) / length2, 0, 1);
        if (rel.subtract(flat.scale(t)).lengthSqr() > REACH * REACH)
            return;
        read.put(balise.getBlockPos(), tick);
        if (flat.dot(new Vec3(facing.x, 0, facing.z)) <= 0)
            return;
        count++;
        var unit = evc();
        if (unit != null)
            unit.take(balise.telegram(), LookAhead.from(balise));
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (evc != null)
            tag.put("Evc", NbtUtils.writeBlockPos(evc));
        tag.putInt("Count", count);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        evc = tag.contains("Evc") ? NbtUtils.readBlockPos(tag, "Evc").orElse(null) : null;
        count = tag.getInt("Count");
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(Component.translatable(evc == null ? "powergrid_catenary.onboard.no_evc"
                : "powergrid_catenary.onboard.antenna_linked")).withStyle(evc == null ? ChatFormatting.GOLD : ChatFormatting.GRAY));
        return true;
    }
}
