package com.clau.catenary.interlocking;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.signal.LinesideBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/** See {@link ControlDeskBlock}. What it shows is worked out by {@link TrackPlan} while someone looks at it. */
public class ControlDeskBlockEntity extends LinesideBlockEntity {
    private static final int LONGEST = 16;

    public ControlDeskBlockEntity(BlockPos pos, BlockState state) {
        super(PowerGridCatenary.CONTROL_DESK_BE.get(), pos, state);
    }

    /** The desks that make one long desk with this one, from left to right as one looks at them. */
    private List<ControlDeskBlockEntity> desks() {
        List<ControlDeskBlockEntity> row = new ArrayList<>(List.of(this));
        if (level == null)
            return row;
        for (boolean left : new boolean[]{true, false}) {
            Direction way = left ? ControlDeskBlock.left(getBlockState()) : ControlDeskBlock.left(getBlockState()).getOpposite();
            ControlDeskBlockEntity at = this;
            while (row.size() < LONGEST && at.getBlockState().getValue(left ? ControlDeskBlock.LEFT : ControlDeskBlock.RIGHT)
                    && level.isLoaded(at.worldPosition.relative(way)) && level.getBlockEntity(at.worldPosition.relative(way)) instanceof ControlDeskBlockEntity next) {
                row.add(left ? 0 : row.size(), next);
                at = next;
            }
        }
        return row;
    }

    /** How many desks long it is. */
    public int row() {
        return desks().size();
    }

    /** One of a long desk that has its supply is enough for all of it. */
    @Override
    public boolean powered() {
        return super.powered() || desks().stream().anyMatch(ControlDeskBlockEntity::supplied);
    }

    private boolean supplied() {
        return super.powered();
    }

    @Override
    protected float watts() {
        return 60;
    }

    @Override
    protected int terminals() {
        return 3;
    }

    /** Nothing goes over its cable: it only tells which signal managers are joined to it. */
    @Override
    public int[] controlTerminals() {
        return ControlDeskBlock.CONTROL;
    }

    /**
     * The signal managers joined to any desk of the long one it is of, by a control cable of this mod to their desk
     * terminal or over a wired network of CC:Tweaked.
     */
    public List<CabinetBlockEntity> managers() {
        List<CabinetBlockEntity> found = new ArrayList<>();
        for (ControlDeskBlockEntity desk : desks()) {
            for (var joined : com.clau.catenary.control.ControlNetworks.joined(level, desk.worldPosition, ControlDeskBlock.CONTROL[0]))
                if (joined.block() instanceof CabinetBlockEntity manager && joined.terminal() == CabinetBlock.DESK && !found.contains(manager))
                    found.add(manager);
            for (var seen : com.clau.catenary.control.WiredLink.seen(desk))
                if (seen instanceof CabinetBlockEntity manager && !found.contains(manager))
                    found.add(manager);
        }
        found.sort(java.util.Comparator.<CabinetBlockEntity>comparingInt(c -> c.getBlockPos().getX()).thenComparingInt(c -> c.getBlockPos().getZ()));
        return found;
    }

    @Override
    public void emit(int terminal, int[] channels) {
    }

    @Override
    public void receive(int terminal, int[] channels, int members) {
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        if (supplied() || !powered())
            supplyTooltip(tooltip);
        else
            tooltip.add(Component.literal("     ").append(Component.translatable("powergrid_catenary.control_desk.shared")).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal("     ").append(Component.translatable("powergrid_catenary.cabinet.open")).withStyle(ChatFormatting.DARK_GRAY));
        return true;
    }
}
