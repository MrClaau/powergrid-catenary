package com.clau.catenary.mixin;

import com.clau.catenary.onboard.TractionControl;
import com.lycoris.loconautics.trainphysics.SableTrain;
import com.lycoris.loconautics.trainphysics.drive.TrainPropulsion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lets the EVC of a train of Loconautics hold it to a speed; see {@link TractionControl}. */
@Mixin(value = TrainPropulsion.class, remap = false)
public class TrainPropulsionMixin {
    @Inject(method = "applyDynamics", at = @At("HEAD"))
    private static void catenary$regulate(SableTrain train, CallbackInfo info) {
        TractionControl.apply(train);
    }
}
