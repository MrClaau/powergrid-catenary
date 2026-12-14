package com.clau.catenary.jumper;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.contact.Frame;
import com.clau.catenary.contact.SlidingContact;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import dev.ryanhcode.sable.companion.SableCompanion;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;

import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/** Finds the socket of the next carriage by itself, and joins positive to positive and negative to negative. */
public class JumperBlockEntity extends ElectricBlockEntity implements IHaveGoggleInformation {
    /** Between the two sockets, in blocks. In a bend they get a little further apart than where they were plugged in. */
    public static final double REACH = 3, STRETCH = 4;
    /** From the middle of the block to the front of the socket. */
    public static final double SOCKET = -2 / 16.0;
    /** Of each of the two conductors, sockets included. */
    public static final float RESISTANCE = 0.002f;
    private static final int PACE = 5;
    private static final boolean SABLE = ModList.get().isLoaded("sable");
    private static final Map<Level, Set<JumperBlockEntity>> LOADED = new WeakHashMap<>();

    private final SlidingContact plus, minus;
    /** The other end. On the server both ends always know each other. */
    @Nullable
    private BlockPos partner;
    private double voltage, current;

    public JumperBlockEntity(BlockPos pos, BlockState state) {
        super(PowerGridCatenary.JUMPER_BE.get(), pos, state);
        plus = new SlidingContact(pos, 0);
        minus = new SlidingContact(pos, 1);
        setLazyTickRate(10);
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(2);
    }

    @Nullable
    public BlockPos partner() {
        return partner;
    }

    /** What flows from this carriage to the next one through the positive conductor. */
    public double current() {
        if (partner == null)
            return 0;
        // The contact counts what comes in. Only one end has the conductors.
        return isOwner() ? -plus.current() : other() == null ? 0 : other().plus.current();
    }

    private boolean isOwner() {
        return partner != null && worldPosition.compareTo(partner) < 0;
    }

    @Nullable
    private JumperBlockEntity other() {
        return partner != null && level.isLoaded(partner) && level.getBlockEntity(partner) instanceof JumperBlockEntity other ? other : null;
    }

    private Frame frame() {
        return Frame.of(level, worldPosition, getBlockState().getValue(HorizontalElectricBlock.HORIZONTAL_FACING));
    }

    private static Vec3 socket(Frame frame) {
        return frame.at(SOCKET, 0.5, 0);
    }

    @Override
    public void tick() {
        super.tick();
        if (level.isClientSide)
            return;
        LOADED.computeIfAbsent(level, l -> Collections.newSetFromMap(new WeakHashMap<>())).add(this);
        if (SABLE && Math.floorMod(level.getGameTime() + worldPosition.getX(), PACE) == 0)
            look();
        if (isOwner()) {
            plus.connect(level, new BlockWireEndpoint(partner, 0), RESISTANCE, null, 0);
            minus.connect(level, new BlockWireEndpoint(partner, 1), RESISTANCE, null, 0);
        }
    }

    private void look() {
        Frame here = frame();
        if (partner != null) {
            var other = other();
            if (other != null && worldPosition.equals(other.partner) && reaches(here, other, STRETCH))
                return;
            unplug();
        }
        JumperBlockEntity nearest = null;
        double distance = Double.MAX_VALUE;
        for (var other : LOADED.get(level)) {
            if (other == this || other.partner != null || other.isRemoved() || !reaches(here, other, REACH))
                continue;
            double far = socket(here).distanceToSqr(socket(other.frame()));
            if (far < distance) {
                distance = far;
                nearest = other;
            }
        }
        if (nearest != null) {
            plug(nearest.worldPosition);
            nearest.plug(worldPosition);
            sound(SoundEvents.COPPER_TRAPDOOR_CLOSE);
        }
    }

    private boolean reaches(Frame here, JumperBlockEntity other, double reach) {
        var carriage = SableCompanion.INSTANCE.getContaining(this);
        var next = SableCompanion.INSTANCE.getContaining(other);
        if (carriage == null || next == null || carriage == next)
            return false;
        Frame there = other.frame();
        Vec3 between = socket(there).subtract(socket(here));
        // They look at each other, and neither is behind the other.
        return between.lengthSqr() <= reach * reach && here.forward().dot(there.forward()) < -0.3
                && between.dot(here.forward()) > 0 && between.dot(there.forward()) < 0
                && Couplings.joined(carriage, next);
    }

    private void plug(BlockPos other) {
        partner = other;
        sendData();
    }

    private void unplug() {
        if (partner == null)
            return;
        var other = other();
        partner = null;
        plus.disconnect(level);
        minus.disconnect(level);
        voltage = current = 0;
        if (!isRemoved())
            sendData();
        if (other != null && worldPosition.equals(other.partner)) {
            other.unplug();
            other.sound(SoundEvents.COPPER_TRAPDOOR_OPEN);
        }
    }

    private void sound(net.minecraft.sounds.SoundEvent sound) {
        Vec3 at = frame().base();
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.BLOCKS, 0.7f, 0.8f);
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        if (level.isClientSide)
            return;
        var a = electricBehaviour.getTerminal(0);
        var b = electricBehaviour.getTerminal(1);
        double volts = a == null || b == null ? 0 : a.getVoltage() - b.getVoltage(), amps = current();
        if (Math.abs(volts - voltage) > 0.05 || Math.abs(amps - current) > 0.005) {
            voltage = volts;
            current = amps;
            sendData();
        }
    }

    /** Called both when the block goes away and when its chunk unloads. */
    @Override
    public void invalidate() {
        super.invalidate();
        if (level != null && !level.isClientSide) {
            LOADED.getOrDefault(level, new HashSet<>()).remove(this);
            unplug();
        }
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        // It is not saved: after loading, it plugs itself in again as soon as the couplers hold.
        if (!clientPacket)
            return;
        if (partner != null)
            tag.putLong("Partner", partner.asLong());
        tag.putDouble("Voltage", voltage);
        tag.putDouble("Current", current);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (!clientPacket)
            return;
        partner = tag.contains("Partner") ? BlockPos.of(tag.getLong("Partner")) : null;
        voltage = tag.getDouble("Voltage");
        current = tag.getDouble("Current");
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(getBlockState().getBlock().getName()));
        tooltip.add(Component.literal("     ").append(Component.translatable("powergrid_catenary.jumper." + (partner != null ? "plugged" : "loose"))
                .withStyle(partner != null ? ChatFormatting.GREEN : ChatFormatting.GRAY)));
        tooltip.add(value("voltage", voltage, "V"));
        if (partner != null)
            tooltip.add(value("current", Math.abs(current), "A"));
        return true;
    }

    private static Component value(String key, double value, String unit) {
        return Component.literal("     ").append(Component.translatable("powergrid_catenary." + key).withStyle(ChatFormatting.GRAY))
                .append(Component.literal(String.format(Locale.ROOT, " %.1f %s", value, unit)).withStyle(ChatFormatting.AQUA));
    }
}
