package com.clau.catenary.onboard;

import com.clau.catenary.PowerGridCatenary;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The cab screen: a low wedge no higher than half a block, so that the driver sees the line over it. Like a slab, it
 * goes in the lower or the upper half of its block, after where it is clicked.
 */
public class DmiBlock extends OnboardBlock<DmiBlockEntity> {
    public static final Property<Half> HALF = BlockStateProperties.HALF;

    public DmiBlock(Properties properties) {
        super(properties, DmiBlockEntity.class, () -> PowerGridCatenary.DMI_BE.get(), d -> Shapes.DMI.get(d), false);
        registerDefaultState(defaultBlockState().setValue(HALF, Half.BOTTOM));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(HALF);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        BlockPos pos = context.getClickedPos();
        boolean top = face == Direction.DOWN || face != Direction.UP && context.getClickLocation().y - pos.getY() > 0.5;
        return super.getStateForPlacement(context).setValue(HALF, top ? Half.TOP : Half.BOTTOM);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return (state.getValue(HALF) == Half.TOP ? Shapes.DMI_TOP : Shapes.DMI).get(state.getValue(FACING));
    }

    /** How high the screen sits: half a block up in the upper half. */
    public static double lift(BlockState state) {
        return state.hasProperty(HALF) && state.getValue(HALF) == Half.TOP ? 0.5 : 0;
    }
}
