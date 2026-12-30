package com.clau.catenary.rigid;

import com.clau.catenary.PowerGridCatenary;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;

/**
 * Hangs from a tunnel roof and holds the rigid catenary: an aluminium bar with the contact wire clamped under it. It
 * is turned along the track, and the bar runs through the clamp at its foot.
 */
public class RigidMountBlock extends HorizontalElectricBlock implements IBE<RigidMountBlockEntity> {
    /** Where the contact wire passes, at the bottom of the block. */
    private static final TerminalBoundingBox[] TERMINALS = {
            new TerminalBoundingBox(IDecoratedTerminal.CONNECTOR, 6.5, 0, 6.5, 9.5, 2, 9.5)
    };

    public RigidMountBlock(Properties properties) {
        super(properties);
        setTerminalCollection(horizontalNorthTerminals(this, TERMINALS, box(4, 1.5, 5, 12, 16, 11)));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = defaultBlockState().setValue(HORIZONTAL_FACING, context.getHorizontalDirection());
        return state.canSurvive(context.getLevel(), context.getClickedPos()) ? state : null;
    }

    /** Only under something solid. */
    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.above()).isFaceSturdy(level, pos.above(), Direction.DOWN);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (direction == Direction.UP && !state.canSurvive(level, pos))
            return net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        return super.updateShape(state, direction, neighbor, level, pos, neighborPos);
    }

    @Override
    public boolean accepts(ItemStack wire) {
        return true;
    }

    @Override
    public Class<RigidMountBlockEntity> getBlockEntityClass() {
        return RigidMountBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends RigidMountBlockEntity> getBlockEntityType() {
        return PowerGridCatenary.RIGID_MOUNT_BE.get();
    }
}
