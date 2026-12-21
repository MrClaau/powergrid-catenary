package com.clau.catenary.speed;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.menu.BarMenu;
import com.clau.catenary.menu.MenuSlot;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BehaviourType;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/** See {@link SpeedSignBlock}. */
public class SpeedSignBlockEntity extends SmartBlockEntity implements SpeedSign, IHaveGoggleInformation, com.clau.catenary.linking.Linkable {
    private static final BehaviourType<BarMenu> SPEED_MENU = new BehaviourType<>("powergrid_catenary_sign_speed");
    /** 80 km/h when it is placed. */
    private int step = 15;

    public SpeedSignBlockEntity(BlockPos pos, BlockState state) {
        super(PowerGridCatenary.SPEED_SIGN_BE.get(), pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        behaviours.add(new BarMenu("powergrid_catenary.menu.speed", this, SPEED_MENU, 0, new MenuSlot(0, () -> 1),
                STEPS - 1, 4, () -> step, s -> {
            step = s;
            notifyUpdate();
        }, s -> SpeedUnit.shown(SpeedSign.kmh(s))));
    }

    @Override
    public int shown() {
        return SpeedSign.kmh(step);
    }

    @Override
    public int forTrains() {
        return shown();
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putInt("Step", step);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        step = tag.contains("Step") ? Math.clamp(tag.getInt("Step"), 0, STEPS - 1) : 15;
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(Component.translatable("powergrid_catenary.sign.limit", SpeedUnit.shown(shown())))
                .withStyle(ChatFormatting.AQUA));
        return true;
    }

    /** Others link to it; it takes nothing itself. */
    @Override
    public Boolean link(BlockPos pos, net.minecraft.world.level.block.entity.BlockEntity other) {
        return null;
    }
}
