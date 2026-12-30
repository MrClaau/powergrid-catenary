package com.clau.catenary.link;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.client.LinkScreen;
import com.clau.catenary.light.HeadlightBlock;
import com.clau.catenary.light.TrainLightBlock;
import com.clau.catenary.light.TrainLightBlockEntity;
import com.clau.catenary.contact.Collector;
import com.lycoris.loconautics.content.controls.panel.LinkBoundBlockItem;
import com.lycoris.loconautics.content.controls.panel.PanelBlockEntity;
import com.lycoris.loconautics.content.controls.panel.PanelTarget;
import com.lycoris.loconautics.content.quadrant.QuadrantSlot;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Switches, levers and buttons of a Loconautics panel that are linked to our blocks. Which part of a lamp they control goes
 * from the item to the panel and back, as one number on the panel with two bits for each slot. Only loaded with Loconautics.
 */
public final class PanelLinks {
    private PanelLinks() {
    }

    public static void onUse(PlayerInteractEvent.RightClickBlock event) {
        Level level = event.getLevel();
        Player player = event.getEntity();
        ItemStack stack = event.getItemStack();
        var state = level.getBlockState(event.getPos());
        if (!(stack.getItem() instanceof LinkBoundBlockItem item) || !(state.getBlock() instanceof TrainLightBlock))
            return;
        // Sneaking unlinks all it is linked to, and a click on one of them only that one: both are left to Loconautics.
        var linked = item.boundTargets(stack);
        if (!linked.isEmpty() && (player.isShiftKeyDown() || linked.contains(new PanelTarget(event.getPos()))))
            return;
        if (!HeadlightBlock.canTilt(state) || player instanceof FakePlayer) {
            stack.set(PowerGridCatenary.LIGHT_CONTROL, LightControl.BRIGHTNESS);
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (level.isClientSide)
            LinkScreen.open(event.getPos(), event.getHand(), stack.getOrDefault(PowerGridCatenary.LIGHT_CONTROL, LightControl.BRIGHTNESS));
    }

    /** The choice made on that screen. */
    public static void link(Player player, BlockPos pos, InteractionHand hand, LightControl control) {
        Level level = player.level();
        ItemStack stack = player.getItemInHand(hand);
        if (!player.mayBuild() || !level.isLoaded(pos) || !player.canInteractWithBlock(pos, 20) || !(stack.getItem() instanceof LinkBoundBlockItem)
                || !(level.getBlockState(pos).getBlock() instanceof TrainLightBlock block))
            return;
        if (control == LightControl.TILT && !HeadlightBlock.canTilt(level.getBlockState(pos)))
            control = LightControl.BRIGHTNESS;
        stack.set(PowerGridCatenary.LIGHT_CONTROL, control);
        stack.useOn(new UseOnContext(player, hand, new BlockHitResult(pos.getCenter(), Direction.UP, pos, false)));
        player.displayClientMessage(Component.translatable("powergrid_catenary.link.done", block.getName(), Component.translatable(control.getTranslationKey()))
                .withStyle(ChatFormatting.GREEN), true);
    }

    /** @return true if the block takes the signal itself, so that it must not get it as redstone as well */
    public static boolean drive(PanelBlockEntity panel, QuadrantSlot slot, BlockPos target, int signal, boolean button) {
        Level level = panel.getLevel();
        if (level == null || !level.isLoaded(target))
            return false;
        if (level.getBlockEntity(target) instanceof Collector collector) {
            collector.command(signal, button);
            return true;
        }
        var control = get(panel, slot);
        // Without a choice, as on panels from before there was one, it counts as redstone.
        if (control == null || !(level.getBlockEntity(target) instanceof TrainLightBlockEntity light))
            return false;
        light.command(control, signal);
        return true;
    }

    @Nullable
    public static LightControl get(PanelBlockEntity panel, QuadrantSlot slot) {
        int bits = panel.getData(PowerGridCatenary.PANEL_CONTROLS) >> 2 * slot.ordinal() & 3;
        return bits == 0 || bits > 2 ? null : LightControl.values()[bits - 1];
    }

    public static void set(PanelBlockEntity panel, QuadrantSlot slot, @Nullable LightControl control) {
        int shift = 2 * slot.ordinal(), old = panel.getData(PowerGridCatenary.PANEL_CONTROLS);
        int next = old & ~(3 << shift) | (control == null ? 0 : control.ordinal() + 1) << shift;
        if (next != old)
            panel.setData(PowerGridCatenary.PANEL_CONTROLS, next);
    }
}
