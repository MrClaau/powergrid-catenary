package com.clau.catenary.interlocking;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.control.ControlCable;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;

/**
 * A switch machine: it sets a fork of the track to one way or the other and keeps the other one closed, so that every
 * train goes the way it is set to. It is aimed, like a signal, at the track just before the fork. It runs on 120 V,
 * takes some time to throw, and does not move while a train is over the fork. What sets it: the wrench, a redstone
 * signal (which sets it to the other way), or a control channel (1 for the normal way, 2 for the other one).
 */
public class PointMachineBlock extends HorizontalElectricBlock implements IBE<PointMachineBlockEntity> {
    static final int CONTROL = 2;
    private static final TerminalBoundingBox[] TERMINALS = {
            new TerminalBoundingBox(IDecoratedTerminal.POSITIVE, 3, 7, 4, 5, 9, 6).withColor(IDecoratedTerminal.RED),
            new TerminalBoundingBox(IDecoratedTerminal.NEGATIVE, 11, 7, 4, 13, 9, 6).withColor(IDecoratedTerminal.BLUE),
            new TerminalBoundingBox(IDecoratedTerminal.CONTROL, 7, 7, 4, 9, 9, 6).withColor(IDecoratedTerminal.GREEN)
    };

    public PointMachineBlock(Properties properties) {
        super(properties);
        setTerminalCollection(horizontalNorthTerminals(this, TERMINALS, box(1, 0, 3, 15, 8, 13)));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(HORIZONTAL_FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public InteractionResult onWire(BlockState state, UseOnContext context) {
        return ControlCable.onWire(this, state, context, new int[]{CONTROL}, () -> super.onWire(state, context));
    }

    @Override
    public boolean accepts(ItemStack wire) {
        return true;
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moving) {
        super.neighborChanged(state, level, pos, block, from, moving);
        if (!level.isClientSide)
            withBlockEntityDo(level, pos, PointMachineBlockEntity::redstoneChanged);
    }

    @Override
    public Class<PointMachineBlockEntity> getBlockEntityClass() {
        return PointMachineBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends PointMachineBlockEntity> getBlockEntityType() {
        return PowerGridCatenary.POINT_MACHINE_BE.get();
    }
}
