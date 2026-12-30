package com.clau.catenary.radio;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import dev.engine_room.flywheel.lib.transform.TransformStack;
import net.createmod.catnip.math.AngleHelper;
import net.createmod.catnip.math.VecHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;

/**
 * Where the two boxes of the frequency of a {@link TrackAntennaBlock} are: side by side on the plate of its radio set,
 * on the front of the mast and above the box with the terminals. The first is the left one for whoever looks at it.
 */
public class FrequencySlot extends ValueBoxTransform.Dual {
    public FrequencySlot(boolean first) {
        super(first);
    }

    private static float turn(BlockState state) {
        Direction facing = state.getValue(HorizontalElectricBlock.HORIZONTAL_FACING);
        return AngleHelper.horizontalAngle(facing) + 180;
    }

    @Override
    public Vec3 getLocalOffset(LevelAccessor level, BlockPos pos, BlockState state) {
        // Looking north, as the block is drawn; the plate is at z 3.5.
        return VecHelper.rotateCentered(VecHelper.voxelSpace(isFirst() ? 10 : 6, 13, 3.45), turn(state), Direction.Axis.Y);
    }

    @Override
    public void rotate(LevelAccessor level, BlockPos pos, BlockState state, PoseStack ms) {
        TransformStack.of(ms).rotateYDegrees(turn(state));
    }

    @Override
    public float getScale() {
        return 0.4f;
    }
}
