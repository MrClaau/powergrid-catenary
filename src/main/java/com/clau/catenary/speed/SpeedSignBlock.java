package com.clau.catenary.speed;

import com.clau.catenary.PowerGridCatenary;
import com.mojang.serialization.MapCodec;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A fixed speed sign: a white board with the highest speed from here on. It needs no power. With the wrench you set the
 * speed; a balise linked to it with the linker gives that speed to the trains.
 */
public class SpeedSignBlock extends HorizontalDirectionalBlock implements IBE<SpeedSignBlockEntity> {
    public static final MapCodec<SpeedSignBlock> CODEC = simpleCodec(SpeedSignBlock::new);

    public SpeedSignBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, MountedBlock.facing(context));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return MountedBlock.shape(state);
    }

    @Override
    public Class<SpeedSignBlockEntity> getBlockEntityClass() {
        return SpeedSignBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends SpeedSignBlockEntity> getBlockEntityType() {
        return PowerGridCatenary.SPEED_SIGN_BE.get();
    }
}
