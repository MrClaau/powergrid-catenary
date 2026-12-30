package com.clau.catenary.mixin;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.link.PanelLinks;
import com.lycoris.loconautics.content.controls.panel.PanelBlockEntity;
import com.lycoris.loconautics.content.controls.panel.PanelPart;
import com.lycoris.loconautics.content.quadrant.QuadrantSlot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** What a switch controls of its lamp stays with it when it moves on the panel or is taken off. */
@Mixin(value = PanelBlockEntity.class, remap = false)
public abstract class PanelBlockEntityMixin {
    private static final String SLOT = "Lcom/lycoris/loconautics/content/quadrant/QuadrantSlot;";

    /** The first part gives up the middle of the panel when a second one comes. */
    @Inject(method = "onSlotMoved(" + SLOT + SLOT + ")V", at = @At("HEAD"))
    private void powergrid_catenary$move(QuadrantSlot from, QuadrantSlot to, CallbackInfo ci) {
        var panel = (PanelBlockEntity) (Object) this;
        PanelLinks.set(panel, to, PanelLinks.get(panel, from));
        PanelLinks.set(panel, from, null);
    }

    @Inject(method = "onPartRemoved(" + SLOT + "Lcom/lycoris/loconautics/content/controls/panel/PanelPart;)V", at = @At("HEAD"))
    private void powergrid_catenary$forget(QuadrantSlot slot, PanelPart removed, CallbackInfo ci) {
        PanelLinks.set((PanelBlockEntity) (Object) this, slot, null);
    }

    @Inject(method = "stackForSlot", at = @At("RETURN"))
    private void powergrid_catenary$give(QuadrantSlot slot, CallbackInfoReturnable<ItemStack> cir) {
        var control = PanelLinks.get((PanelBlockEntity) (Object) this, slot);
        if (control != null && !cir.getReturnValue().isEmpty())
            cir.getReturnValue().set(PowerGridCatenary.LIGHT_CONTROL, control);
    }
}
