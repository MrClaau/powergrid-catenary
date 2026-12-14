package com.clau.catenary.thirdrail;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.contact.ContactWire;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;

/** Where a third rail is fed. It is put up together with the rail, and stands at the side of its block that is away from the track. */
public class RailPostBlock extends HorizontalElectricBlock implements IBE<RailPostBlockEntity> {
    private static final double OUT = 0.25;
    private static final TerminalBoundingBox[] TERMINALS = {
            new TerminalBoundingBox(IDecoratedTerminal.CONNECTOR, 6, 5, 2, 10, 10, 6)
    };

    public RailPostBlock(Properties properties) {
        super(properties);
        setTerminalCollection(horizontalNorthTerminals(this, TERMINALS, box(5, 0, 1, 11, 5, 7)));
    }

    /** The middle of the bottom of the post itself. */
    static Vec3 middle(BlockPos pos, Direction facing) {
        return Vec3.atBottomCenterOf(pos).add(Vec3.atLowerCornerOf(facing.getNormal()).scale(OUT));
    }

    @Override
    public boolean accepts(ItemStack wire) {
        return !ContactWire.isContactWire(wire.getItem()) && !wire.is(PowerGridCatenary.THIRD_RAIL);
    }

    /** Power Grid asks this for anything it knows as a wire, but a third rail is laid by its item. */
    @Override
    public InteractionResult onWire(BlockState state, UseOnContext context) {
        return context.getItemInHand().is(PowerGridCatenary.THIRD_RAIL) ? InteractionResult.PASS : super.onWire(state, context);
    }

    /** Trains must not get caught on it. */
    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        withBlockEntityDo(level, pos, be -> {
            if (be.isUnused())
                level.removeBlock(pos, false);
        });
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return PowerGridCatenary.THIRD_RAIL.toStack();
    }

    @Override
    public Class<RailPostBlockEntity> getBlockEntityClass() {
        return RailPostBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends RailPostBlockEntity> getBlockEntityType() {
        return PowerGridCatenary.RAIL_POST_BE.get();
    }
}
