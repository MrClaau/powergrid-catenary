package com.clau.catenary.rail;

import com.clau.catenary.PowerGridCatenary;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;

/** Stands beside a track and ties its rails to a wire of the grid. */
public class RailBondBlock extends HorizontalElectricBlock implements IBE<RailBondBlockEntity> {
    private static final TerminalBoundingBox[] TERMINALS = {
            new TerminalBoundingBox(IDecoratedTerminal.CONNECTOR, 6, 6, 6, 10, 10, 10)
    };

    public RailBondBlock(Properties properties) {
        super(properties);
        setTerminalCollection(horizontalNorthTerminals(this, TERMINALS, box(3, 0, 3, 13, 6, 13)));
    }

    @Override
    public boolean accepts(ItemStack wire) {
        return true;
    }

    @Override
    public Class<RailBondBlockEntity> getBlockEntityClass() {
        return RailBondBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends RailBondBlockEntity> getBlockEntityType() {
        return PowerGridCatenary.RAIL_BOND_BE.get();
    }
}
