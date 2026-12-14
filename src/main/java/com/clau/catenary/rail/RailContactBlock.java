package com.clau.catenary.rail;

import com.clau.catenary.PowerGridCatenary;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;

/** Rides low on a train and hands its current back to the rails. */
public class RailContactBlock extends HorizontalElectricBlock implements IBE<RailContactBlockEntity> {
    private static final TerminalBoundingBox[] TERMINALS = {
            new TerminalBoundingBox(IDecoratedTerminal.CONNECTOR, 6, 9, 12, 10, 13, 16)
    };

    public RailContactBlock(Properties properties) {
        super(properties);
        setTerminalCollection(horizontalNorthTerminals(this, TERMINALS, box(4, 0, 4, 12, 16, 12)));
    }

    @Override
    public boolean accepts(ItemStack wire) {
        return !wire.is(PowerGridCatenary.CONTACT_WIRE);
    }

    @Override
    public Class<RailContactBlockEntity> getBlockEntityClass() {
        return RailContactBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends RailContactBlockEntity> getBlockEntityType() {
        return PowerGridCatenary.RAIL_CONTACT_BE.get();
    }
}
