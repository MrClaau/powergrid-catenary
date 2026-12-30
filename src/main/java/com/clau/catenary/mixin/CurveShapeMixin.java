package com.clau.catenary.mixin;

import com.clau.catenary.track.Shaping;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Where Create works out the shape of a curve: how far its handles reach. Once it has, the S of a railway track gets
 * the reach of {@link Shaping} instead. Everything else Create knows of the curve, its length, its steps and the room
 * it takes, it works out after this and from this, so it all agrees.
 */
@Mixin(targets = "com.simibubi.create.content.trains.track.BezierConnection$Runtime", remap = false)
public class CurveShapeMixin {
    @Shadow
    private double handleLength;

    @Inject(method = "determineHandles", at = @At("RETURN"), require = 0)
    private void catenary$round(Vec3 end1, Vec3 end2, Vec3 axis1, Vec3 axis2, CallbackInfo info) {
        double handle = Shaping.handle(end1, end2, axis1, axis2);
        if (handle > 0)
            handleLength = handle;
    }
}
