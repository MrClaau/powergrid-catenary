package com.clau.catenary.pantograph;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.level.block.Block;

/** Keeps its colour in the block state it is placed with. */
public class PantographItem extends BlockItem {
    public PantographItem(Block block, Properties properties) {
        // Without this, a white one from the crafting table would not stack with one that was picked up.
        super(block, properties.component(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY.with(PantographBlock.COLOR, DyeColor.WHITE)));
    }

    public static DyeColor color(ItemStack stack) {
        DyeColor color = stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY).get(PantographBlock.COLOR);
        return color == null ? DyeColor.WHITE : color;
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.translatable("powergrid_catenary.pantograph.colored", super.getName(stack), Component.translatable("color.minecraft." + color(stack).getName()));
    }
}
