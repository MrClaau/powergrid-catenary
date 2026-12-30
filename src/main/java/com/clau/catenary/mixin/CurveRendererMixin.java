package com.clau.catenary.mixin;

import com.clau.catenary.client.Curves;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.trains.track.BezierConnection;
import com.simibubi.create.content.trains.track.TrackRenderer;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.data.Couple;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The same as {@link CurveVisualMixin} for the other way Create has of drawing a curve, piece by piece each frame,
 * which it uses when instances are off: with a shader pack, for one.
 */
@Mixin(value = TrackRenderer.class, remap = false)
public class CurveRendererMixin {
    @WrapOperation(method = "renderBezierTurn", require = 0, at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/createmod/catnip/render/CachedBuffers;partial(Ldev/engine_room/flywheel/lib/model/baked/PartialModel;Lnet/minecraft/world/level/block/state/BlockState;)Lnet/createmod/catnip/render/SuperByteBuffer;"))
    private static SuperByteBuffer catenary$sleeper(PartialModel tie, BlockState state, Operation<SuperByteBuffer> original, @Local(argsOnly = true) BezierConnection curve) {
        SuperByteBuffer dressed = Curves.tieBuffer(curve);
        return dressed != null ? dressed : original.call(tie, state);
    }

    /** The first place it asks for is the one of the sleeper: one that the long sleepers of a switch stand for is drawn nowhere. */
    @WrapOperation(method = "renderBezierTurn", require = 0, at = @At(value = "INVOKE", ordinal = 0, target = "Lcom/mojang/blaze3d/vertex/PoseStack$Pose;pose()Lorg/joml/Matrix4f;"))
    private static org.joml.Matrix4f catenary$bare(com.mojang.blaze3d.vertex.PoseStack.Pose tie, Operation<org.joml.Matrix4f> original, @Local(argsOnly = true) BezierConnection curve) {
        return Curves.bare(curve, tie) ? Curves.NOWHERE.pose() : original.call(tie);
    }

    /** The place of a length of rail is taken from here: one that a blade stands for is drawn nowhere. */
    @WrapOperation(method = "renderBezierTurn", require = 0, at = @At(value = "INVOKE", target = "Lnet/createmod/catnip/data/Couple;get(Z)Ljava/lang/Object;"))
    private static Object catenary$blades(Couple<?> rails, boolean first, Operation<Object> original, @Local(argsOnly = true) BezierConnection curve) {
        return Curves.hidden(curve, rails, first) ? Curves.NOWHERE : original.call(rails, first);
    }
}
