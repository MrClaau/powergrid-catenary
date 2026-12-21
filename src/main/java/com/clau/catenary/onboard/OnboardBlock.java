package com.clau.catenary.onboard;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.function.Function;
import java.util.function.Supplier;

/** The blocks of the train equipment: the antenna, the EVC and the screen. They need no wires; the linker joins them. */
public class OnboardBlock<T extends BlockEntity> extends HorizontalDirectionalBlock implements IBE<T> {
    private final Class<T> type;
    private final Supplier<BlockEntityType<? extends T>> entity;
    private final Function<Direction, VoxelShape> shape;
    private final boolean signals;

    public OnboardBlock(Properties properties, Class<T> type, Supplier<BlockEntityType<? extends T>> entity, Function<Direction, VoxelShape> shape, boolean signals) {
        super(properties);
        this.type = type;
        this.entity = entity;
        this.shape = shape;
        this.signals = signals;
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        throw new UnsupportedOperationException();
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shape.apply(state.getValue(FACING));
    }

    /** The EVC brakes the train through redstone, the harder the stronger: a handbrake of Loconautics beside it, or anything else. */
    @Override
    protected boolean isSignalSource(BlockState state) {
        return signals;
    }

    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return signals && level.getBlockEntity(pos) instanceof EvcBlockEntity evc ? evc.brake() : 0;
    }

    @Override
    protected int getDirectSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return getSignal(state, level, pos, direction);
    }

    @Override
    public Class<T> getBlockEntityClass() {
        return type;
    }

    @Override
    public BlockEntityType<? extends T> getBlockEntityType() {
        return entity.get();
    }
}
