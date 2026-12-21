package com.clau.catenary.balise;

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
 * A Eurobalise group: two yellow boxes between the rails, which are drawn on the track it was aimed at, and a small
 * junction box by the track, which is the block. A fixed one always says the same; a switchable one says what the LEU
 * on its control cable gives it. Neither needs power: the antenna of the train feeds them as it goes over.
 */
public class BaliseBlock extends HorizontalElectricBlock implements IBE<BaliseBlockEntity>, com.clau.catenary.control.Reachable {
    private static final TerminalBoundingBox[] FIXED = {};
    private static final TerminalBoundingBox[] SWITCHABLE = {
            new TerminalBoundingBox(IDecoratedTerminal.CONTROL, 7, 3, 9, 9, 5, 10.5).withColor(IDecoratedTerminal.GREEN)
    };
    static final int[] CONTROL = {0}, NONE = {};

    public final boolean switchable;

    public BaliseBlock(Properties properties, boolean switchable) {
        super(properties);
        this.switchable = switchable;
        setTerminalCollection(horizontalNorthTerminals(this, switchable ? SWITCHABLE : FIXED, box(5, 0, 5, 11, 11, 11)));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(HORIZONTAL_FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public InteractionResult onWire(BlockState state, UseOnContext context) {
        return ControlCable.onWire(this, state, context, switchable ? CONTROL : NONE, () -> super.onWire(state, context));
    }

    @Override
    public boolean accepts(ItemStack wire) {
        return switchable && ControlCable.is(wire);
    }

    @Override
    public Class<BaliseBlockEntity> getBlockEntityClass() {
        return BaliseBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends BaliseBlockEntity> getBlockEntityType() {
        return PowerGridCatenary.BALISE_BE.get();
    }
}
