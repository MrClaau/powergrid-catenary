package com.clau.catenary.support;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.menu.BarMenu;
import com.clau.catenary.menu.MenuSlot;
import com.simibubi.create.foundation.blockEntity.behaviour.BehaviourType;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.base.IElectric;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;
import org.patryk3211.powergrid.electricity.wire.HangingWireEntity;

import java.util.List;

public class CantileverBlockEntity extends ElectricBlockEntity {
    private static final BehaviourType<BarMenu> REACH_MENU = new BehaviourType<>("powergrid_catenary_cantilever_reach"),
            TURN_MENU = new BehaviourType<>("powergrid_catenary_cantilever_turn");

    /** How far the middle of a wire on it can be, where the wire entity is. */
    private static final double WIRE_REACH = 64;

    public CantileverBlockEntity(BlockPos pos, BlockState state) {
        super(PowerGridCatenary.CANTILEVER_BE.get(), pos, state);
        setLazyTickRate(40);
    }

    @Override
    public void initialize() {
        super.initialize();
        alignWires();
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        alignWires();
    }

    /**
     * Power Grid works out where a wire ends only when the wire loads. A client can get the wire before the chunk
     * with this arm, and then draws that end at the middle of the block instead of at the tip: far off when the arm
     * is long or turned. The wires are put back on the tip when the arm loads, and checked now and then.
     */
    private void alignWires() {
        if (level == null || isVirtual())
            return;
        Vec3 tip = IElectric.getTerminalPos(level, worldPosition, 0);
        // On a moving train the wire ends are kept elsewhere, and Power Grid follows them itself.
        if (dev.ryanhcode.sable.companion.SableCompanion.INSTANCE.getContaining(level, tip) != null)
            return;
        for (var wire : level.getEntitiesOfClass(HangingWireEntity.class, new AABB(worldPosition).inflate(WIRE_REACH, 24, WIRE_REACH))) {
            if (wire.terminalPos1 == null || wire.terminalPos2 == null)
                continue;
            boolean off = endsHere(wire.getEndpoint1()) && wire.terminalPos1.distanceToSqr(tip) > 1e-4
                    || endsHere(wire.getEndpoint2()) && wire.terminalPos2.distanceToSqr(tip) > 1e-4;
            if (!off)
                continue;
            if (level.isClientSide) {
                wire.grabEndpointPositions();
                wire.updateCurveParams();
            } else {
                wire.refreshTerminalPositions();
            }
        }
    }

    private boolean endsHere(Object end) {
        return end instanceof BlockWireEndpoint block && worldPosition.equals(block.getPos());
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        behaviours.add(new BarMenu("powergrid_catenary.menu.reach", this, REACH_MENU, 0, new MenuSlot(0, () -> 2), 5, 1,
                () -> CantileverBlock.reach(getBlockState()), steps -> change(CantileverBlock.withReach(getBlockState(), steps)), CantileverBlock::reachText));
        behaviours.add(new BarMenu("powergrid_catenary.menu.turn", this, TURN_MENU, 1, new MenuSlot(1, () -> 2), 2 * CantileverBlock.AHEAD, 1,
                () -> getBlockState().getValue(CantileverBlock.TURN), turn -> change(getBlockState().setValue(CantileverBlock.TURN, turn)), CantileverBlock::turnText));
    }

    /** The wires on it move along. */
    private void change(BlockState state) {
        level.setBlockAndUpdate(worldPosition, state);
        ((CantileverBlock) state.getBlock()).refreshConnectionEntities(level, worldPosition);
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(1);
    }
}
