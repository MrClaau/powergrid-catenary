package com.clau.catenary.pantograph;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.contact.ContactWire;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;

public class PantographBlock extends HorizontalElectricBlock implements IBE<PantographBlockEntity> {
    public static final EnumProperty<DyeColor> COLOR = EnumProperty.create("color", DyeColor.class);

    private static final TerminalBoundingBox[] TERMINALS = {
            new TerminalBoundingBox(IDecoratedTerminal.CONNECTOR, 6, 4, 12, 10, 8, 16)
    };

    /** Whether it has the two arms of a diamond, one forwards and one back, instead of a single arm. Only the drawing changes. */
    public final boolean diamond;

    public PantographBlock(Properties properties) {
        this(properties, false);
    }

    public PantographBlock(Properties properties, boolean diamond) {
        super(properties);
        this.diamond = diamond;
        registerDefaultState(defaultBlockState().setValue(COLOR, DyeColor.WHITE));
        setTerminalCollection(horizontalNorthTerminals(this, TERMINALS, box(0, 0, 0, 16, 4, 16)));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(COLOR);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!(stack.getItem() instanceof DyeItem dye) || dye.getDyeColor() == state.getValue(COLOR))
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        if (!level.isClientSide) {
            level.setBlockAndUpdate(pos, state.setValue(COLOR, dye.getDyeColor()));
            level.playSound(null, pos, SoundEvents.DYE_USE, SoundSource.BLOCKS, 1, 1);
            stack.consume(1, player);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    /** One for the creative menu, or for picking. */
    public ItemStack stack(DyeColor color) {
        var stack = new ItemStack(this);
        stack.set(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY.with(COLOR, color));
        return stack;
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return stack(state.getValue(COLOR));
    }

    @Override
    public boolean accepts(ItemStack wire) {
        return !ContactWire.isContactWire(wire.getItem());
    }

    /** Create gets most clicks first: held down they open the menu of the block entity, and short ones do the same as this. */
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty())
            return InteractionResult.PASS;
        if (!level.isClientSide)
            withBlockEntityDo(level, pos, be -> be.toggle(player));
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public Class<PantographBlockEntity> getBlockEntityClass() {
        return PantographBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends PantographBlockEntity> getBlockEntityType() {
        return PowerGridCatenary.PANTOGRAPH_BE.get();
    }
}
