package com.clau.catenary.mixin;

import org.patryk3211.powergrid.electricity.sim.special.TransmissionLinePart;
import org.patryk3211.powergrid.electricity.wire.BaseWireEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A cord in a carriage can be let go of twice while a world loads, the second time with no owner left. Power Grid 0.6.2 takes the
 * server down then, every time the world is opened. The first time already did all there is to do.
 */
@Mixin(value = TransmissionLinePart.class, remap = false)
public class CordUnloadMixin {
    @Shadow
    public BaseWireEntity owner;

    @Inject(method = "unload", at = @At("HEAD"), cancellable = true)
    private void catenary$alreadyUnloaded(CallbackInfo info) {
        if (owner == null)
            info.cancel();
    }
}
