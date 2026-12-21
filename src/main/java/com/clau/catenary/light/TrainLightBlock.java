package com.clau.catenary.light;

import com.clau.catenary.PowerGridCatenary;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.patryk3211.powergrid.collections.ModdedItems;
import org.patryk3211.powergrid.electricity.base.DirectionalElectricBlock;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.electricity.base.terminals.BlockStateTerminalCollection;
import org.patryk3211.powergrid.electricity.wire.powercord.IAcceptCord;

/**
 * A lamp that lies against the face it was placed on and shines away from it. It takes a wire on each terminal,
 * or a cord anywhere on it.
 */
public class TrainLightBlock extends DirectionalElectricBlock implements IBE<TrainLightBlockEntity>, IAcceptCord {
    public static final EnumProperty<LightColor> COLOR = EnumProperty.create("color", LightColor.class);
    public static final IntegerProperty GLOW = IntegerProperty.create("glow", 0, 2);
    /** Good by default only so that lights placed before this existed keep their bulb: a new one is placed empty. */
    public static final EnumProperty<LightBulb> BULB = EnumProperty.create("bulb", LightBulb.class);

    private static final TerminalBoundingBox[] MARKER_TERMINALS = {
            new TerminalBoundingBox(IDecoratedTerminal.POSITIVE, 2.5, 7, 14, 5, 9, 16).withColor(IDecoratedTerminal.RED),
            new TerminalBoundingBox(IDecoratedTerminal.NEGATIVE, 11, 7, 14, 13.5, 9, 16).withColor(IDecoratedTerminal.BLUE)
    };
    private static final TerminalBoundingBox[] HEADLIGHT_TERMINALS = {
            new TerminalBoundingBox(IDecoratedTerminal.POSITIVE, 0.5, 6.5, 13, 3, 9.5, 16).withColor(IDecoratedTerminal.RED),
            new TerminalBoundingBox(IDecoratedTerminal.NEGATIVE, 13, 6.5, 13, 15.5, 9.5, 16).withColor(IDecoratedTerminal.BLUE)
    };
    /** In sixteenths, hanging on the south side of the block. */
    private static final AABB MARKER_BODY = new AABB(4.75, 4.75, 12, 11.25, 11.25, 16), MARKER_SOCKETS = new AABB(2.5, 7, 14, 13.5, 9, 16);
    private static final AABB HEADLIGHT_BODY = new AABB(3.5, 3.5, 12.5, 12.5, 12.5, 16), HEADLIGHT_SOCKETS = new AABB(0.5, 6.5, 12.5, 15.5, 9.5, 16);

    public final LightKind kind;

    public TrainLightBlock(Properties properties, LightKind kind) {
        super(properties.lightLevel(state -> kind.emission(state.getValue(GLOW))));
        this.kind = kind;
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(COLOR, LightColor.WHITE).setValue(GLOW, 0).setValue(BULB, LightBulb.GOOD));
        TerminalBoundingBox[] terminals = kind == LightKind.MARKER ? MARKER_TERMINALS : HEADLIGHT_TERMINALS;
        setTerminalCollection(BlockStateTerminalCollection.builder(this)
                .forAllStates(state -> BlockStateTerminalCollection.each(terminals, terminal -> turn(terminal, state.getValue(FACING))))
                .withShapeMapper(state -> shape(kind, state))
                .build());
    }

    /** The same turn for the terminals and for the shape, which is also the one of the model. */
    private static TerminalBoundingBox turn(TerminalBoundingBox box, Direction facing) {
        return switch (facing) {
            case NORTH -> box;
            case SOUTH -> box.rotateAroundY(180);
            case EAST -> box.rotateAroundY(90);
            case WEST -> box.rotateAroundY(-90);
            case UP -> box.rotateAroundX(-90);
            case DOWN -> box.rotateAroundX(90);
        };
    }

    private static VoxelShape shape(LightKind kind, BlockState state) {
        AABB[] boxes = kind == LightKind.MARKER ? new AABB[]{MARKER_BODY, MARKER_SOCKETS}
                : new AABB[]{HEADLIGHT_BODY, HEADLIGHT_SOCKETS, HeadlightBlock.head(HeadlightBlock.degrees(state))};
        VoxelShape shape = Shapes.empty();
        for (AABB box : boxes)
            shape = Shapes.or(shape, turn(new TerminalBoundingBox(Component.empty(), box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ), state.getValue(FACING)).getShape());
        return shape;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(COLOR, GLOW, BULB);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getClickedFace()).setValue(BULB, LightBulb.NONE);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (stack.getItem() instanceof DyeItem dye) {
            LightColor color = LightColor.of(dye.getDyeColor());
            if (color == null || color == state.getValue(COLOR))
                return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            if (!level.isClientSide) {
                level.setBlockAndUpdate(pos, state.setValue(COLOR, color));
                level.playSound(null, pos, SoundEvents.DYE_USE, SoundSource.BLOCKS, 1, 1);
                stack.consume(1, player);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (stack.is(ModdedItems.LIGHT_BULB.get()) && level.getBlockEntity(pos) instanceof TrainLightBlockEntity light && light.bulb() != LightBulb.GOOD) {
            if (!level.isClientSide) {
                light.fitBulb();
                level.playSound(null, pos, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 1, 1);
                stack.consume(1, player);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    /** A short click with an empty hand away from the menus takes the bulb out. */
    @Override
    protected net.minecraft.world.InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.getBlockEntity(pos) instanceof TrainLightBlockEntity light && light.bulb() != LightBulb.NONE) {
            light.handBulb(player);
            return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
        }
        return super.useWithoutItem(state, level, pos, player, hit);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moved) {
        super.neighborChanged(state, level, pos, block, from, moved);
        if (!level.isClientSide)
            withBlockEntityDo(level, pos, TrainLightBlockEntity::updateSignal);
    }

    /** One for the creative menu, or for picking. */
    public ItemStack stack(LightColor color) {
        var stack = new ItemStack(this);
        stack.set(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY.with(COLOR, color));
        return stack;
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return stack(state.getValue(COLOR));
    }

    @Override
    public Class<TrainLightBlockEntity> getBlockEntityClass() {
        return TrainLightBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends TrainLightBlockEntity> getBlockEntityType() {
        return PowerGridCatenary.TRAIN_LIGHT_BE.get();
    }
}
