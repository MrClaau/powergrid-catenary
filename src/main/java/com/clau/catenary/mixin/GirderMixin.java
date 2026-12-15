package com.clau.catenary.mixin;

import com.clau.catenary.support.CantileverBlock;
import com.simibubi.create.content.decoration.girder.GirderBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A girder with a cantilever on its side, or just below that, puts out its beam towards it, as it does for brackets, so there is no gap between them. */
@Mixin(value = GirderBlock.class, remap = false)
public class GirderMixin {
    @Inject(method = "updateState", at = @At("RETURN"), cancellable = true)
    private static void catenary$beamToCantilever(LevelAccessor level, BlockPos pos, BlockState state, Direction side, CallbackInfoReturnable<BlockState> info) {
        if (side.getAxis().isVertical())
            return;
        // The arm is two blocks tall against the pole: the girder beside it and the one above both reach it.
        if (holds(level.getBlockState(pos.relative(side)), side) || holds(level.getBlockState(pos.relative(side).below()), side))
            info.setReturnValue(info.getReturnValue().setValue(side.getAxis() == Direction.Axis.X ? GirderBlock.X : GirderBlock.Z, true));
    }

    private static boolean holds(BlockState beside, Direction side) {
        return beside.getBlock() instanceof CantileverBlock && beside.getValue(BlockStateProperties.HORIZONTAL_FACING) == side;
    }
}
