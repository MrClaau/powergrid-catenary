package com.clau.catenary.transformer;

import com.clau.catenary.PowerGridCatenary;
import com.simibubi.create.api.equipment.goggles.IProxyHoveringInformation;
import com.simibubi.create.api.schematic.requirement.SpecialBlockItemRequirement;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.ITerminalPlacement;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.electricity.transformer.TransformerBlock;
import org.patryk3211.powergrid.electricity.transformer.TransformerBlockEntity;

import java.util.Optional;

import static org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock.HORIZONTAL_FACING;

/**
 * A long, low transformer for the roof of a train. It is wound by hand like the ones of Power Grid, so it fits whatever
 * voltage the catenary has. The two tall insulators at the front are meant for the catenary. The low side comes out twice,
 * on top at the rear and under the middle, so that it can go on inside the train.
 */
public class RoofTransformerBlock extends TransformerBlock implements IBE<RoofTransformerBlockEntity>, IProxyHoveringInformation, SpecialBlockItemRequirement {
    public static final EnumProperty<RoofPart> PART = EnumProperty.create("part", RoofPart.class);
    /** The fans turn while there is voltage on any side. */
    public static final BooleanProperty SPINNING = BooleanProperty.create("spinning");
    /** As many as the winding screen of Power Grid is made for. */
    public static final int MAX_TURNS = 240;

    /** Facing north. Two places with the same number are the same terminal. */
    private static final double[][] HIGH = {{2, 13, .5, 5, 16, 3.5}, {11, 13, .5, 14, 16, 3.5}}, LOW = {{2, 11, 12.5, 5, 13, 15.5}, {11, 11, 12.5, 14, 13, 15.5}},
            UNDER = {{4, 0, 6.5, 7, 2, 9.5}, {9, 0, 6.5, 12, 2, 9.5}};
    private static final double[][][] TERMINALS = {
            {{2, 13, 2, 5, 16, 5}, {11, 13, 2, 14, 16, 5}, {2, 10, 11, 5, 12, 14}, {11, 10, 11, 14, 12, 14}},
            {HIGH[0], HIGH[1], null, null},
            {null, null, UNDER[0], UNDER[1]},
            {null, null, LOW[0], LOW[1]}
    };
    private static final double[][][] BOXES = {
            {{1, 0, 0, 15, 8, 16}, {2, 8, 2, 5, 16, 5}, {11, 8, 2, 14, 16, 5}, {2, 8, 11, 5, 12, 14}, {11, 8, 11, 14, 12, 14}},
            {{1.5, 3, 0, 14.5, 10, 16}, {1.5, 0, 1, 3.5, 3, 16}, {12.5, 0, 1, 14.5, 3, 16}, {2, 10, 4, 14, 11, 16}, {2, 10, .5, 5, 16, 3.5}, {11, 10, .5, 14, 16, 3.5}},
            {{1.5, 3, 0, 14.5, 10, 16}, {1.5, 0, 0, 3.5, 3, 16}, {12.5, 0, 0, 14.5, 3, 16}, {2, 10, 2, 14, 11, 14}, {4, 0, 6.5, 7, 3, 9.5}, {9, 0, 6.5, 12, 3, 9.5}},
            {{1.5, 3, 0, 14.5, 10, 16}, {1.5, 0, 0, 3.5, 3, 15}, {12.5, 0, 0, 14.5, 3, 15}, {2, 10, 0, 14, 11, 12}, {2, 10, 12.5, 5, 13, 15.5}, {11, 10, 12.5, 14, 13, 15.5}}
    };
    private static final VoxelShape[][] SHAPES = new VoxelShape[4][4];
    private static final ITerminalPlacement[][][] PLACES = new ITerminalPlacement[4][4][4];

