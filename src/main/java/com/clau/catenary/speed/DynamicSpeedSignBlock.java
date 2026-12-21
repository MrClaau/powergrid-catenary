package com.clau.catenary.speed;

import com.clau.catenary.PowerGridCatenary;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.world.level.block.entity.BlockEntityType;

/**
 * A dynamic speed sign: a screen that shows one speed, or a lower one when a signal it is linked to is at stop or a
 * switch it is linked to is set to its other way. It runs on 120 V; dark, it gives the trains the lower speed.
 */
public class DynamicSpeedSignBlock extends BoardBlock implements IBE<DynamicSpeedSignBlockEntity> {
    public DynamicSpeedSignBlock(Properties properties) {
        super(properties);
    }

    @Override
    public Class<DynamicSpeedSignBlockEntity> getBlockEntityClass() {
        return DynamicSpeedSignBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends DynamicSpeedSignBlockEntity> getBlockEntityType() {
        return PowerGridCatenary.DYNAMIC_SPEED_SIGN_BE.get();
    }
}
