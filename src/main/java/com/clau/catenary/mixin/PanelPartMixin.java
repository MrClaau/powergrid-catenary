package com.clau.catenary.mixin;

import com.clau.catenary.link.PanelLinks;
import com.lycoris.loconautics.content.controls.panel.PanelBlockEntity;
import com.lycoris.loconautics.content.controls.panel.PanelTarget;
import com.lycoris.loconautics.content.controls.panel.RedstoneLinkedPart;
import com.lycoris.loconautics.content.controls.panelbutton.ButtonPart;
import com.lycoris.loconautics.content.quadrant.QuadrantSlot;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Switches, levers and buttons tell our blocks directly what to do, instead of with redstone. A control can be linked to
 * several blocks, and this is asked for each of them.
 */
@Mixin(value = RedstoneLinkedPart.class, remap = false)
public interface PanelPartMixin {
    @Inject(method = "driveLink", at = @At("HEAD"), cancellable = true)
    default void powergrid_catenary$drive(PanelBlockEntity panel, QuadrantSlot slot, Level level, PanelTarget link, int signal,
                                          CallbackInfoReturnable<Boolean> cir) {
        // Out of reach it lets go, as with the blocks of Loconautics.
        int sent = link.inRange(level, panel.getBlockPos()) ? panel.outputSignal(slot, signal) : 0;
        if (PanelLinks.drive(panel, slot, link.pos(), sent, (Object) this instanceof ButtonPart))
            cir.setReturnValue(true);
    }
}
