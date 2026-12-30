package com.clau.catenary.mixin;

import com.clau.catenary.track.Railway;
import com.clau.catenary.track.Shaping;
import com.simibubi.create.content.trains.track.BezierConnection;
import com.simibubi.create.content.trains.track.TrackMaterial;
import net.createmod.catnip.data.Couple;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.concurrent.atomic.AtomicReference;

/**
 * The part of a curve that works out its shape is not told which track the curve is of. This tells {@link Shaping}
 * while it is at it, and has the shape worked out again when the track of a curve is changed for another, as the
 * roller of Steam 'n' Rails does.
 */
@Mixin(value = BezierConnection.class, remap = false)
public class CurveOwnerMixin {
    @Shadow
    protected TrackMaterial trackMaterial;
    @Shadow
    @Final
    public Couple<Vec3> starts;
    @Shadow
    @Final
    private AtomicReference<Object> lazyRuntime;
    @Shadow
    @Final
    private AtomicReference<Object> bakedSegments;
    @Shadow
    @Final
    private AtomicReference<Object> bakedGirders;

    @Inject(method = "resolve", at = @At("HEAD"), require = 0)
    private void catenary$whose(CallbackInfoReturnable<?> info) {
        Shaping.begin(trackMaterial == Railway.TRACK ? starts.getFirst() : null);
    }

    @Inject(method = "resolve", at = @At("RETURN"), require = 0)
    private void catenary$done(CallbackInfoReturnable<?> info) {
        Shaping.end();
    }

    @Inject(method = "setMaterial", at = @At("HEAD"), require = 0)
    private void catenary$changed(TrackMaterial material, CallbackInfo info) {
        if ((trackMaterial == Railway.TRACK) == (material == Railway.TRACK))
            return;
        lazyRuntime.set(null);
        bakedSegments.set(null);
        bakedGirders.set(null);
    }
}
