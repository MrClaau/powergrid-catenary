package com.clau.catenary.interlocking;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.linking.Linkable;
import com.clau.catenary.signal.LinesideBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/** See {@link RouteIndicatorBlock}. */
public class RouteIndicatorBlockEntity extends LinesideBlockEntity implements Linkable {
    private static final int[] NONE = {};
    private BlockPos machine;

    public RouteIndicatorBlockEntity(BlockPos pos, BlockState state) {
        super(PowerGridCatenary.ROUTE_INDICATOR_BE.get(), pos, state);
    }

    @Override
    protected float watts() {
        return 10;
    }

    @Override
    protected int terminals() {
        return 2;
    }

    @Override
    public int[] controlTerminals() {
        return NONE;
    }

    @Override
    public void emit(int terminal, int[] channels) {
    }

    @Override
    public void receive(int terminal, int[] channels, int members) {
    }

    @Override
    public Boolean link(BlockPos pos, BlockEntity other) {
        if (!(other instanceof PointMachineBlockEntity))
            return null;
        machine = pos.equals(machine) ? null : pos.immutable();
        notifyUpdate();
        return machine != null;
    }

    public PointMachineBlockEntity machine() {
        return machine != null && level.isLoaded(machine) && level.getBlockEntity(machine) instanceof PointMachineBlockEntity points ? points : null;
    }

    public Route route() {
        var points = machine();
        return powered() && points != null ? points.route() : Route.OFF;
    }

    @Override
    public void tick() {
        super.tick();
        if (level.isClientSide)
            return;
        Route route = route();
        BlockState state = getBlockState();
        if (state.getValue(RouteIndicatorBlock.ROUTE) != route)
            level.setBlock(worldPosition, state.setValue(RouteIndicatorBlock.ROUTE, route), 3);
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (machine != null)
            tag.put("Machine", NbtUtils.writeBlockPos(machine));
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        machine = tag.contains("Machine") ? NbtUtils.readBlockPos(tag, "Machine").orElse(null) : null;
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        supplyTooltip(tooltip);
        tooltip.add(Component.literal("     ").append(Component.translatable(machine == null ? "powergrid_catenary.points.unlinked"
                : "powergrid_catenary.points.shows", Component.translatable(getBlockState().getValue(RouteIndicatorBlock.ROUTE).key())))
                .withStyle(machine == null ? ChatFormatting.GOLD : ChatFormatting.AQUA));
        return true;
    }
}
