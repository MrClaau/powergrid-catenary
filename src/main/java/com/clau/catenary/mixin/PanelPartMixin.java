package com.clau.catenary.mixin;

import com.clau.catenary.link.PanelLinks;
import com.lycoris.loconautics.content.controls.panel.PanelBlockEntity;
import com.lycoris.loconautics.content.controls.panel.PanelSlot;
import com.lycoris.loconautics.content.controls.panel.RedstoneLinkedPart;
import com.lycoris.loconautics.content.controls.panelbutton.ButtonPart;
import com.lycoris.loconautics.content.controls.panellever.LeverPart;
import com.lycoris.loconautics.content.controls.panelswitch.SwitchPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Switches, levers and buttons tell our blocks directly what to do, instead of with redstone. */
@Mixin(value = {SwitchPart.class, LeverPart.class, ButtonPart.class}, remap = false)
public abstract class PanelPartMixin {
    @Inject(method = "serverTick", at = @At(value = "INVOKE", target = "driveLink"), cancellable = true)
    private void powergrid_catenary$drive(PanelBlockEntity panel, PanelSlot slot, CallbackInfo ci) {
        var part = (RedstoneLinkedPart) this;
        if (PanelLinks.drive(panel, slot, part.link(), panel.outputSignal(slot, part.signal(panel.getLevel())), (Object) this instanceof ButtonPart))
            ci.cancel();
    }
}
