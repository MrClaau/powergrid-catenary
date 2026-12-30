package com.clau.catenary.mixin;

import com.clau.catenary.client.Curves;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.trains.track.BezierConnection;
import com.simibubi.create.content.trains.track.TrackVisual;
import dev.engine_room.flywheel.api.model.Model;
import dev.engine_room.flywheel.lib.instance.TransformedInstance;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A curve of track as Create draws it with instances: one of a sleeper and one of each rail for each piece. On our
 * track the sleeper is the one a player chose for that curve, and the lengths of rail that the blade of a switch stands
 * for are left out. See {@link Curves}.
 */
@Mixin(targets = "com.simibubi.create.content.trains.track.TrackVisual$BezierTrackVisual", remap = false)
public class CurveVisualMixin {
    @Shadow
    @Final
    private TransformedInstance[] ties;
    @Shadow
    @Final
    private TransformedInstance[] left;
    @Shadow
    @Final
    private TransformedInstance[] right;

    @WrapOperation(method = "<init>", require = 0, at = @At(value = "INVOKE", ordinal = 0,
            target = "Lcom/simibubi/create/foundation/render/SpecialModels;flatChunk(Ldev/engine_room/flywheel/lib/model/baked/PartialModel;)Ldev/engine_room/flywheel/api/model/Model;"))
    private Model catenary$sleeper(PartialModel tie, Operation<Model> original, @Local(argsOnly = true) BezierConnection curve) {
        Model dressed = Curves.tie(curve);
        return dressed != null ? dressed : original.call(tie);
    }

    @Inject(method = "<init>", at = @At("RETURN"), require = 0)
    private void catenary$blades(TrackVisual visual, BezierConnection curve, CallbackInfo info) {
        Curves.hide(curve, ties, left, right);
    }
}
