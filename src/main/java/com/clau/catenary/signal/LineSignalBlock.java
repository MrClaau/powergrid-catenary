package com.clau.catenary.signal;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.control.ControlCable;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;

/**
 * A light signal two blocks tall, all of it the board with the lamps, so that they are seen from afar: this is the
 * lower half, with the terminals, and {@link LineSignalHeadBlock} is the upper one. It has no mast of its own: its
 * brackets reach back to a girder of Create in the block behind. It is aimed at the track as the train signal of Create is, and it is one: it closes the
 * block of track behind it and stops the trains. Its lamps need power. Without it the signal goes dark and holds the
 * trains as if it were red, which is what a dark signal means on a real line.
 * <p>
 * It has a control terminal to each side: one to the signal ahead, from which it learns what that one shows, and one
 * to the signal behind, to which it tells what it shows itself.
 */
public class LineSignalBlock extends HorizontalElectricBlock implements IBE<LineSignalBlockEntity>, com.clau.catenary.control.Reachable {
    public static final EnumProperty<Aspect> ASPECT = EnumProperty.create("aspect", Aspect.class);
    public static final int POSITIVE = 0, NEGATIVE = 1, AHEAD = 2, BEHIND = 3, MANAGER = 4;
    static final int[] CONTROL = {AHEAD, BEHIND, MANAGER};
    /** The colour of the terminals that join a signal and its manager. */
    public static final int YELLOW = 0xFFD23A;

    /** In sixteenths, with the lamps looking north: at the foot of the board, behind, and on the sides of the case. */
    private static final TerminalBoundingBox[] TERMINALS = {
            new TerminalBoundingBox(IDecoratedTerminal.POSITIVE, 3, 1, 12, 5.5, 3.5, 13.5).withColor(IDecoratedTerminal.RED),
            new TerminalBoundingBox(IDecoratedTerminal.NEGATIVE, 10.5, 1, 12, 13, 3.5, 13.5).withColor(IDecoratedTerminal.BLUE),
            new TerminalBoundingBox(IDecoratedTerminal.INPUT, 1.5, 1, 7.5, 3, 3.5, 9.5).withColor(IDecoratedTerminal.GREEN),
            new TerminalBoundingBox(IDecoratedTerminal.OUTPUT, 13, 1, 7.5, 14.5, 3.5, 9.5).withColor(IDecoratedTerminal.GRAY),
            new TerminalBoundingBox(IDecoratedTerminal.CONTROL, 6.75, 1, 12, 9.25, 3.5, 13.5).withColor(YELLOW)
    };

    public LineSignalBlock(Properties properties) {
        // The lit lamp lights the ground around it, as much as a torch nearly.
        super(properties.lightLevel(state -> state.getValue(ASPECT) == Aspect.OFF ? 0 : 12));
        registerDefaultState(defaultBlockState().setValue(ASPECT, Aspect.OFF));
        setTerminalCollection(horizontalNorthTerminals(this, TERMINALS, box(1, 0, 5, 15, 16, 12)));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ASPECT);
    }

    /** The lamps look at whoever places it, and there has to be room for them above. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos above = context.getClickedPos().above();
        if (above.getY() > context.getLevel().getMaxBuildHeight() - 1 || !context.getLevel().getBlockState(above).canBeReplaced(context))
            return null;
        return defaultBlockState().setValue(HORIZONTAL_FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        placeHead(level, pos, state);
    }

    static void placeHead(Level level, BlockPos pos, BlockState state) {
        level.setBlock(pos.above(), PowerGridCatenary.LINE_SIGNAL_HEAD.get().defaultBlockState()
                .setValue(LineSignalHeadBlock.FACING, state.getValue(HORIZONTAL_FACING)), Block.UPDATE_ALL);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level.getBlockState(pos.above()).getBlock() instanceof LineSignalHeadBlock)
            level.removeBlock(pos.above(), false);
        super.onRemove(state, level, pos, newState, moved);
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
    public Class<LineSignalBlockEntity> getBlockEntityClass() {
        return LineSignalBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends LineSignalBlockEntity> getBlockEntityType() {
        return PowerGridCatenary.LINE_SIGNAL_BE.get();
    }
}
