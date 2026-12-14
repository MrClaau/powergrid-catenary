package com.clau.catenary.contact;

import dev.ryanhcode.sable.companion.SableCompanion;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Where a block really is in the world and which way it points, even if it rides on a moving train. */
public record Frame(Vec3 base, Vec3 up, Vec3 forward, Vec3 side) {
    /** The base is the middle of the bottom face. */
    public static Frame of(Level level, BlockPos pos, Direction facing) {
        Vec3 local = Vec3.atBottomCenterOf(pos);
        Vec3 base = SableCompanion.INSTANCE.projectOutOfSubLevel(level, local);
        Vec3 up = axis(level, local, base, new Vec3(0, 1, 0));
        Vec3 forward = axis(level, local, base, Vec3.atLowerCornerOf(facing.getNormal()));
        return new Frame(base, up, forward, forward.cross(up));
    }

    private static Vec3 axis(Level level, Vec3 local, Vec3 base, Vec3 direction) {
        return SableCompanion.INSTANCE.projectOutOfSubLevel(level, local.add(direction)).subtract(base);
    }

    public Vec3 at(double forward, double up, double side) {
        return base.add(this.forward.scale(forward)).add(this.up.scale(up)).add(this.side.scale(side));
    }
}
