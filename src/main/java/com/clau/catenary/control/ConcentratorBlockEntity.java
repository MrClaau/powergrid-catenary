package com.clau.catenary.control;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.interlocking.CabinetBlock;
import com.clau.catenary.interlocking.CabinetBlockEntity;
import com.clau.catenary.radio.TrackAntennaBlockEntity;
import com.clau.catenary.signal.LineSignalBlockEntity;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** See {@link ConcentratorBlock}. It joins its nine terminals and tells, through the goggles, what hangs from them. */
public class ConcentratorBlockEntity extends ElectricBlockEntity implements ControlNode, IHaveGoggleInformation {
    /** What is on its network: signals, other blocks, antennas by the track, and whether a signal manager is. */
    private int signals, others, antennas, sent = -1;
    private boolean managed;

    public ConcentratorBlockEntity(BlockPos pos, BlockState state) {
        super(PowerGridCatenary.CONCENTRATOR_BE.get(), pos, state);
        setLazyTickRate(10);
    }

    /** Terminals and nothing between them: no current goes through it. */
    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(1 + ConcentratorBlock.INPUTS);
    }

    @Override
    public void initialize() {
        super.initialize();
        ControlNetworks.join(this);
    }

    @Override
    public void invalidate() {
        super.invalidate();
        ControlNetworks.leave(this);
    }

    @Override
    public int[] controlTerminals() {
        return ConcentratorBlock.CONTROL;
    }

    /** Every terminal at its sides is the one on top. */
    @Override
    public List<ControlNetworks.Port> bridges(int terminal) {
        return terminal == ConcentratorBlock.TRUNK ? List.of() : List.of(new ControlNetworks.Port(worldPosition, ConcentratorBlock.TRUNK));
    }

    @Override
    public void emit(int terminal, int[] channels) {
    }

    @Override
    public void receive(int terminal, int[] channels, int members) {
    }

    public int signals() {
        return signals;
    }

    public boolean managed() {
        return managed;
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        if (level.isClientSide)
            return;
        Set<BlockPos> seen = new HashSet<>();
        int signals = 0, others = 0, antennas = 0;
        boolean managed = false;
        for (var joined : ControlNetworks.joined(level, worldPosition, ConcentratorBlock.TRUNK)) {
            BlockEntity block = joined.block();
            if (block instanceof CabinetBlockEntity && joined.terminal() == CabinetBlock.SIGNALS)
                managed = true;
            if (block instanceof ConcentratorBlockEntity || !seen.add(block.getBlockPos()))
                continue;
            if (block instanceof LineSignalBlockEntity)
                signals++;
            else if (block instanceof TrackAntennaBlockEntity)
                antennas++;
            else if (!(block instanceof CabinetBlockEntity))
                others++;
        }
        this.signals = signals;
        this.others = others;
        this.antennas = antennas;
        this.managed = managed;
        int state = signals | others << 8 | antennas << 16 | (managed ? 1 << 24 : 0);
        if (state != sent) {
            sent = state;
            sendData();
        }
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (clientPacket) {
            tag.putInt("Signals", signals);
            tag.putInt("Others", others);
            tag.putInt("Antennas", antennas);
            tag.putBoolean("Managed", managed);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (clientPacket) {
            signals = tag.getInt("Signals");
            others = tag.getInt("Others");
            antennas = tag.getInt("Antennas");
            managed = tag.getBoolean("Managed");
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(line("joins", signals, others).withStyle(signals + others > 0 ? ChatFormatting.GRAY : ChatFormatting.DARK_GRAY));
        if (antennas > 0)
            tooltip.add(line("antennas", antennas).withStyle(ChatFormatting.GRAY));
        tooltip.add(line(managed ? "managed" : "no_manager").withStyle(managed ? ChatFormatting.GREEN : ChatFormatting.GOLD));
        return true;
    }

    private static net.minecraft.network.chat.MutableComponent line(String key, Object... args) {
        return Component.literal("     ").append(Component.translatable("powergrid_catenary.concentrator." + key, args));
    }
}
