package com.clau.catenary.support;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.rail.Tracks;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.createmod.catnip.math.VoxelShaper;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.ITerminalPlacement;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;

import java.text.DecimalFormat;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The arm on a catenary post. It holds the wires up to three and a half blocks out, and can be swung to either side of
 * the way it faces so that it reaches diagonal and curved tracks from a post in the grid.
 */
public class CantileverBlock extends HorizontalElectricBlock implements IBE<CantileverBlockEntity> {
    public static final IntegerProperty REACH = IntegerProperty.create("reach", 1, 3);
    /** Half a block more than the reach. */
    public static final BooleanProperty HALF = BooleanProperty.create("half");
    /** In steps of 22.5 degrees clockwise as seen from above, the middle one is straight ahead. */
    public static final IntegerProperty TURN = IntegerProperty.create("turn", 0, 6);
    public static final int AHEAD = 3;
    public static final EnumProperty<Stagger> STAGGER = EnumProperty.create("stagger", Stagger.class);
    private static final double TURN_STEP = 22.5;
    /** Height of the contact wires above the bottom of the block, and of the messenger wire above them. */
    private static final double WIRE_HEIGHT = 4;
    public static final double SYSTEM_HEIGHT = 1.25;
    private static final int TRACK_SEARCH = 12;
    /** The wires have to end up this close to the middle of the track for the arm to aim at it. */
    private static final double MAX_OFFSET = 0.6;

    // The wires hang outside of the block, so they are left out of its shape.
    private static final VoxelShaper SHAPE = VoxelShaper.forHorizontal(box(4, 2, 4, 12, 16, 16), Direction.NORTH);
    private final Map<BlockState, TerminalBoundingBox> terminals = new HashMap<>();

