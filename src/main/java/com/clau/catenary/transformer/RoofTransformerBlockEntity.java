package com.clau.catenary.transformer;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.contact.Metered;
import com.clau.catenary.contact.Readout;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.ThermalBehaviour;
import org.patryk3211.powergrid.electricity.transformer.TransformerBlockEntity;
import org.patryk3211.powergrid.electricity.transformer.TransformerCoilParameters;

import java.util.List;
import java.util.Locale;

public class RoofTransformerBlockEntity extends TransformerBlockEntity implements Metered {
    /** Resistance per turn squared. Power Grid's cores have 1.5 and 10: the more, the less the transformer draws on its own. */
    private static final double CORE = 50;
    /** The rest of the coupling acts as the resistance of the windings. Power Grid works it out from floats, so it cannot be much closer to 1. */
    private static final double COUPLING = 1 - 2e-6;
    /** The one of three blocks has three times the metal, and fans. */
    private static final float MASS = 10, MAX_LOSS = 300, LONG = 3;
    /** Volts from which the fans turn, and ticks they go on without them: the pantograph may bounce. */
    private static final double LIVE = 1;
    private static final int LINGER = 40;
    /** Degrees at which it blows up, and from which the goggles warn. */
    public static final float BURNS_AT = 175, HOT = 120;
    private static final int MOTOR_SIDE = 2;

    /** What leaves the transformer on the side of the low insulators. */
    private final Readout readout = new Readout();
    private float temperature;

    private double primaryVoltage, secondaryVoltage, loss;
    private long liveUntil;

    public RoofTransformerBlockEntity(BlockPos pos, BlockState state) {
        super(PowerGridCatenary.ROOF_TRANSFORMER_BE.get(), pos, state);
        setLazyTickRate(5);
    }

    @Override
    public double coreAl() {
        return CORE;
    }

    @Override
    public double couplingFactor() {
        return COUPLING;
    }

    @Nullable
    @Override
    public ThermalBehaviour specifyThermalBehaviour() {
        float size = getBlockState().getValue(RoofTransformerBlock.PART) == RoofPart.SINGLE ? 1 : LONG;
        return ThermalBehaviour.forMaxPower(this, MASS * size, MAX_LOSS * size, BURNS_AT);
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        if (level.isClientSide)
            return;
        double first = voltage(primaryCoil), second = voltage(secondaryCoil);
        long time = level.getGameTime();
        if (Math.max(first, second) > LIVE)
            liveUntil = time + LINGER;
        boolean spinning = time < liveUntil;
        if (getBlockState().getValue(RoofTransformerBlock.SPINNING) != spinning)
            RoofTransformerBlock.spin(level, worldPosition, getBlockState(), spinning);
        double drawn = 0, current = 0;
        if (hasPrimary() && hasSecondary() && primaryStray != null && mutualInductance != null) {
            double through = primaryStray.current(), idle = mutualInductance.current();
            // Both windings lose the same.
            drawn = 2 * through * through * primaryStray.getResistance() + idle * idle * mutualInductance.getResistance();
            // The current is known in the winding with fewer turns. The other one gets its share of what does not magnetize the core.
            var out = outgoing();
            int turns = out.getTurns(), other = (out == primaryCoil ? secondaryCoil : primaryCoil).getTurns();
            boolean fewer = turns == other ? out == primaryCoil : turns < other;
            current = fewer ? through : (through - idle) * other / turns;
        }
        boolean changed = readout.set(hasPrimary() && hasSecondary(), outgoing() == primaryCoil ? first : second, current);
        float now = thermalBehaviour == null ? 0 : thermalBehaviour.getTemperature();
        // It is far below absolute zero until its first tick.
        if (now > -273 && Math.abs(now - temperature) >= 0.5) {
            temperature = now;
            changed = true;
        }
        if (changed || differs(first, primaryVoltage) || differs(second, secondaryVoltage) || differs(drawn, loss)) {
            primaryVoltage = first;
            secondaryVoltage = second;
            loss = drawn;
            sendData();
        }
    }

    /** The winding on the low insulators, or the second one if they are not wound the usual way. */
    private TransformerCoilParameters outgoing() {
        return hasPrimary() && primaryCoil.getTerminal1() >= MOTOR_SIDE && primaryCoil.getTerminal2() >= MOTOR_SIDE ? primaryCoil : secondaryCoil;
    }

    @Override
    public Readout readout() {
        return readout;
    }

    public String temperatureText() {
        return String.format(Locale.ROOT, "%.0f °C", temperature);
    }

    /** A full needle is when it burns. */
    public float temperatureFraction() {
        return temperature / BURNS_AT;
    }

    private static boolean differs(double a, double b) {
        return Math.abs(a - b) > Math.max(0.05, Math.abs(b) * 0.01);
    }

    private double voltage(TransformerCoilParameters coil) {
        if (coil == null || !coil.isDefined())
            return 0;
        var a = electricBehaviour.getTerminal(coil.getTerminal1());
        var b = electricBehaviour.getTerminal(coil.getTerminal2());
        return a == null || b == null ? 0 : Math.abs(a.getVoltage() - b.getVoltage());
    }

    public double primaryVoltage() {
        return primaryVoltage;
    }

    public double secondaryVoltage() {
        return secondaryVoltage;
    }

    /** What it turns into heat, in watts. */
    public double loss() {
        return loss;
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        readout.writeScales(tag);
        if (clientPacket) {
            tag.putDouble("PrimaryVoltage", primaryVoltage);
            tag.putDouble("SecondaryVoltage", secondaryVoltage);
            tag.putDouble("Loss", loss);
            tag.putFloat("Heat", temperature);
            readout.write(tag);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        readout.readScales(tag);
        if (clientPacket) {
            primaryVoltage = tag.getDouble("PrimaryVoltage");
            secondaryVoltage = tag.getDouble("SecondaryVoltage");
            loss = tag.getDouble("Loss");
            temperature = tag.getFloat("Heat");
            readout.read(tag);
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(getBlockState().getBlock().getName()));
        coil(tooltip, "primary", primaryCoil, primaryVoltage);
        coil(tooltip, "secondary", secondaryCoil, secondaryVoltage);
        if (hasPrimary() && hasSecondary())
            tooltip.add(Component.literal("     ").append(Component.translatable("powergrid_catenary.transformer.loss").withStyle(ChatFormatting.GRAY))
                    .append(Component.literal(String.format(Locale.ROOT, " %.1f W", loss)).withStyle(ChatFormatting.GOLD)));
        if (thermalBehaviour != null)
            tooltip.add(Component.literal("     ").append(Component.translatable("powergrid_catenary.transformer.temperature").withStyle(ChatFormatting.GRAY))
                    .append(Component.literal(" " + temperatureText()).withStyle(temperature >= HOT ? ChatFormatting.RED : ChatFormatting.GREEN)));
        super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        return true;
    }

    private static void coil(List<Component> tooltip, String name, TransformerCoilParameters coil, double voltage) {
        var line = Component.literal("     ").append(Component.translatable("powergrid_catenary.transformer." + name).withStyle(ChatFormatting.GRAY)).append(" ");
        if (coil != null && coil.isDefined())
            line.append(Component.translatable("powergrid_catenary.transformer.coil", coil.getTurns(), String.format(Locale.ROOT, "%.1f V", voltage))
                    .withStyle(ChatFormatting.AQUA));
        else
            line.append(Component.translatable("powergrid_catenary.transformer.unwound").withStyle(ChatFormatting.RED));
        tooltip.add(line);
    }
}
