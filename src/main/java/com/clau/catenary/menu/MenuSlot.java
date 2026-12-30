package com.clau.catenary.menu;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import dev.engine_room.flywheel.lib.transform.PoseTransformStack;
import dev.engine_room.flywheel.lib.transform.TransformStack;
import net.createmod.catnip.math.AngleHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.function.IntSupplier;

/**
 * Where the box of a menu is drawn. The whole block can be held, not only the box: of several boxes the nearest one is
 * meant. They lie on the face a block looks to if it has one, otherwise on the side that is pointed at.
 */
public class MenuSlot extends ValueBoxTransform {
    private static final double APART = 0.22;
    private final IntSupplier index;
    private final IntSupplier count;
    private Direction face = Direction.NORTH;

    public MenuSlot(int index, IntSupplier count) {
        this(() -> index, count);
    }

    /** For a box that moves along when the ones before it come and go. */
    public MenuSlot(IntSupplier index, IntSupplier count) {
        this.index = index;
        this.count = count;
    }

    @Override
    public float getScale() {
        return 0.4f;
    }

    private static boolean looks(BlockState state) {
        return state.hasProperty(BlockStateProperties.FACING);
    }

    private static Direction face(BlockState state, AABB box, Vec3 hit) {
        if (looks(state))
            return state.getValue(BlockStateProperties.FACING);
        Vec3 from = hit.subtract(box.getCenter());
        double x = from.x / box.getXsize(), z = from.z / box.getZsize();
        return Math.abs(x) > Math.abs(z) ? x > 0 ? Direction.EAST : Direction.WEST : z > 0 ? Direction.SOUTH : Direction.NORTH;
    }

    private Vec3 spot(BlockState state, AABB box, int index) {
        Vec3 out = Vec3.atLowerCornerOf(face.getNormal());
        Vec3 at = box.getCenter().add(out.multiply(box.getXsize() / 2 + 0.01, box.getYsize() / 2 + 0.01, box.getZsize() / 2 + 0.01));
        if (count.getAsInt() < 2)
            return at;
        // Side by side on what looks at you, one above the other on an arm.
        Vec3 along = !looks(state) ? new Vec3(0, -1, 0) : Vec3.atLowerCornerOf((face.getAxis().isHorizontal() ? face.getCounterClockWise() : Direction.EAST).getNormal());
        int n = count.getAsInt();
        double step = n == 2 ? 2 * APART : 1.5 * APART;
        return at.add(along.scale((index - (n - 1) / 2.0) * step));
    }

    @Override
    public Vec3 getLocalOffset(LevelAccessor level, BlockPos pos, BlockState state) {
        var shape = state.getShape(level, pos);
        return shape.isEmpty() ? null : spot(state, shape.bounds(), index.getAsInt());
    }

    @Override
    public boolean testHit(LevelAccessor level, BlockPos pos, BlockState state, Vec3 hit) {
        var shape = state.getShape(level, pos);
        if (shape.isEmpty())
            return false;
        AABB box = shape.bounds();
        face = face(state, box, hit);
        double mine = spot(state, box, index.getAsInt()).distanceToSqr(hit);
        for (int i = 0; i < count.getAsInt(); i++)
            if (i != index.getAsInt() && spot(state, box, i).distanceToSqr(hit) < mine)
                return false;
        return true;
    }

    @Override
    public void rotate(LevelAccessor level, BlockPos pos, BlockState state, PoseStack ms) {
        ((PoseTransformStack) TransformStack.of(ms).rotateYDegrees(AngleHelper.horizontalAngle(face) + 180))
                .rotateXDegrees(face == Direction.UP ? 90 : face == Direction.DOWN ? 270 : 0);
    }
}
