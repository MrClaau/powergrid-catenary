package com.clau.catenary.radio;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.control.ControlCable;
import com.clau.catenary.radio.TrackAntennaPartBlock.Part;
import com.clau.catenary.signal.LineSignalBlock;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;

/**
 * The radio antenna by the track, as the ones of a real railway: a mast with a tall panel at each side. It is three
 * blocks wide, two high and one thick. This block is the foot of the mast, in the middle, and the other five are
 * {@link TrackAntennaPartBlock}s; the mast is drawn as a girder of Create, so that it goes on top of a pole of them.
 * It hears the trains that tell their speed within {@link Radio#RANGE} blocks of it, and the signal manager its
 * yellow terminal is joined to shows what it hears on its diagram. It needs the lineside supply, as a signal does.
 * <p>
 * Two antennas on the same frequency and no farther apart than {@link Radio#LINK} talk to each other, and then the
 * control cable of one goes on from the other: signals cabled to an antenna far away belong to the signal manager
 * that another one is cabled to. See {@link Radio#peers}.
 */
public class TrackAntennaBlock extends HorizontalElectricBlock implements IBE<TrackAntennaBlockEntity>, com.clau.catenary.control.Reachable {
    public static final int POSITIVE = 0, NEGATIVE = 1, MANAGER = 2;
    /** In sixteenths, looking north: on the box at the foot of the mast. */
    private static final TerminalBoundingBox[] TERMINALS = {
            new TerminalBoundingBox(IDecoratedTerminal.POSITIVE, 5.5, 4.75, 2.25, 7.2, 6.45, 3).withColor(IDecoratedTerminal.RED),
            new TerminalBoundingBox(IDecoratedTerminal.NEGATIVE, 8.8, 4.75, 2.25, 10.5, 6.45, 3).withColor(IDecoratedTerminal.BLUE),
            new TerminalBoundingBox(IDecoratedTerminal.CONTROL, 7.15, 2, 2.25, 8.85, 3.7, 3).withColor(LineSignalBlock.YELLOW)
    };

    public TrackAntennaBlock(Properties properties) {
        super(properties);
        // The mast, the box with the terminals on its front, the plate of its radio set above it with the two boxes of
        // the frequency, and the start of the two pipes that hold the panels.
        setTerminalCollection(horizontalNorthTerminals(this, TERMINALS,
                Shapes.or(box(4, 0, 4, 12, 16, 12), box(5, 1, 3, 11, 8, 4), box(4.5, 10.5, 3.5, 11.5, 15.5, 4), box(0, 8.5, 7, 16, 10.5, 9))));
    }

    /** It needs room for its five other blocks. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection().getOpposite();
        Level level = context.getLevel();
        for (Part part : Part.values()) {
            BlockPos at = part.from(context.getClickedPos(), facing);
            if (at.getY() >= level.getMaxBuildHeight() || !level.getBlockState(at).canBeReplaced(context))
                return null;
        }
        return defaultBlockState().setValue(HORIZONTAL_FACING, facing);
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        super.onPlace(state, level, pos, old, moved);
        if (level.isClientSide)
            return;
        if (old.is(this) && old.getValue(HORIZONTAL_FACING) != state.getValue(HORIZONTAL_FACING))
            clear(level, pos, old);
        raise(level, pos, state);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && !level.isClientSide)
            clear(level, pos, state);
        super.onRemove(state, level, pos, newState, moved);
    }

    /** Puts its other blocks where there is room for them. However it was put there, it is whole. */
    static void raise(Level level, BlockPos pos, BlockState state) {
        Direction facing = state.getValue(HORIZONTAL_FACING);
        for (Part part : Part.values()) {
            BlockPos at = part.from(pos, facing);
            BlockState wanted = PowerGridCatenary.TRACK_ANTENNA_PART.get().defaultBlockState()
                    .setValue(TrackAntennaPartBlock.FACING, facing).setValue(TrackAntennaPartBlock.PART, part);
            if (!level.isLoaded(at) || at.getY() >= level.getMaxBuildHeight())
                continue;
            BlockState there = level.getBlockState(at);
            if (there == wanted)
                continue;
            if (there.canBeReplaced() || there.getBlock() instanceof TrackAntennaPartBlock && TrackAntennaPartBlock.foot(at, there).equals(pos))
                level.setBlock(at, wanted, Block.UPDATE_ALL);
        }
    }

    /** Takes its other blocks away, as they were with the state it had. */
    private static void clear(Level level, BlockPos pos, BlockState state) {
        for (Part part : Part.values()) {
            BlockPos at = part.from(pos, state.getValue(HORIZONTAL_FACING));
            BlockState there = level.getBlockState(at);
            if (there.getBlock() instanceof TrackAntennaPartBlock && TrackAntennaPartBlock.foot(at, there).equals(pos))
                level.removeBlock(at, false);
        }
    }

    /** It is not turned with the wrench: its five other blocks may have no room the other way. */
    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        return InteractionResult.PASS;
    }

    @Override
    public InteractionResult onWire(BlockState state, UseOnContext context) {
        return ControlCable.onWire(this, state, context, new int[]{MANAGER}, () -> super.onWire(state, context));
    }

    @Override
    public boolean accepts(ItemStack wire) {
        return true;
    }

    @Override
    public Class<TrackAntennaBlockEntity> getBlockEntityClass() {
        return TrackAntennaBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends TrackAntennaBlockEntity> getBlockEntityType() {
        return PowerGridCatenary.TRACK_ANTENNA_BE.get();
    }
}
