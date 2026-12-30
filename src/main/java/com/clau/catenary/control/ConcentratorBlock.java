package com.clau.catenary.control;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.signal.LineSignalBlock;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;

/**
 * The signal concentrator: the grey box beside the track where the cables of the signals nearby meet, as in the
 * location cases of a real railway, from which one trunk cable goes on to the relay room. It has four terminals on
 * each side for the control cables that come in and a bigger one on top for the one that goes out, to a signal
 * manager, to an antenna by the track or to the next concentrator. Inside it is one piece: all nine are the same
 * connection, so it needs no power and does nothing but join.
 */
public class ConcentratorBlock extends HorizontalElectricBlock implements IBE<ConcentratorBlockEntity>, Reachable {
    /** The terminal on top, and how many there are at the sides. */
    public static final int TRUNK = 0, INPUTS = 8;
    static final int[] CONTROL = {0, 1, 2, 3, 4, 5, 6, 7, 8};
    /** In sixteenths, looking north: its door is to the north, and the cables come in at the west and at the east. */
    private static final TerminalBoundingBox[] TERMINALS = terminals();

    private static TerminalBoundingBox[] terminals() {
        TerminalBoundingBox[] all = new TerminalBoundingBox[1 + INPUTS];
        all[TRUNK] = new TerminalBoundingBox(IDecoratedTerminal.OUTPUT, 6.75, 13, 6.75, 9.25, 14, 9.25).withColor(LineSignalBlock.YELLOW);
        int i = 1;
        for (double x : new double[]{1.25, 14})
            for (double y : new double[]{7.75, 4.25})
                for (double z : new double[]{5.25, 9})
                    all[i++] = new TerminalBoundingBox(IDecoratedTerminal.INPUT, x, y, z, x + 0.75, y + 1.75, z + 1.75).withColor(LineSignalBlock.YELLOW);
        return all;
    }

    public ConcentratorBlock(Properties properties) {
        super(properties);
        setTerminalCollection(horizontalNorthTerminals(this, TERMINALS, Shapes.or(box(4, 0, 5, 12, 2, 11), box(2, 2, 4, 14, 12, 12), box(1.5, 12, 3.5, 14.5, 13, 12.5))));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(HORIZONTAL_FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public InteractionResult onWire(BlockState state, UseOnContext context) {
        return ControlCable.onWire(this, state, context, CONTROL, () -> super.onWire(state, context));
    }

    @Override
    public boolean accepts(ItemStack wire) {
        return true;
    }

    @Override
    public Class<ConcentratorBlockEntity> getBlockEntityClass() {
        return ConcentratorBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends ConcentratorBlockEntity> getBlockEntityType() {
        return PowerGridCatenary.CONCENTRATOR_BE.get();
    }
}
