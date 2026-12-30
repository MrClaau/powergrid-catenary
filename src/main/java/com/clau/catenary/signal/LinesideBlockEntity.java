package com.clau.catenary.signal;

import com.clau.catenary.control.ControlNetworks;
import com.clau.catenary.control.ControlNode;
import com.clau.catenary.menu.BarMenu;
import com.clau.catenary.menu.MenuSlot;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.behaviour.BehaviourType;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.sim.SwitchedWire;

import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/**
 * Something by the track that runs on {@link #VOLTS} between its first two terminals and talks over control cables:
 * a load that works from {@link #WORKS} of its voltage, and stops a bit below, so that it does not flicker on the edge.
 */
public abstract class LinesideBlockEntity extends ElectricBlockEntity implements ControlNode, IHaveGoggleInformation {
    /** As the lineside supply of many railways: 110 to 120 V. */
    public static final float VOLTS = 120;
    static final double WORKS = 0.7, STOPS = 0.6, ENDURES = 1.4;

    private SwitchedWire load;
    private double voltage, shown;
    private boolean powered;

    protected LinesideBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        setLazyTickRate(10);
    }

    /** What it takes at its rated voltage. A constant: the circuit is built before the fields of the class are set. */
    protected abstract float watts();

    /** How many terminals it has, the two of the supply first. */
    protected abstract int terminals();

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(terminals());
        load = builder.connectSwitch(VOLTS * VOLTS / watts(), builder.terminalNode(0), builder.terminalNode(1), true);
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
        com.clau.catenary.control.WiredLink.gone(this);
    }

    public boolean powered() {
        return powered;
    }

    public double voltage() {
        return voltage;
    }

    @Override
    public void tick() {
        super.tick();
        if (level.isClientSide)
            return;
        voltage = load != null && load.getNetwork() != null ? Math.abs(load.potentialDifference()) : 0;
        if (!Double.isFinite(voltage))
            voltage = 0;
        boolean was = powered;
        powered = voltage >= VOLTS * (powered ? STOPS : WORKS);
        if (was != powered)
            notifyUpdate();
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        if (!level.isClientSide && Math.abs(voltage - shown) > 0.5) {
            shown = voltage;
            sendData();
        }
    }

    /** A number of a channel, shown from 1, in a box on the block. */
    protected BarMenu channelMenu(String label, BehaviourType<BarMenu> type, int id, MenuSlot slot, IntSupplier getter, IntConsumer setter) {
        return new BarMenu(label, this, type, id, slot, ControlNetworks.CHANNELS - 1, 4, getter, value -> {
            setter.accept(value);
            notifyUpdate();
        }, value -> String.valueOf(value + 1));
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (clientPacket) {
            tag.putDouble("Voltage", voltage);
            tag.putBoolean("Powered", powered);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (clientPacket) {
            voltage = tag.getDouble("Voltage");
            powered = tag.getBoolean("Powered");
        }
    }

    /** The supply, for the goggles. */
    protected void supplyTooltip(List<Component> tooltip) {
        tooltip.add(line("voltage").withStyle(ChatFormatting.GRAY).append(Component.literal(
                        String.format(Locale.ROOT, " %.1f / %.0f V", voltage, VOLTS))
                .withStyle(voltage > VOLTS * ENDURES ? ChatFormatting.RED : powered ? ChatFormatting.GREEN : ChatFormatting.GOLD)));
        if (!powered)
            tooltip.add(line("no_power").withStyle(ChatFormatting.RED));
    }

    protected static MutableComponent line(String key, Object... args) {
        return Component.literal("     ").append(Component.translatable("powergrid_catenary.signal." + key, args));
    }
}
