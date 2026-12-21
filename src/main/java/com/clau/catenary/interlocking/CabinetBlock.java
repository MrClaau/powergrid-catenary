package com.clau.catenary.interlocking;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.control.ControlCable;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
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
 * The signal manager: the cabinet beside the track that works the signals of one section of a railway, as the relay
 * room of a signal box does. Every signal whose yellow terminal is joined to its own by a control cable is its own, and so
 * are the switch machines on the way from one of them to the next signal. It finds the routes between them, sets them
 * for the trains that come, or leaves that to whoever works its track diagram, and keeps two routes that cross from
 * being set at once. It is two blocks high: the block above is a {@link CabinetTopBlock}.
 * <p>
 * Its fourth terminal is for the cable to a control desk, which shows the sections of all the managers joined to it.
 */
public class CabinetBlock extends HorizontalElectricBlock implements IBE<CabinetBlockEntity>, com.clau.catenary.control.Reachable {
    public static final BooleanProperty LIT = BooleanProperty.create("lit");
    public static final int POSITIVE = 0, NEGATIVE = 1, SIGNALS = 2, DESK = 3;
    static final int[] CONTROL = {SIGNALS, DESK};
    private static final TerminalBoundingBox[] TERMINALS = {
            new TerminalBoundingBox(IDecoratedTerminal.POSITIVE, 2, 1, 13, 4, 3, 14.5).withColor(IDecoratedTerminal.RED),
            new TerminalBoundingBox(IDecoratedTerminal.NEGATIVE, 5, 1, 13, 7, 3, 14.5).withColor(IDecoratedTerminal.BLUE),
            new TerminalBoundingBox(IDecoratedTerminal.CONTROL, 9, 1, 13, 11, 3, 14.5).withColor(com.clau.catenary.signal.LineSignalBlock.YELLOW),
            new TerminalBoundingBox(IDecoratedTerminal.OUTPUT, 12, 1, 13, 14, 3, 14.5).withColor(IDecoratedTerminal.GRAY)
    };

    public CabinetBlock(Properties properties) {
        super(properties.lightLevel(state -> state.getValue(LIT) ? 5 : 0));
        registerDefaultState(defaultBlockState().setValue(LIT, false));
        setTerminalCollection(horizontalNorthTerminals(this, TERMINALS, box(1, 0, 3, 15, 16, 13)));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(LIT);
    }

    /** Its door looks at whoever places it, and there has to be room for its upper half. */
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
        placeTop(level, pos, state);
    }

    static void placeTop(Level level, BlockPos pos, BlockState state) {
        level.setBlock(pos.above(), PowerGridCatenary.CABINET_TOP.get().defaultBlockState()
                .setValue(CabinetTopBlock.FACING, state.getValue(HORIZONTAL_FACING)).setValue(CabinetTopBlock.LIT, state.getValue(LIT)), Block.UPDATE_ALL);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level.getBlockState(pos.above()).getBlock() instanceof CabinetTopBlock)
            level.removeBlock(pos.above(), false);
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return openPlan(level, pos, player);
    }

    /** Opens the track diagram, unless what is in hand is for the block itself, as a wire or a wrench. */
    static InteractionResult openPlan(Level level, BlockPos pos, Player player) {
        ItemStack held = player.getMainHandItem();
        if (held.getItem() instanceof com.clau.catenary.linking.LinkerItem || held.getItem() instanceof org.patryk3211.powergrid.electricity.wire.IWire
                || held.is(org.patryk3211.powergrid.collections.ModdedItems.WIRE_CUTTER.get()) || com.simibubi.create.AllItems.WRENCH.isIn(held))
            return InteractionResult.PASS;
        if (level.isClientSide)
            com.clau.catenary.client.PlanScreen.open(pos);
        return InteractionResult.sidedSuccess(level.isClientSide);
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
    public Class<CabinetBlockEntity> getBlockEntityClass() {
        return CabinetBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends CabinetBlockEntity> getBlockEntityType() {
        return PowerGridCatenary.CABINET_BE.get();
    }
}
