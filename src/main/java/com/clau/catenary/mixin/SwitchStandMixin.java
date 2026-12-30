package com.clau.catenary.mixin;

import com.clau.catenary.interlocking.OtherSwitches;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The switch stand of Steam 'n' Rails, if that mod is there: on the client each one tells us that it is there, tick by
 * tick, and is seen for as far as the switch we draw for it reaches. See {@link OtherSwitches}.
 */
@Pseudo
@Mixin(targets = "com.railwayteam.railways.content.switches.TrackSwitchBlockEntity", remap = false)
public abstract class SwitchStandMixin extends SmartBlockEntity {
    private SwitchStandMixin() {
        super(null, null, null);
    }

    @Inject(method = "tick", at = @At("HEAD"), require = 0)
    private void catenary$told(CallbackInfo info) {
        if (level != null && level.isClientSide && OtherSwitches.ticked.test(this))
            invalidateRenderBoundingBox();
    }

    @Inject(method = "createRenderBoundingBox", at = @At("RETURN"), cancellable = true, require = 0)
    private void catenary$reach(CallbackInfoReturnable<AABB> info) {
        AABB box = info.getReturnValue(), wider = level != null && level.isClientSide ? OtherSwitches.reach.apply(this, box) : box;
        if (wider != box)
            info.setReturnValue(wider);
    }
}
