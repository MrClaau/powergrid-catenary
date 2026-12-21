package com.clau.catenary.speed;

import net.createmod.catnip.math.VoxelShaper;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.shapes.VoxelShape;

import static net.minecraft.world.level.block.Block.box;

/**
 * Shared by the boards by the track that hang on a girder of Create: they have no post of their own, only two brackets
 * at the back that reach into the block behind. They look at whoever places them.
 */
public final class MountedBlock {
    /** A board one block square, with its face to the north and its brackets to the south. */
    public static final VoxelShaper BOARD = VoxelShaper.forHorizontal(box(1, 1, 5, 15, 15.5, 12), Direction.NORTH);

    private MountedBlock() {
    }

    public static VoxelShape shape(BlockState state) {
        return BOARD.get(state.getValue(BlockStateProperties.HORIZONTAL_FACING));
    }

    public static Direction facing(BlockPlaceContext context) {
        return context.getHorizontalDirection().getOpposite();
    }
}
