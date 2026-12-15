package com.clau.catenary.contact;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.text.DecimalFormat;
import java.util.List;
import java.util.Locale;

/** Voltage and current shown through the Engineer's Goggles and on Loconautics gauges. */
public class Readout {
    private boolean connected;
    private double voltage;
    private double current;
    private final Scale volts = new Scale("Voltage", 10, 50, 100, 150, 200, 250, 300, 400, 500, 750, 1000, 1500, 2000, 3000, 5000);
    private final Scale amperes = new Scale("Current", 1, 1, 2, 3, 5, 10, 15, 20, 30, 50, 100, 200, 500);
    private final Scale watts = new Scale("Power", 10, 100, 200, 500, 1000, 2000, 3000, 5000, 10000, 20000, 50000, 100000, 200000);

    /** @return true if the change is big enough to tell the clients about */
    public boolean set(boolean connected, double voltage, double current) {
        if (!connected)
            voltage = current = 0;
        boolean changed = connected != this.connected || differs(voltage, this.voltage) || differs(current, this.current);
        if (changed) {
            this.connected = connected;
            this.voltage = voltage;
            this.current = current;
        }
        changed |= volts.measure(Math.abs(this.voltage));
        changed |= amperes.measure(Math.abs(this.current));
        changed |= watts.measure(power());
        return changed;
    }

    private static boolean differs(double a, double b) {
        return Math.abs(a - b) > Math.max(0.05, Math.abs(b) * 0.01);
    }

    public boolean connected() {
        return connected;
    }

    public double current() {
        return current;
    }

    public double power() {
        return Math.abs(voltage * current);
    }

    public String voltageText() {
        return text(Math.abs(voltage), "V");
    }

    public String currentText() {
        return text(Math.abs(current), "A");
    }

    public String powerText() {
        return power() < 1000 ? text(power(), "W") : text(power() / 1000, "kW");
    }

    public float voltageFraction() {
        return volts.fraction(Math.abs(voltage));
    }

    public float currentFraction() {
        return amperes.fraction(Math.abs(current));
    }

    public float powerFraction() {
        return watts.fraction(power());
    }

    private static String text(double value, String unit) {
        return String.format(Locale.ROOT, "%.1f %s", value, unit);
    }

    public void write(CompoundTag tag) {
        tag.putBoolean("Connected", connected);
        tag.putDouble("Voltage", voltage);
        tag.putDouble("Current", current);
    }

    public void read(CompoundTag tag) {
        connected = tag.getBoolean("Connected");
        voltage = tag.getDouble("Voltage");
        current = tag.getDouble("Current");
    }

    public void writeScales(CompoundTag tag) {
        volts.write(tag);
        amperes.write(tag);
        watts.write(tag);
    }

    public void readScales(CompoundTag tag) {
        volts.read(tag);
        amperes.read(tag);
        watts.read(tag);
    }

    /** By the name Loconautics saves the metric of a gauge under. */
    @Nullable
    public Scale scaleOf(String metric) {
        return switch (metric) {
            case "catenary_voltage", "transformer_voltage" -> volts;
            case "catenary_current", "transformer_current" -> amperes;
            case "catenary_power", "transformer_power" -> watts;
            default -> null;
        };
    }

    /** Takes one of the maximums of the scale, 0 being the automatic one, and tells which it is now. */
    public Component adjust(Scale scale, int choice) {
        scale.choose(choice, scale == volts ? Math.abs(voltage) : scale == amperes ? Math.abs(current) : power());
        return Component.translatable("powergrid_catenary.gauge." + (scale.isAutomatic() ? "automatic" : "maximum"), label(scale, scale.full()));
    }

    public String label(Scale scale, double value) {
        return DecimalFormat.getInstance().format(value) + " " + (scale == volts ? "V" : scale == amperes ? "A" : "W");
    }

    public void addTo(List<Component> tooltip, Component title) {
        tooltip.add(Component.literal("    ").append(title));
        tooltip.add(Component.literal("     ").append(Component.translatable(
                        "powergrid_catenary.contact." + (connected ? "yes" : "no"))
                .withStyle(connected ? ChatFormatting.GREEN : ChatFormatting.RED)));
        if (connected) {
            tooltip.add(line("powergrid_catenary.voltage", text(voltage, "V"), ChatFormatting.AQUA));
            tooltip.add(line("powergrid_catenary.current", currentText(), ChatFormatting.GOLD));
        }
    }

    private static Component line(String key, String value, ChatFormatting colour) {
        return Component.literal("     ").append(Component.translatable(key).withStyle(ChatFormatting.GRAY))
                .append(Component.literal(" " + value).withStyle(colour));
    }
}
