package com.clau.catenary.speed;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;

/** A lit board by the track, hung on a girder like the {@link MountedBlock}s, with its supply at the back. */
public abstract class BoardBlock extends HorizontalElectricBlock implements com.clau.catenary.control.Reachable {
    private static final TerminalBoundingBox[] TERMINALS = {
            new TerminalBoundingBox(IDecoratedTerminal.POSITIVE, 2, 1.5, 10.5, 4, 3.5, 11.5).withColor(IDecoratedTerminal.RED),
            new TerminalBoundingBox(IDecoratedTerminal.NEGATIVE, 12, 1.5, 10.5, 14, 3.5, 11.5).withColor(IDecoratedTerminal.BLUE)
    };

    protected BoardBlock(Properties properties) {
        super(properties);
        setTerminalCollection(horizontalNorthTerminals(this, TERMINALS, box(1, 1, 5, 15, 15.5, 12)));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(HORIZONTAL_FACING, MountedBlock.facing(context));
    }

    @Override
    public boolean accepts(ItemStack wire) {
        return true;
    }
}