    public CantileverBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(HORIZONTAL_FACING, Direction.NORTH)
                .setValue(REACH, 2).setValue(HALF, false).setValue(TURN, AHEAD).setValue(STAGGER, Stagger.NONE));
        for (BlockState state : getStateDefinition().getPossibleStates()) {
            Vec3 tip = tip(state).scale(16);
            terminals.put(state, new TerminalBoundingBox(IDecoratedTerminal.CONNECTOR, 7 + tip.x, WIRE_HEIGHT - 1, 7 + tip.z,
                    9 + tip.x, WIRE_HEIGHT + 1, 9 + tip.z));
        }
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(REACH, HALF, TURN, STAGGER);
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        super.onPlace(state, level, pos, old, moved);
        if (!state.is(old.getBlock()))
            updateUpperGirder(state, level, pos);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        super.onRemove(state, level, pos, newState, moved);
        if (!state.is(newState.getBlock()))
            updateUpperGirder(state, level, pos);
    }

    /** The arm is two blocks tall against the pole, and the girder above it is not beside it, so it is told by hand. */
    private static void updateUpperGirder(BlockState state, Level level, BlockPos pos) {
        BlockPos girder = pos.relative(state.getValue(HORIZONTAL_FACING).getOpposite()).above();
        BlockState girderState = level.getBlockState(girder);
        if (!level.isClientSide && girderState.getBlock() instanceof com.simibubi.create.content.decoration.girder.GirderBlock)
            Block.updateOrDestroy(girderState, Block.updateFromNeighbourShapes(girderState, level, girder), level, girder, Block.UPDATE_ALL);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        Direction facing = face.getAxis().isHorizontal() ? face : context.getHorizontalDirection().getOpposite();
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        return Stagger.beside(level, pos, aim(level, pos, defaultBlockState().setValue(HORIZONTAL_FACING, facing)));
    }

    private static double length(BlockState state) {
        return state.getValue(REACH) + (state.getValue(HALF) ? 0.5 : 0);
    }

    private static double degrees(BlockState state) {
        return (state.getValue(TURN) - AHEAD) * TURN_STEP;
    }

    /** From the middle of the block to the point between the wires, seen from above. */
    static Vec3 tip(BlockState state) {
        return Vec3.directionFromRotation(0, (float) (state.getValue(HORIZONTAL_FACING).toYRot() + degrees(state))).scale(length(state) + state.getValue(STAGGER).extra());
    }

    static List<Tracks.Point> tracksNear(Level level, BlockPos pos) {
        Vec3 middle = Vec3.atBottomCenterOf(pos);
        return Tracks.pointsIn(level, new AABB(middle, middle).inflate(4.5, 0, 4.5).expandTowards(0, -TRACK_SEARCH, 0));
    }

    /** The reach and turn that put the wires over the middle of a track, with the arm as square to it as it can be. */
    private static BlockState aim(Level level, BlockPos pos, BlockState initial) {
        Vec3 middle = Vec3.atBottomCenterOf(pos);
        var tracks = tracksNear(level, pos);
        BlockState best = initial;
        double bestScore = Double.MAX_VALUE;
        for (int turn = 0; turn <= 2 * AHEAD; turn++)
            for (int reach = 1; reach <= 3; reach++)
                for (boolean half : new boolean[]{false, true}) {
                    BlockState state = initial.setValue(TURN, turn).setValue(REACH, reach).setValue(HALF, half);
                    Vec3 tip = tip(state);
                    Vec3 arm = tip.normalize();
                    for (var track : tracks) {
                        Vec3 offset = track.at().subtract(middle.add(tip));
                        double away = offset.horizontalDistance();
                        if (away > MAX_OFFSET)
                            continue;
                        // Of several tracks the nearest one, below and to the side.
                        double score = 2 * away + 0.25 * Math.abs(arm.dot(track.along())) + 0.3 * length(state)
                                + 0.02 * -offset.y + 0.01 * Math.abs(turn - AHEAD);
                        if (score < bestScore) {
                            bestScore = score;
                            best = state;
                        }
                    }
                }
        return best;
    }

    /** A wrench staggers the whole line at once. */
    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        Level level = context.getLevel();
        if (!level.isClientSide) {
            int arms = Stagger.toggleLine(level, context.getClickedPos());
            if (context.getPlayer() != null)
                context.getPlayer().displayClientMessage(Component.translatable("powergrid_catenary.cantilever."
                        + (arms > 0 ? "zigzag" : arms < 0 ? "straight" : "bend"), Math.abs(arms)), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** In half blocks from the shortest. */
    static int reach(BlockState state) {
        return 2 * (state.getValue(REACH) - 1) + (state.getValue(HALF) ? 1 : 0);
    }

    static BlockState withReach(BlockState state, int steps) {
        return state.setValue(REACH, 1 + steps / 2).setValue(HALF, steps % 2 == 1);
    }

    static String reachText(int steps) {
        return DecimalFormat.getInstance().format(1 + steps / 2.0);
    }

    static String turnText(int turn) {
        return DecimalFormat.getInstance().format((turn - AHEAD) * TURN_STEP) + "°";
    }

    @Override
    public VoxelShape getShape(BlockState state, net.minecraft.world.level.BlockGetter level, BlockPos pos,
                               net.minecraft.world.phys.shapes.CollisionContext context) {
        return SHAPE.get(state.getValue(HORIZONTAL_FACING));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        BlockState mirrored = super.mirror(state, mirror);
        return mirror == Mirror.NONE ? mirrored : mirrored.setValue(TURN, 2 * AHEAD - state.getValue(TURN));
    }

    @Override
    public int terminalCount() {
        return 1;
    }

    @Override
    public ITerminalPlacement terminal(BlockState state, int index) {
        return index == 0 ? terminals.get(state) : null;
    }

    /** The whole arm is one conductor, and the far end is out of reach of the cursor. */
    @Override
    public int terminalIndexAt(BlockState state, Vec3 pos) {
        return 0;
    }

    @Override
    public ITerminalPlacement terminalAt(BlockState state, Vec3 pos) {
        return terminal(state, 0);
    }

    @Override
    public boolean accepts(ItemStack wire) {
        return true;
    }

    @Override
    public Class<CantileverBlockEntity> getBlockEntityClass() {
        return CantileverBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends CantileverBlockEntity> getBlockEntityType() {
        return PowerGridCatenary.CANTILEVER_BE.get();
    }
}
