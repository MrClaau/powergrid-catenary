package com.clau.catenary.light;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The lamp whose beam can be lowered, as long as it hangs on a wall. */
public class HeadlightBlock extends TrainLightBlock {
    public static final int STEPS = 15, DEGREES = 3;
    /** How far it looks down, in steps of {@link #DEGREES}. */
    public static final IntegerProperty TILT = IntegerProperty.create("tilt", 0, STEPS);

    public HeadlightBlock(Properties properties) {
        super(properties, LightKind.HEADLIGHT);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(TILT);
    }

    public static boolean canTilt(BlockState state) {
        return state.hasProperty(TILT) && state.getValue(FACING).getAxis().isHorizontal();
    }

    public static float degrees(BlockState state) {
        return canTilt(state) ? state.getValue(TILT) * DEGREES : 0;
    }

    /** What the part with the glass takes up, in sixteenths, turned about the hinge of the model. */
    static AABB head(float degrees) {
        double sin = Math.sin(Math.toRadians(degrees)), cos = Math.cos(Math.toRadians(degrees));
        // It is 10 high and 3.5 deep, with the hinge in the middle of its back.
        double top = 5 * cos, bottom = -5 * cos - 3.5 * sin, front = -3.5 * cos - 5 * sin;
        return new AABB(3, 8 + bottom, 12.5 + front, 13, 8 + top, 12.5);
    }

    /** Where the light of any lamp goes. */
    public static Vec3 ahead(BlockState state) {
        Direction facing = state.getValue(FACING);
        double angle = Math.toRadians(degrees(state));
        return Vec3.atLowerCornerOf(facing.getNormal()).scale(Math.cos(angle)).add(0, -Math.sin(angle), 0);
    }
}
