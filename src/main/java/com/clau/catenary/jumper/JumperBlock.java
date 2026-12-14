package com.clau.catenary.jumper;

import com.clau.catenary.PowerGridCatenary;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.electricity.wire.powercord.IAcceptCord;

/** A socket on the end wall of a carriage. Once the carriage is coupled, a thick cable hangs from it to the socket of the next one. */
public class JumperBlock extends HorizontalElectricBlock implements IBE<JumperBlockEntity>, IAcceptCord {
    private static final TerminalBoundingBox[] TERMINALS = {
            new TerminalBoundingBox(IDecoratedTerminal.POSITIVE, 0.5, 6.5, 13, 3, 9.5, 16).withColor(IDecoratedTerminal.RED),
            new TerminalBoundingBox(IDecoratedTerminal.NEGATIVE, 13, 6.5, 13, 15.5, 9.5, 16).withColor(IDecoratedTerminal.BLUE)
    };

    public JumperBlock(Properties properties) {
        super(properties);
        setTerminalCollection(horizontalNorthTerminals(this, TERMINALS,
                Shapes.or(box(3, 3, 13, 13, 13, 16), box(4.5, 4.5, 10, 11.5, 11.5, 13), box(0.5, 6.5, 13, 15.5, 9.5, 16))));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        return defaultBlockState().setValue(HORIZONTAL_FACING, face.getAxis().isHorizontal() ? face : context.getHorizontalDirection().getOpposite());
    }

    @Override
    public Class<JumperBlockEntity> getBlockEntityClass() {
        return JumperBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends JumperBlockEntity> getBlockEntityType() {
        return PowerGridCatenary.JUMPER_BE.get();
    }
}
