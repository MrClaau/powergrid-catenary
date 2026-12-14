package com.clau.catenary.support;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.menu.BarMenu;
import com.clau.catenary.menu.MenuSlot;
import com.simibubi.create.foundation.blockEntity.behaviour.BehaviourType;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;

import java.util.List;

public class CantileverBlockEntity extends ElectricBlockEntity {
    private static final BehaviourType<BarMenu> REACH_MENU = new BehaviourType<>("powergrid_catenary_cantilever_reach"),
            TURN_MENU = new BehaviourType<>("powergrid_catenary_cantilever_turn");

    public CantileverBlockEntity(BlockPos pos, BlockState state) {
        super(PowerGridCatenary.CANTILEVER_BE.get(), pos, state);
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
