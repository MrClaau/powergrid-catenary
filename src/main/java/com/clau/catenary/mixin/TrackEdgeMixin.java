package com.clau.catenary.mixin;

import com.clau.catenary.interlocking.Points;
import com.simibubi.create.content.trains.graph.TrackEdge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A way that a switch machine keeps closed is no way on, for any train; see {@link Points}. */
@Mixin(value = TrackEdge.class, remap = false)
public class TrackEdgeMixin {
    @Inject(method = "canTravelTo", at = @At("HEAD"), cancellable = true)
    private void catenary$points(TrackEdge other, CallbackInfoReturnable<Boolean> info) {
        if (Points.closed((TrackEdge) (Object) this, other))
            info.setReturnValue(false);
    }
}
