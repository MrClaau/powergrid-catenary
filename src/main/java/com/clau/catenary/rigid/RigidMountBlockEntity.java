package com.clau.catenary.rigid;

import com.clau.catenary.PowerGridCatenary;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;

/** A single node: every bar and feeder on the mount is joined there. */
public class RigidMountBlockEntity extends ElectricBlockEntity {
    public RigidMountBlockEntity(BlockPos pos, BlockState state) {
        super(PowerGridCatenary.RIGID_MOUNT_BE.get(), pos, state);
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(1);
    }
}
