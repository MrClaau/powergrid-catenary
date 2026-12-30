package com.clau.catenary.onboard;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.linking.Linkable;
import com.clau.catenary.radio.Radio;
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
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.UUID;

/**
 * The radio antenna on a train: joined to an EVC with the linker, it tells the antennas by the track within reach how
 * fast the train goes and what the EVC is doing, a few times a second. It is part of the speed control of the EVC:
 * with that switched off it is silent, and the traffic control does not see the speed of the train.
 */
public class RadioBlockEntity extends SmartBlockEntity implements Linkable, IHaveGoggleInformation {
    private final CabinetLink link = new CabinetLink();
    /** How many antennas heard it the last time it told, or -1 if it tells nothing. */
    private int heardBy = -1;

    public RadioBlockEntity(BlockPos pos, BlockState state) {
        super(PowerGridCatenary.TRAIN_RADIO_BE.get(), pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
    }

    @Override
    public Boolean link(BlockPos pos, BlockEntity other) {
        if (!(other instanceof EvcBlockEntity))
            return null;
        boolean linked = link.toggle(pos);
        notifyUpdate();
        return linked;
    }

    public EvcBlockEntity evc() {
        return link.find(level);
    }

    /** Where it is in the world now, even on a train of Loconautics. */
    public Vec3 where() {
        return SableCompanion.INSTANCE.projectOutOfSubLevel(level, Vec3.atCenterOf(worldPosition));
    }

    @Override
    public void tick() {
        super.tick();
        if (level.isClientSide || (level.getGameTime() + worldPosition.asLong()) % Radio.EVERY != 0)
            return;
        int now = tell();
        if (now != heardBy) {
            heardBy = now;
            sendData();
        }
    }

    /** Tells the antennas in reach what its EVC knows. Public for the tests. @return how many heard it, or -1 if it is silent */
    public int tell() {
        EvcBlockEntity unit = evc();
        if (unit == null || !unit.speedControl())
            return -1;
        UUID train = com.clau.catenary.interlocking.TrackPlan.trainAt((ServerLevel) level, worldPosition);
        // Not on a train: it tells all the same, as itself.
        if (train == null)
            train = new UUID(0, link.pos().asLong());
        var antennas = Radio.hearing(level, where());
        Radio.Report report = unit.report(train);
        antennas.forEach(antenna -> antenna.hear(report));
        unit.told(antennas.size());
        return antennas.size();
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        link.write(tag, worldPosition);
        if (clientPacket)
            tag.putInt("HeardBy", heardBy);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        link.read(tag, worldPosition);
        if (clientPacket)
            heardBy = tag.getInt("HeardBy");
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(Component.translatable(link.pos() == null ? "powergrid_catenary.onboard.no_evc"
                : "powergrid_catenary.onboard.antenna_linked")).withStyle(link.pos() == null ? ChatFormatting.GOLD : ChatFormatting.GRAY));
        if (link.pos() != null)
            tooltip.add(Component.literal("     ").append(Component.translatable("powergrid_catenary.evc." + (heardBy < 0 ? "radio.off" : heardBy == 0 ? "radio.silent" : "radio.heard")))
                    .withStyle(heardBy > 0 ? ChatFormatting.GREEN : heardBy == 0 ? ChatFormatting.DARK_GRAY : ChatFormatting.GOLD));
        return true;
    }
}
