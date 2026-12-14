package com.clau.catenary.client;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.gauge.GaugeMenu;
import com.clau.catenary.light.TrainLightBlock;
import com.clau.catenary.link.LightControl;
import com.lycoris.loconautics.content.controls.panel.LinkBoundBlockItem;
import com.lycoris.loconautics.content.controls.panel.PanelBlockEntity;
import com.lycoris.loconautics.registry.LoconauticsRegistries;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** Tells that the gauges of Loconautics have a menu, and what a linked switch controls. Only loaded with it. */
public final class MenuHints {
    private MenuHints() {
    }

    public static void onTick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || !(mc.hitResult instanceof BlockHitResult hit)
                || !(mc.level.getBlockEntity(hit.getBlockPos()) instanceof PanelBlockEntity panel))
            return;
        for (var behaviour : panel.getAllBehaviours())
            if (behaviour instanceof GaugeMenu menu && !menu.bypassesInput(mc.player.getMainHandItem()) && menu.testHit(hit.getLocation()) && menu.isActive())
                MenuBoxes.hint(GaugeMenu.label());
    }

    public static void onTooltip(ItemTooltipEvent event) {
        var stack = event.getItemStack();
        if (!(stack.getItem() instanceof LinkBoundBlockItem))
            return;
        LightControl control = stack.get(PowerGridCatenary.LIGHT_CONTROL);
        var bound = stack.get(LoconauticsRegistries.BOUND_BLOCK.get());
        if (control != null && bound != null && BuiltInRegistries.BLOCK.get(bound) instanceof TrainLightBlock)
            event.getToolTip().add(Component.translatable("powergrid_catenary.link.controls", Component.translatable(control.getTranslationKey())).withStyle(ChatFormatting.GRAY));
    }
}
