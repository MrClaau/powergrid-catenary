package com.clau.catenary.control;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.patryk3211.powergrid.electricity.base.IElectric;
import org.patryk3211.powergrid.electricity.base.ITerminalPlacement;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;

/**
 * Terminals that take a click near them, not only on them. Power Grid takes a click only inside a terminal's box,
 * and the click lands on the outside of the block: a terminal sunk in the block, even by half a pixel, could never be
 * wired. Here the nearest terminal within a pixel of the click takes it.
 */
public interface Reachable extends IElectric {
    double REACH = 1 / 16.0;

    @Override
    default int terminalIndexAt(BlockState state, Vec3 pos) {
        int best = -1;
        double nearest = REACH;
        for (int i = 0; i < terminalCount(); i++) {
            ITerminalPlacement terminal = terminal(state, i);
            if (terminal == null)
                continue;
            double away = terminal.check(pos) ? 0 : terminal instanceof TerminalBoundingBox box ? distance(box.getShape().bounds(), pos) : Double.MAX_VALUE;
            if (away <= nearest) {
                nearest = away;
                best = i;
                if (away == 0)
                    break;
            }
        }
        return best;
    }

    @Override
    default ITerminalPlacement terminalAt(BlockState state, Vec3 pos) {
        int index = terminalIndexAt(state, pos);
        return index < 0 ? null : terminal(state, index);
    }

    private static double distance(AABB box, Vec3 pos) {
        double x = Math.max(Math.max(box.minX - pos.x, 0), pos.x - box.maxX);
        double y = Math.max(Math.max(box.minY - pos.y, 0), pos.y - box.maxY);
        double z = Math.max(Math.max(box.minZ - pos.z, 0), pos.z - box.maxZ);
        return Math.sqrt(x * x + y * y + z * z);
    }
}
