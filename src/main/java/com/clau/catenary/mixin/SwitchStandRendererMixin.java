package com.clau.catenary.mixin;

import com.clau.catenary.client.OtherStands;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Where Steam 'n' Rails draws its switch stand, we draw the switch that the stand works, if it is of our track: see
 * {@link OtherStands}. As with a point machine of ours, the switch lies blocks away from the stand, so the stand is
 * drawn from as far as the track is seen well, and also while its own block is out of sight.
 */
@Pseudo
@Mixin(targets = "com.railwayteam.railways.content.switches.TrackSwitchRenderer", remap = false)
public abstract class SwitchStandRendererMixin {
    @Inject(method = "renderSafe(Lcom/railwayteam/railways/content/switches/TrackSwitchBlockEntity;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)V",
            at = @At("RETURN"), require = 0)
    private void catenary$switch(@Coerce SmartBlockEntity stand, float partialTicks, PoseStack pose, MultiBufferSource buffers, int light, int overlay, CallbackInfo info) {
        OtherStands.draw(stand, partialTicks, pose, buffers);
    }

    public boolean shouldRenderOffScreen(BlockEntity stand) {
        return true;
    }

    public int getViewDistance() {
        return 128;
    }
}
