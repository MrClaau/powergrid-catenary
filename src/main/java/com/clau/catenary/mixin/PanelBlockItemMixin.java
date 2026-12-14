package com.clau.catenary.mixin;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.link.PanelLinks;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.lycoris.loconautics.content.controls.panel.PanelBlockEntity;
import com.lycoris.loconautics.content.controls.panel.PanelBlockItem;
import com.lycoris.loconautics.content.controls.panel.PanelPart;
import com.lycoris.loconautics.content.controls.panel.PanelSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** A switch that goes on a panel takes along what it controls of its lamp. */
@Mixin(value = PanelBlockItem.class, remap = false)
public abstract class PanelBlockItemMixin {
    private static final String PUT = "Lcom/lycoris/loconautics/content/controls/panel/PanelBlockEntity;putPart(Lcom/lycoris/loconautics/content/controls/panel/PanelSlot;Lcom/lycoris/loconautics/content/controls/panel/PanelPart;Z)Z";

    @WrapOperation(method = "putPartOnHost", at = @At(value = "INVOKE", target = PUT))
    private boolean powergrid_catenary$put(PanelBlockEntity panel, PanelSlot slot, PanelPart part, boolean center, Operation<Boolean> original,
                                           UseOnContext context) {
        return powergrid_catenary$keep(panel, slot, original.call(panel, slot, part, center), context.getItemInHand());
    }

    @WrapOperation(method = "placeBlock", at = @At(value = "INVOKE", target = PUT))
    private boolean powergrid_catenary$place(PanelBlockEntity panel, PanelSlot slot, PanelPart part, boolean center, Operation<Boolean> original,
                                             BlockPlaceContext context, BlockState state) {
        return powergrid_catenary$keep(panel, slot, original.call(panel, slot, part, center), context.getItemInHand());
    }

    @Unique
    private static boolean powergrid_catenary$keep(PanelBlockEntity panel, PanelSlot slot, boolean put, ItemStack stack) {
        if (put)
            PanelLinks.set(panel, slot, stack.get(PowerGridCatenary.LIGHT_CONTROL));
        return put;
    }
}
