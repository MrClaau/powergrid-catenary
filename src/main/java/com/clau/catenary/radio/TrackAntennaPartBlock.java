package com.clau.catenary.radio;

import com.clau.catenary.PowerGridCatenary;
import com.simibubi.create.api.equipment.goggles.IProxyHoveringInformation;
import net.createmod.catnip.math.VoxelShaper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/**
 * One of the five blocks of a {@link TrackAntennaBlock} that are not its foot: the upper half of the mast, and the two
 * halves of the panel at each side. It draws nothing, for the foot draws the whole antenna, and it goes with the foot:
 * breaking any of them breaks the antenna.
 */
public class TrackAntennaPartBlock extends Block implements IProxyHoveringInformation {
    /** Which of the five it is. Left and right are as the model has them when it looks north: west and east. */
    public enum Part implements StringRepresentable {
        TOP(0, 1), LEFT(-1, 0), LEFT_TOP(-1, 1), RIGHT(1, 0), RIGHT_TOP(1, 1);

        private final int side, up;

        Part(int side, int up) {
            this.side = side;
            this.up = up;
        }

        /** Where this one is, for an antenna with its foot there that looks that way. */
        public BlockPos from(BlockPos foot, Direction facing) {
            return foot.relative(facing.getClockWise(), side).above(up);
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);
    /** In sixteenths, looking north. A panel is four wide and two thick, and its pipe reaches the mast. */
    private static final Map<Part, VoxelShaper> SHAPES = new EnumMap<>(Part.class);

    static {
        SHAPES.put(Part.TOP, shaper(Shapes.or(box(4, 0, 4, 12, 16, 12), box(0, 7.5, 7, 16, 9.5, 9))));
        SHAPES.put(Part.LEFT, shaper(Shapes.or(box(6.5, 0, 5, 9, 16, 11), box(9, 8.5, 7, 16, 10.5, 9))));
        SHAPES.put(Part.LEFT_TOP, shaper(Shapes.or(box(6.5, 0, 5, 9, 15, 11), box(9, 7.5, 7, 16, 9.5, 9))));
        SHAPES.put(Part.RIGHT, shaper(Shapes.or(box(7, 0, 5, 9.5, 16, 11), box(0, 8.5, 7, 7, 10.5, 9))));
        SHAPES.put(Part.RIGHT_TOP, shaper(Shapes.or(box(7, 0, 5, 9.5, 15, 11), box(0, 7.5, 7, 7, 9.5, 9))));
    }

    private static VoxelShaper shaper(VoxelShape north) {
        return VoxelShaper.forHorizontal(north, Direction.NORTH);
    }

    public TrackAntennaPartBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(PART, Part.TOP));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART);
    }

    /** Where the foot of its antenna is. */
    public static BlockPos foot(BlockPos pos, BlockState state) {
        Part part = state.getValue(PART);
        return pos.relative(state.getValue(FACING).getClockWise(), -part.side).below(part.up);
    }

    /** Its antenna, if it is whole. */
    public static TrackAntennaBlockEntity antenna(BlockGetter level, BlockPos pos, BlockState state) {
        return level.getBlockEntity(foot(pos, state)) instanceof TrackAntennaBlockEntity antenna ? antenna : null;
    }

    private static boolean has(Level level, BlockPos foot, BlockState state) {
        BlockState main = level.getBlockState(foot);
        return main.getBlock() instanceof TrackAntennaBlock && main.getValue(HorizontalElectricBlock.HORIZONTAL_FACING) == state.getValue(FACING);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(PART)).get(state.getValue(FACING));
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    /** Whatever takes it away takes the antenna with it. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!level.isClientSide && !state.is(newState.getBlock()) && has(level, foot(pos, state), state))
            level.destroyBlock(foot(pos, state), true);
        super.onRemove(state, level, pos, newState, moved);
    }

    /** Broken by a player: the antenna drops from its foot, if not in creative. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && has(level, foot(pos, state), state))
            level.destroyBlock(foot(pos, state), !player.isCreative(), player);
        return super.playerWillDestroy(level, pos, state, player);
    }

    /** The goggles tell of the antenna wherever one looks at it. */
    @Override
    public BlockPos getInformationSource(Level level, BlockPos pos, BlockState state) {
        return foot(pos, state);
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(PowerGridCatenary.TRACK_ANTENNA.get());
    }
}
