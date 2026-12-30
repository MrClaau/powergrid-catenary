package com.clau.catenary.mixin;

import com.clau.catenary.track.Railway;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Where two of our tracks cross, the pieces around the crossing are drawn with grooves in their rails, up to three
 * blocks from it. The game draws again only what is a block away from a change: so when a crossing comes or goes,
 * the pieces around it are asked to be drawn again too.
 */
@Mixin(LevelRenderer.class)
public class CrossingRedrawMixin {
    @Inject(method = "setBlockDirty(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/state/BlockState;)V",
            at = @At("TAIL"), require = 0)
    private void catenary$around(BlockPos pos, BlockState old, BlockState now, CallbackInfo ci) {
        if (Railway.crossing(old) || Railway.crossing(now))
            ((LevelRenderer) (Object) this).setBlocksDirty(pos.getX() - 3, pos.getY(), pos.getZ() - 3, pos.getX() + 3, pos.getY(), pos.getZ() + 3);
    }
}