    static {
        for (int part = 0; part < 4; part++)
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                int to = facing.get2DDataValue();
                VoxelShape shape = Shapes.empty();
                for (double[] b : BOXES[part]) {
                    double[] t = turn(b, facing);
                    shape = Shapes.or(shape, box(t[0], t[1], t[2], t[3], t[4], t[5]));
                }
                SHAPES[part][to] = shape;
                for (int i = 0; i < 4; i++)
                    if (TERMINALS[part][i] != null) {
                        double[] t = turn(TERMINALS[part][i], facing);
                        PLACES[part][to][i] = new TerminalBoundingBox(IDecoratedTerminal.CONNECTOR, t[0], t[1], t[2], t[3], t[4], t[5]);
                    }
            }
    }

    public RoofTransformerBlock(Properties properties) {
        super(properties, MAX_TURNS);
        // What was placed before it was three blocks long has no part saved and gets this one.
        registerDefaultState(defaultBlockState().setValue(HORIZONTAL_FACING, Direction.NORTH).setValue(PART, RoofPart.SINGLE).setValue(SPINNING, false));
    }

    /** From facing north to any other side. */
    private static double[] turn(double[] b, Direction facing) {
        for (Direction at = Direction.NORTH; at != facing; at = at.getClockWise())
            b = new double[]{16 - b[5], b[1], b[0], 16 - b[2], b[4], b[3]};
        return b;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(HORIZONTAL_FACING, PART, SPINNING);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(PART).ordinal()][state.getValue(HORIZONTAL_FACING).get2DDataValue()];
    }

    @Override
    public int terminalCount() {
        return 4;
    }

    @Nullable
    @Override
    public ITerminalPlacement terminal(BlockState state, int index) {
        return index < 0 || index >= 4 ? null : PLACES[state.getValue(PART).ordinal()][state.getValue(HORIZONTAL_FACING).get2DDataValue()][index];
    }

    @Override
    public boolean accepts(ItemStack wire) {
        return true;
    }

    /** The block that holds the windings. */
    public static BlockPos main(BlockPos pos, BlockState state) {
        return pos.relative(state.getValue(HORIZONTAL_FACING), -state.getValue(PART).offset);
    }

    private static BlockPos at(BlockPos main, BlockState state, RoofPart part) {
        return main.relative(state.getValue(HORIZONTAL_FACING), part.offset);
    }

    private static final RoofPart[] LONG = {RoofPart.MIDDLE, RoofPart.REAR, RoofPart.FRONT};

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = defaultBlockState().setValue(HORIZONTAL_FACING, context.getHorizontalDirection());
        // Centred on the click if it fits, or else to one side.
        for (RoofPart part : LONG) {
            BlockState here = state.setValue(PART, part);
            BlockPos main = main(context.getClickedPos(), here);
            boolean fits = true;
            for (RoofPart other : LONG)
                if (other != part) {
                    BlockPos pos = at(main, here, other);
                    fits &= context.getLevel().getWorldBorder().isWithinBounds(pos) && context.getLevel().getBlockState(pos).canBeReplaced(context);
                }
            if (fits)
                return here;
        }
        if (context.getLevel().isClientSide && context.getPlayer() != null)
            context.getPlayer().displayClientMessage(Component.translatable("powergrid_catenary.transformer.no_room"), true);
        return null;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide && state.getValue(PART) != RoofPart.SINGLE)
            fill(level, main(pos, state), state);
    }

    /** Puts the parts that are missing. */
    public static void fill(Level level, BlockPos main, BlockState state) {
        for (RoofPart part : LONG) {
            BlockState want = state.setValue(PART, part);
            BlockPos pos = at(main, state, part);
            if (!level.getBlockState(pos).equals(want))
                level.setBlock(pos, want, UPDATE_ALL);
        }
    }

    /** Starts or stops the fans of all its parts. */
    static void spin(Level level, BlockPos main, BlockState state, boolean spinning) {
        for (RoofPart part : state.getValue(PART) == RoofPart.SINGLE ? new RoofPart[]{RoofPart.SINGLE} : LONG) {
            BlockPos pos = at(main, state, part);
            BlockState there = level.getBlockState(pos);
            if (there.is(state.getBlock()) && there.getValue(PART) == part && there.getValue(SPINNING) != spinning)
                level.setBlock(pos, there.setValue(SPINNING, spinning), UPDATE_CLIENTS | UPDATE_KNOWN_SHAPE);
        }
    }

    /** Without one of its parts the rest goes too. The middle one is the one that drops. */
    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbour, LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        RoofPart part = state.getValue(PART);
        Direction facing = state.getValue(HORIZONTAL_FACING);
        if (part != RoofPart.SINGLE && side.getAxis() == facing.getAxis()) {
            int offset = part.offset + (side == facing ? 1 : -1);
            for (RoofPart other : LONG)
                if (other.offset == offset && !(neighbour.is(this) && neighbour.getValue(PART) == other && neighbour.getValue(HORIZONTAL_FACING) == facing))
                    return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, side, neighbour, level, pos, neighbourPos);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        // In creative nothing should drop, as with doors.
        if (!level.isClientSide && player.isCreative() && !state.getValue(PART).isMain()) {
            BlockPos main = main(pos, state);
            if (level.getBlockState(main).is(this))
                level.setBlock(main, Blocks.AIR.defaultBlockState(), UPDATE_ALL | UPDATE_SUPPRESS_DROPS);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        return state.getValue(PART) == RoofPart.SINGLE ? super.onWrenched(state, context) : InteractionResult.PASS;
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos main = main(context.getClickedPos(), state);
        BlockState there = level.getBlockState(main);
        if (!there.is(this))
            return InteractionResult.PASS;
        return super.onSneakWrenched(there, new UseOnContext(level, context.getPlayer(), context.getHand(), context.getItemInHand(),
                new BlockHitResult(context.getClickLocation(), context.getClickedFace(), main, false)));
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(HORIZONTAL_FACING, rotation.rotate(state.getValue(HORIZONTAL_FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(HORIZONTAL_FACING)));
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(this);
    }

    @Override
    public Optional<TransformerBlockEntity> getBlockEntity(Level level, BlockPos pos, BlockState state) {
        return Optional.ofNullable(getBlockEntity(level, main(pos, state)));
    }

    @Override
    protected boolean isInitiator(BlockPos pos, BlockState state, BlockPos initiator) {
        if (state.getValue(PART) == RoofPart.SINGLE)
            return pos.equals(initiator);
        BlockPos main = main(pos, state);
        for (RoofPart part : LONG)
            if (at(main, state, part).equals(initiator))
                return true;
        return false;
    }

    /** A schematic asks for one item, not for three. */
    @Override
    public ItemRequirement getRequiredItems(BlockState state, @Nullable BlockEntity be) {
        return state.getValue(PART).isMain() ? new ItemRequirement(ItemRequirement.ItemUseType.CONSUME, new ItemStack(this)) : ItemRequirement.NONE;
    }

    /** So the goggles work on any of its blocks. */
    @Override
    public BlockPos getInformationSource(Level level, BlockPos pos, BlockState state) {
        return main(pos, state);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART).isMain() ? IBE.super.newBlockEntity(pos, state) : null;
    }

    @Override
    public Class<RoofTransformerBlockEntity> getBlockEntityClass() {
        return RoofTransformerBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends RoofTransformerBlockEntity> getBlockEntityType() {
        return PowerGridCatenary.ROOF_TRANSFORMER_BE.get();
    }
}
