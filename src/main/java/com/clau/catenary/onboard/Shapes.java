package com.clau.catenary.onboard;

import net.createmod.catnip.math.VoxelShaper;
import net.minecraft.core.Direction;

import static net.minecraft.world.level.block.Block.box;

/** The shapes of the equipment of the trains, for a block that looks north. */
public final class Shapes {
    public static final VoxelShaper EVC = VoxelShaper.forHorizontal(box(2, 0, 4, 14, 12, 14), Direction.NORTH);
    public static final VoxelShaper DMI = VoxelShaper.forHorizontal(net.minecraft.world.phys.shapes.Shapes.or(box(1, 0, 1.5, 15, 3, 15.5), box(1, 3, 8, 15, 8, 15.5)), Direction.NORTH);
    public static final VoxelShaper DMI_TOP = VoxelShaper.forHorizontal(net.minecraft.world.phys.shapes.Shapes.or(box(1, 8, 1.5, 15, 11, 15.5), box(1, 11, 8, 15, 16, 15.5)), Direction.NORTH);

    private Shapes() {
    }
}
