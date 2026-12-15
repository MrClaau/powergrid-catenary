package com.clau.catenary.rail;

import com.clau.catenary.PowerGridCatenary;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import dev.ryanhcode.sable.companion.SableCompanion;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;

import java.util.List;

public class RailBondBlockEntity extends ElectricBlockEntity implements IHaveGoggleInformation {
    /** Tracks are drawn three blocks wide, so standing beside one is two blocks from the middle. */
    private static final int TRACK_REACH = 2;

    public RailBondBlockEntity(BlockPos pos, BlockState state) {
        super(PowerGridCatenary.RAIL_BOND_BE.get(), pos, state);
        setLazyTickRate(20);
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(1);
    }

    private boolean bonded;
    private long checked = -1000;

    private boolean isBonded() {
        long now = level.getGameTime();
        if (now - checked >= 20) {
            checked = now;
            bonded = Tracks.isTrackNear(level, worldPosition, TRACK_REACH)
                    || !Tracks.piecesNear(level, Vec3.atCenterOf(worldPosition), TRACK_REACH + 0.5, TRACK_REACH + 0.5, TRACK_REACH + 0.5).isEmpty();
        }
        return bonded;
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        if (level instanceof ServerLevel server)
            RailBonds.of(server).set(worldPosition, SableCompanion.INSTANCE.getContaining(this) == null && isBonded());
    }

    /** Only when the block is really gone, not when its chunk unloads. */
    @Override
    public void remove() {
        if (level instanceof ServerLevel server)
            RailBonds.of(server).set(worldPosition, false);
        super.remove();
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        boolean bonded = isBonded();
        tooltip.add(Component.literal("    ").append(getBlockState().getBlock().getName()));
        tooltip.add(Component.literal("     ").append(Component.translatable(
                        "powergrid_catenary.rail_bond." + (bonded ? "bonded" : "no_track"))
                .withStyle(bonded ? ChatFormatting.GREEN : ChatFormatting.RED)));
        return true;
    }
}
