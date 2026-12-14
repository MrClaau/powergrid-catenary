package com.clau.catenary.thirdrail;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.contact.ContactWire;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;

/** Low on the side of a train, looking out to where the third rail is. */
public class ShoeBlock extends HorizontalElectricBlock implements IBE<ShoeBlockEntity> {
    private static final TerminalBoundingBox[] TERMINALS = {
            new TerminalBoundingBox(IDecoratedTerminal.CONNECTOR, 6, 10, 12, 10, 14, 16)
    };

    public ShoeBlock(Properties properties) {
        super(properties);
        setTerminalCollection(horizontalNorthTerminals(this, TERMINALS, box(2, 0, 3, 14, 16, 13)));
    }

    @Override
    public boolean accepts(ItemStack wire) {
        return !ContactWire.isContactWire(wire.getItem()) && !wire.is(PowerGridCatenary.THIRD_RAIL);
    }

    /** Away from the train if it is put on its side, or else from whoever builds it: towards them, as they stand beside the train. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        var face = context.getClickedFace();
        return defaultBlockState().setValue(HORIZONTAL_FACING,
                face.getAxis().isHorizontal() ? face : context.getHorizontalDirection().getOpposite());
    }

    /** It hangs close to the ground, and must not get caught on anything there. */
    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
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
    public Class<ShoeBlockEntity> getBlockEntityClass() {
        return ShoeBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends ShoeBlockEntity> getBlockEntityType() {
        return PowerGridCatenary.SHOE_BE.get();
    }
}
