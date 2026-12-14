package com.clau.catenary.thirdrail;

import com.clau.catenary.PowerGridCatenary;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import java.util.List;

/** A click beside a track starts a third rail, and another one lays it up to there. */
public class ThirdRailItem extends Item {
    public ThirdRailItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        Level level = context.getLevel();
        ItemStack stack = context.getItemInHand();
        if (player == null)
            return InteractionResult.PASS;
        Anchor start = stack.get(PowerGridCatenary.RAIL_START);
        if (start != null && player.isShiftKeyDown())
            return cancel(level, player, stack);
        if (level.isClientSide)
            return InteractionResult.SUCCESS;

        Anchor here = Anchor.at(level, context.getClickedPos(), context.getClickLocation(), player.getEyePosition());
        if (here == null)
            return fail(player, "no_track");
        if (start == null) {
            stack.set(PowerGridCatenary.RAIL_START, here);
            player.displayClientMessage(Component.translatable("powergrid_catenary.third_rail.next"), true);
            return InteractionResult.SUCCESS;
        }
        // The post it was to start from may have gone in the meantime.
        if (start.post().isPresent() && !(level.getBlockEntity(start.post().get()) instanceof RailPostBlockEntity)) {
            stack.remove(PowerGridCatenary.RAIL_START);
            return fail(player, "no_way");
        }
        var layout = RailLayout.between(level, start, here);
        if (layout.problem() != null)
            return fail(player, layout.problem());
        int items = layout.items();
        if (!player.isCreative()) {
            if (player.getInventory().countItem(this) < items)
                return fail(player, "items", items);
            player.getInventory().clearOrCountMatchingItems(other -> other.is(this), items, player.inventoryMenu.getCraftSlots());
        }
        layout.lay(level);
        stack.remove(PowerGridCatenary.RAIL_START);
        level.playSound(null, here.rail().x, here.rail().y, here.rail().z, SoundEvents.NETHERITE_BLOCK_PLACE, SoundSource.BLOCKS, 1, 0.8f);
        player.displayClientMessage(summary(layout).withStyle(ChatFormatting.GREEN), true);
        return InteractionResult.SUCCESS;
    }

    public static net.minecraft.network.chat.MutableComponent summary(RailLayout layout) {
        return Component.translatable("powergrid_catenary.third_rail.summary", layout.items(), layout.gaps());
    }

    public static Component problem(String problem, Object... args) {
        return Component.translatable("powergrid_catenary.third_rail." + problem, args).withStyle(ChatFormatting.RED);
    }

    private static InteractionResult fail(Player player, String problem, Object... args) {
        player.displayClientMessage(problem(problem, args), true);
        return InteractionResult.FAIL;
    }

    private static InteractionResult cancel(Level level, Player player, ItemStack stack) {
        if (!level.isClientSide) {
            stack.remove(PowerGridCatenary.RAIL_START);
            player.displayClientMessage(Component.translatable("powergrid_catenary.third_rail.cancelled"), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!player.isShiftKeyDown() || !stack.has(PowerGridCatenary.RAIL_START))
            return InteractionResultHolder.pass(stack);
        cancel(level, player, stack);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return stack.has(PowerGridCatenary.RAIL_START) || super.isFoil(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("powergrid_catenary.third_rail.help").withStyle(ChatFormatting.GRAY));
    }
}
