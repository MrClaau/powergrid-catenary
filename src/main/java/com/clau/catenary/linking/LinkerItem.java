package com.clau.catenary.linking;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/**
 * Joins two blocks of the signalling: a speed sign to its balise, a switch machine to the screen that shows where it
 * goes, a signal or a switch to the dynamic sign that slows trains for them. Click one and then the other, in either
 * order; clicking a pair that is joined parts it. Sneaking in the air forgets the first one.
 */
public class LinkerItem extends Item {
    public LinkerItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Player player = context.getPlayer();
        var be = level.getBlockEntity(pos);
        if (!(be instanceof Linkable))
            return InteractionResult.PASS;
        if (level.isClientSide)
            return InteractionResult.SUCCESS;
        ItemStack stack = context.getItemInHand();
        BlockPos first = first(stack);
        if (first == null || first.equals(pos)) {
            remember(stack, first == null ? pos : null);
            tell(player, first == null ? Component.translatable("powergrid_catenary.linker.first", be.getBlockState().getBlock().getName())
                    : Component.translatable("powergrid_catenary.linker.forgot"), ChatFormatting.WHITE);
            return InteractionResult.SUCCESS;
        }
        remember(stack, null);
        var other = level.getBlockEntity(first);
        if (!(other instanceof Linkable otherLinkable)) {
            tell(player, Component.translatable("powergrid_catenary.linker.gone"), ChatFormatting.RED);
            return InteractionResult.SUCCESS;
        }
        if (!first.closerThan(pos, Linkable.REACH)) {
            tell(player, Component.translatable("powergrid_catenary.linker.too_far", Linkable.REACH), ChatFormatting.RED);
            return InteractionResult.SUCCESS;
        }
        Boolean joined = ((Linkable) be).link(first, other);
        if (joined == null)
            joined = otherLinkable.link(pos, be);
        if (joined == null)
            tell(player, Component.translatable("powergrid_catenary.linker.no_match", other.getBlockState().getBlock().getName(),
                    be.getBlockState().getBlock().getName()), ChatFormatting.RED);
        else
            tell(player, Component.translatable(joined ? "powergrid_catenary.linker.joined" : "powergrid_catenary.linker.parted",
                    other.getBlockState().getBlock().getName(), be.getBlockState().getBlock().getName()), joined ? ChatFormatting.GREEN : ChatFormatting.GOLD);
        return InteractionResult.SUCCESS;
    }


    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown() && first(stack) != null) {
            if (!level.isClientSide) {
                remember(stack, null);
                tell(player, Component.translatable("powergrid_catenary.linker.forgot"), ChatFormatting.WHITE);
            }
            return InteractionResultHolder.success(stack);
        }
        return InteractionResultHolder.pass(stack);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return first(stack) != null;
    }

    private static BlockPos first(ItemStack stack) {
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return tag.contains("First") ? NbtUtils.readBlockPos(tag, "First").orElse(null) : null;
    }

    private static void remember(ItemStack stack, BlockPos pos) {
        if (pos == null) {
            stack.remove(DataComponents.CUSTOM_DATA);
            return;
        }
        CompoundTag tag = new CompoundTag();
        tag.put("First", NbtUtils.writeBlockPos(pos));
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    private static void tell(Player player, Component message, ChatFormatting colour) {
        if (player != null)
            player.displayClientMessage(message.copy().withStyle(colour), true);
    }
}
