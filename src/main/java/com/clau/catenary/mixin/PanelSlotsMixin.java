package com.clau.catenary.mixin;

import com.clau.catenary.gauge.GaugeMenu;
import com.lycoris.loconautics.content.controls.panel.PanelBlockEntity;
import com.lycoris.loconautics.content.quadrant.QuadrantSlot;
import com.lycoris.loconautics.content.quadrant.SlotBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.util.List;

/** Panels have the menus of our gauges. Loconautics gives its behaviours to all its blocks with places from here. */
@Mixin(value = SlotBlockEntity.class, remap = false)
public abstract class PanelSlotsMixin {
    @Inject(method = "addBehaviours", at = @At("TAIL"))
    private void powergrid_catenary$menus(List<BlockEntityBehaviour> behaviours, CallbackInfo ci) {
        if ((Object) this instanceof PanelBlockEntity panel)
            for (QuadrantSlot slot : QuadrantSlot.values())
                behaviours.add(new GaugeMenu(panel, slot));
    }
}
