package com.clau.catenary.interlocking;

import com.clau.catenary.PowerGridCatenary;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;

/**
 * The desk of a traffic control centre: it shows the whole railway it stands by, with its trains, and works every
 * {@link CabinetBlock} on it, however far, as the centre of a line does its stations. Desks side by side that look the
 * same way are one long desk, with one wide screen; it is enough to give one of them its 120 V.
 */
public class ControlDeskBlock extends HorizontalElectricBlock implements IBE<ControlDeskBlockEntity>, com.clau.catenary.control.Reachable {
    /** Whether there is another one at that side, as one looks at the front. */
    public static final BooleanProperty LEFT = BooleanProperty.create("left"), RIGHT = BooleanProperty.create("right");
    private static final TerminalBoundingBox[] TERMINALS = {
            new TerminalBoundingBox(IDecoratedTerminal.POSITIVE, 2.5, 1, 14, 4.5, 3, 15.5).withColor(IDecoratedTerminal.RED),
            new TerminalBoundingBox(IDecoratedTerminal.NEGATIVE, 6, 1, 14, 8, 3, 15.5).withColor(IDecoratedTerminal.BLUE),
            new TerminalBoundingBox(IDecoratedTerminal.INPUT, 11.5, 1, 14, 13.5, 3, 15.5).withColor(IDecoratedTerminal.GRAY)
    };
    /** The terminal for the control cable to the signal managers. */
    static final int[] CONTROL = {2};

    public ControlDeskBlock(Properties properties) {
        super(properties);
        setTerminalCollection(horizontalNorthTerminals(this, TERMINALS,
                net.minecraft.world.phys.shapes.Shapes.or(box(0, 0, 1, 16, 6, 14), box(0, 6, 4, 16, 8, 14),
                        box(0, 8, 8, 16, 12.5, 14), box(0, 12.5, 9.5, 16, 16, 12.5))));
        registerDefaultState(defaultBlockState().setValue(LEFT, false).setValue(RIGHT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(LEFT, RIGHT);
    }

    private static boolean goesOn(BlockState state, BlockState other) {
        return other.getBlock() instanceof ControlDeskBlock && other.getValue(HORIZONTAL_FACING) == state.getValue(HORIZONTAL_FACING);
    }

    /** The way to the desk at the left of it, as one looks at the front. */
    static Direction left(BlockState state) {
        return state.getValue(HORIZONTAL_FACING).getClockWise();
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState other, LevelAccessor level, BlockPos pos, BlockPos at) {
        BlockState now = super.updateShape(state, side, other, level, pos, at);
        if (!(now.getBlock() instanceof ControlDeskBlock) || side.getAxis().isVertical())
            return now;
        return side == left(now) ? now.setValue(LEFT, goesOn(now, other)) : side == left(now).getOpposite() ? now.setValue(RIGHT, goesOn(now, other)) : now;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = defaultBlockState().setValue(HORIZONTAL_FACING, context.getHorizontalDirection().getOpposite());
        BlockPos pos = context.getClickedPos();
        return state.setValue(LEFT, goesOn(state, context.getLevel().getBlockState(pos.relative(left(state)))))
                .setValue(RIGHT, goesOn(state, context.getLevel().getBlockState(pos.relative(left(state).getOpposite()))));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return CabinetBlock.openPlan(level, pos, player);
    }

    @Override
    public InteractionResult onWire(BlockState state, net.minecraft.world.item.context.UseOnContext context) {
        return com.clau.catenary.control.ControlCable.onWire(this, state, context, CONTROL, () -> super.onWire(state, context));
    }

    @Override
    public boolean accepts(ItemStack wire) {
        return true;
    }

    @Override
    public Class<ControlDeskBlockEntity> getBlockEntityClass() {
        return ControlDeskBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends ControlDeskBlockEntity> getBlockEntityType() {
        return PowerGridCatenary.CONTROL_DESK_BE.get();
    }
}
