package com.clau.catenary.interlocking;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/**
 * What drawing a switch on our track takes, whatever works it: a point machine of ours, or the switch stand of another
 * mod, see {@link OtherSwitches}.
 */
public interface TurnoutView {
    /** The blades and the rest that is drawn; none where there is nothing to draw. */
    BladeRails blades();

    /** The middle of the normal way and of the other one from the fork on, from the corner of {@link #origin()}: x, y, z and so on. */
    float[] line(Route.Setting way);

    /** How far its blades are over, from 0 for the normal way to 1 for the other. */
    float thrown(float partialTicks);

    /** The shape of the switch past its blades, or {@code null} if it draws none. */
    Turnout turnout();

    /** The block whose corner the two ways are measured from, which is where it is drawn from. */
    BlockPos origin();

    Level world();
}
