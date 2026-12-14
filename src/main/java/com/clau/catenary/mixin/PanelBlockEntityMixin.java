package com.clau.catenary.mixin;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.gauge.GaugeMenu;
import com.clau.catenary.link.PanelLinks;
import com.lycoris.loconautics.content.controls.panel.PanelBlockEntity;
import com.lycoris.loconautics.content.controls.panel.PanelSlot;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/** Panels have the menus of our gauges, and what a switch controls of its lamp stays with it when it moves or is taken off. */
@Mixin(value = PanelBlockEntity.class, remap = false)
public abstract class PanelBlockEntityMixin {
    @Inject(method = "addBehaviours", at = @At("TAIL"))
    private void powergrid_catenary$menus(List<BlockEntityBehaviour> behaviours, CallbackInfo ci) {
        for (PanelSlot slot : PanelSlot.values())
            behaviours.add(new GaugeMenu((PanelBlockEntity) (Object) this, slot));
    }

    /** The first part gives up the middle of the panel when a second one comes. */
    @Inject(method = "vacateCenter", at = @At("HEAD"))
    private void powergrid_catenary$move(PanelSlot incoming, CallbackInfo ci) {
        var panel = (PanelBlockEntity) (Object) this;
        PanelSlot sole = panel.soleSlot();
        if (sole == null || sole == PanelSlot.TOP_LEFT || incoming == PanelSlot.TOP_LEFT)
            return;
        PanelLinks.set(panel, PanelSlot.TOP_LEFT, PanelLinks.get(panel, sole));
        PanelLinks.set(panel, sole, null);
    }

    @Inject(method = "removePart", at = @At("HEAD"))
    private void powergrid_catenary$forget(PanelSlot slot, CallbackInfoReturnable<Boolean> cir) {
        PanelLinks.set((PanelBlockEntity) (Object) this, slot, null);
    }

    @Inject(method = "stackForSlot", at = @At("RETURN"))
    private void powergrid_catenary$give(PanelSlot slot, CallbackInfoReturnable<ItemStack> cir) {
        var control = PanelLinks.get((PanelBlockEntity) (Object) this, slot);
        if (control != null && !cir.getReturnValue().isEmpty())
            cir.getReturnValue().set(PowerGridCatenary.LIGHT_CONTROL, control);
    }
}
