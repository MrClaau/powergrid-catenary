package com.clau.catenary.light;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.level.block.Block;

/** Keeps its colour in the block state it is placed with. */
public class TrainLightItem extends BlockItem {
    public TrainLightItem(Block block, Properties properties) {
        // Without this, a white one from the crafting table would not stack with one that was picked up.
        super(block, properties.component(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY.with(TrainLightBlock.COLOR, LightColor.WHITE)));
    }

    public static LightColor color(ItemStack stack) {
        LightColor color = stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY).get(TrainLightBlock.COLOR);
        return color == null ? LightColor.WHITE : color;
    }

    @Override
    public String getDescriptionId(ItemStack stack) {
        return super.getDescriptionId(stack) + "." + color(stack).getSerializedName();
    }
}
