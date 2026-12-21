package com.clau.catenary.onboard;

import net.createmod.catnip.math.VoxelShaper;
import net.minecraft.core.Direction;

import static net.minecraft.world.level.block.Block.box;

/** The shapes of the equipment of the trains, for a block that looks north. */
public final class Shapes {
    public static final VoxelShaper EVC = VoxelShaper.forHorizontal(box(2, 0, 4, 14, 12, 14), Direction.NORTH);
    public static final VoxelShaper DMI = VoxelShaper.forHorizontal(box(1, 1, 12, 15, 14, 16), Direction.NORTH);

    private Shapes() {
    }
}
