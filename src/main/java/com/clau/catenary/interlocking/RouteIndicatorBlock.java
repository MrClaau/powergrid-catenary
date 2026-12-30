package com.clau.catenary.interlocking;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.speed.BoardBlock;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/**
 * A route indicator: a black screen that shows with a line of lamps where the switch it is linked to sends the trains.
 * Straight up, or dark, is straight on; slanted to one side is that way. It runs on 120 V.
 */
public class RouteIndicatorBlock extends BoardBlock implements IBE<RouteIndicatorBlockEntity> {
    public static final EnumProperty<Route> ROUTE = EnumProperty.create("route", Route.class);

    public RouteIndicatorBlock(Properties properties) {
        super(properties.lightLevel(state -> state.getValue(ROUTE) == Route.OFF ? 0 : 6));
        registerDefaultState(defaultBlockState().setValue(ROUTE, Route.OFF));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ROUTE);
    }

    @Override
    public Class<RouteIndicatorBlockEntity> getBlockEntityClass() {
        return RouteIndicatorBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends RouteIndicatorBlockEntity> getBlockEntityType() {
        return PowerGridCatenary.ROUTE_INDICATOR_BE.get();
    }
}
