package com.clau.catenary.signal;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.control.ControlCable;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;

/**
 * The lineside electronic unit of ETCS: a cabinet that reads what a signal shows and turns it into the message of the
 * switchable balises beside it. The balises themselves have no power; this one needs it, and without it they fall back
 * to their default message.
 */
public class LeuBlock extends HorizontalElectricBlock implements IBE<LeuBlockEntity>, com.clau.catenary.control.Reachable {
    static final int CONTROL = 2;
    private static final TerminalBoundingBox[] TERMINALS = {
            new TerminalBoundingBox(IDecoratedTerminal.POSITIVE, 5.5, 4.5, 4.5, 7.5, 6.5, 5.5).withColor(IDecoratedTerminal.RED),
            new TerminalBoundingBox(IDecoratedTerminal.NEGATIVE, 8.5, 4.5, 4.5, 10.5, 6.5, 5.5).withColor(IDecoratedTerminal.BLUE),
            new TerminalBoundingBox(IDecoratedTerminal.CONTROL, 7, 2, 4.5, 9, 4, 5.5).withColor(IDecoratedTerminal.GREEN)
    };

    public LeuBlock(Properties properties) {
        super(properties);
        setTerminalCollection(horizontalNorthTerminals(this, TERMINALS, box(2.5, 0, 4, 13.5, 15, 12)));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(HORIZONTAL_FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public InteractionResult onWire(BlockState state, UseOnContext context) {
        return ControlCable.onWire(this, state, context, new int[]{CONTROL}, () -> super.onWire(state, context));
    }

    @Override
    public boolean accepts(ItemStack wire) {
        return true;
    }

    @Override
    public Class<LeuBlockEntity> getBlockEntityClass() {
        return LeuBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends LeuBlockEntity> getBlockEntityType() {
        return PowerGridCatenary.LEU_BE.get();
    }
}
