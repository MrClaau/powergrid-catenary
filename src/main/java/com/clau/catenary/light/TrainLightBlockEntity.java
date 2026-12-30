package com.clau.catenary.light;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.link.LightControl;
import com.clau.catenary.link.PanelInput;
import com.clau.catenary.menu.BarMenu;
import com.clau.catenary.menu.ChoiceMenu;
import com.clau.catenary.menu.MenuSlot;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.behaviour.BehaviourType;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.base.ThermalBehaviour;
import org.patryk3211.powergrid.electricity.sim.SwitchedWire;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

public class TrainLightBlockEntity extends ElectricBlockEntity implements IHaveGoggleInformation {
    /** How long it stands twice the power it can endure, in ticks. */
    private static final double TOUGHNESS = 20;
    /** Set when LambDynamicLights is there to draw the beam of the headlights. */
    public static Consumer<TrainLightBlockEntity> beams = light -> {};

    private static final BehaviourType<ChoiceMenu<?>> SIGNAL_MENU = new BehaviourType<>("powergrid_catenary_light_signal");
    private static final BehaviourType<BarMenu> ANGLE_MENU = new BehaviourType<>("powergrid_catenary_light_angle");

    private SwitchedWire lamp;
    private LightBulb bulb = LightBulb.NONE;
    private double strain;
    private double voltage, shown;
    private int waited;
    private SignalMode mode = SignalMode.LIGHTS;
    private int signal;
    /** Whether there ever was a signal since the mode was set. */
    private boolean wired;
    /** The angle set by hand, in steps. */
    private int aim;
    private final PanelInput brightness = new PanelInput("PanelBrightness"), tilt = new PanelInput("PanelTilt");
    /** Belongs to {@link #beams}. */
    public Object beam;

    public TrainLightBlockEntity(BlockPos pos, BlockState state) {
        super(PowerGridCatenary.TRAIN_LIGHT_BE.get(), pos, state);
        setLazyTickRate(10);
        // Until something is loaded: placed from the item it is empty, set by a command it has the bulb of its state.
        bulb = state.getValue(TrainLightBlock.BULB);
    }

    public LightKind kind() {
        return ((TrainLightBlock) getBlockState().getBlock()).kind;
    }

    public LightColor color() {
        return getBlockState().getValue(TrainLightBlock.COLOR);
    }

    public int glow() {
        return getBlockState().getValue(TrainLightBlock.GLOW);
    }

    public LightBulb bulb() {
        return bulb;
    }

    private boolean lit() {
        return bulb == LightBulb.GOOD;
    }

    public double voltage() {
        return voltage;
    }

    /** Part of its voltage that the lamp gets, after the redstone. */
    private double dim() {
        // The circuit is first built before this class gets to set its fields.
        return mode == null ? 1 : brightness.isLinked() ? SignalMode.dim(brightness.value()) : mode.dim(signal, wired);
    }

    /** From 0 when it only just glows to 1, in a few steps so that the light need not be drawn anew all the time. */
    public float brightness() {
        double part = (voltage * dim() / kind().volts - LightKind.DIM) / (0.9 - LightKind.DIM);
        return Math.round(Math.clamp(part, 0, 1) * 8) / 8f;
    }

    public void setAim(int steps) {
        aim = steps;
        notifyUpdate();
    }

    public void setMode(SignalMode mode) {
        this.mode = mode;
        wired = signal > 0;
        updateLamp();
        notifyUpdate();
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        behaviours.add(new ChoiceMenu<>("powergrid_catenary.menu.redstone", this, SIGNAL_MENU, new MenuSlot(0, this::menus),
                () -> SignalMode.all(canTilt()), () -> mode, this::setMode).onClick(this::handBulb));
        var angle = new BarMenu("powergrid_catenary.menu.angle", this, ANGLE_MENU, 1, new MenuSlot(1, this::menus), HeadlightBlock.STEPS, 5,
                () -> aim, this::setAim, steps -> steps * HeadlightBlock.DEGREES + "°");
        behaviours.add(angle.onlyWhen(this::canTilt).onClick(this::handBulb));
    }

    /**
     * An empty hand takes the bulb out: a good one goes to the player, a burnt one is thrown away.
     * @return whether there was one
     */
    public boolean handBulb(net.minecraft.world.entity.player.Player player) {
        if (level.isClientSide || bulb == LightBulb.NONE)
            return bulb != LightBulb.NONE;
        LightBulb was = takeBulb();
        if (was == LightBulb.GOOD) {
            player.getInventory().placeItemBackInInventory(new net.minecraft.world.item.ItemStack(org.patryk3211.powergrid.collections.ModdedItems.LIGHT_BULB.get()));
            level.playSound(null, worldPosition, SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.BLOCKS, 1, 1);
        } else {
            level.playSound(null, worldPosition, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 0.4f, 1.8f);
        }
        return true;
    }

    private boolean canTilt() {
        return HeadlightBlock.canTilt(getBlockState());
    }

    private int menus() {
        return canTilt() ? 2 : 1;
    }

    /** From a panel of Loconautics, from 0 to 15. */
    public void command(LightControl control, int signal) {
        (control == LightControl.TILT ? tilt : brightness).report(level, signal);
    }

    /** In steps: a panel goes from straight ahead to the angle set by hand, or all the way down if there is none. */
    private int tilted() {
        if (tilt.isLinked())
            return Math.round((aim == 0 ? HeadlightBlock.STEPS : aim) * tilt.value() / 15f);
        return mode == SignalMode.LOWERS ? Math.round(aim * signal / 15f) : aim;
    }

    void updateSignal() {
        int now = level.getBestNeighborSignal(worldPosition);
        if (now == signal)
            return;
        signal = now;
        wired |= now > 0;
        updateLamp();
        notifyUpdate();
    }

    /** It is dimmed the way it is done nowadays, by switching it very fast: that takes no more power than it gives. */
    private void updateLamp() {
        if (lamp == null)
            return;
        double dim = dim();
        lamp.setState(false);
        if (dim > 0)
            lamp.setResistance(resistance(dim));
        lamp.setState(lit() && dim > 0);
    }

    private double resistance(double dim) {
        return kind().resistance() / (dim * dim);
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(2);
        lamp = builder.connectSwitch((float) resistance(dim() > 0 ? dim() : 1), builder.terminalNode(0), builder.terminalNode(1), lit() && dim() > 0);
    }

    @Override
    public void tick() {
        super.tick();
        if (level.isClientSide) {
            // A light of a scene of Ponder is not in the world, and throws no beam into it.
            if (!isVirtual())
                beams.accept(this);
            return;
        }
        if (brightness.update() | tilt.update()) {
            updateLamp();
            notifyUpdate();
        }
        boolean powered = lamp != null && lit() && lamp.getNetwork() != null;
        voltage = powered ? Math.abs(lamp.potentialDifference()) : 0;
        if (!Double.isFinite(voltage))
            voltage = 0;
        double dim = dim();
        strain(voltage * dim / (kind().volts * LightKind.ENDURES));
        int glow = lit() ? kind().glow(voltage * dim, glow()) : 0;
        // A single tick without current, as while a network is put together, is not worth a new light level.
        BlockState now = getBlockState(), next = now;
        if (glow == glow())
            waited = 0;
        else if (!lit() || dim == 0 || ++waited > 1)
            next = next.setValue(TrainLightBlock.GLOW, glow);
        if (canTilt())
            next = next.setValue(HeadlightBlock.TILT, tilted());
        // The state shows the bulb, for the model and for what drops; lights from older versions catch up here.
        next = next.setValue(TrainLightBlock.BULB, bulb);
        if (next != now)
            level.setBlock(worldPosition, next, Block.UPDATE_ALL);
    }

    private void strain(double part) {
        strain = Math.max(0, strain + part * part - 1);
        if (strain <= TOUGHNESS || !lit() || !ThermalBehaviour.shouldOverheat())
            return;
        bulb = LightBulb.BURNT;
        strain = 0;
        lamp.setState(false);
        showBulb();
        level.playSound(null, worldPosition, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 0.6f, 1.6f);
        if (level instanceof ServerLevel server) {
            var at = worldPosition.getCenter();
            server.sendParticles(ParticleTypes.SMOKE, at.x, at.y, at.z, 6, 0.1, 0.1, 0.1, 0.01);
        }
        notifyUpdate();
    }

    /** Puts a new bulb in, in place of a burnt one if there is one. */
    public void fitBulb() {
        setBulb(LightBulb.GOOD);
    }

    /** Takes out what is in the socket, and returns it. */
    public LightBulb takeBulb() {
        LightBulb was = bulb;
        setBulb(LightBulb.NONE);
        return was;
    }

    private void setBulb(LightBulb bulb) {
        this.bulb = bulb;
        strain = 0;
        updateLamp();
        showBulb();
        notifyUpdate();
    }

    private void showBulb() {
        BlockState state = getBlockState();
        if (!level.isClientSide && state.getValue(TrainLightBlock.BULB) != bulb)
            level.setBlock(worldPosition, state.setValue(TrainLightBlock.BULB, bulb).setValue(TrainLightBlock.GLOW, bulb == LightBulb.GOOD ? state.getValue(TrainLightBlock.GLOW) : 0), Block.UPDATE_ALL);
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        if (!level.isClientSide)
            updateSignal();
        if (!level.isClientSide && Math.abs(voltage - shown) > 0.05) {
            shown = voltage;
            sendData();
        }
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putString("Bulb", bulb.name());
        tag.putInt("Signal", signal);
        tag.putString("SignalMode", mode.name());
        tag.putBoolean("Wired", wired);
        tag.putInt("Aim", aim);
        brightness.write(tag);
        tilt.write(tag);
        if (clientPacket)
            tag.putDouble("Voltage", voltage);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        // Lights from before the bulb could be taken out always had one.
        bulb = tag.contains("Bulb") ? LightBulb.named(tag.getString("Bulb"), LightBulb.NONE) : tag.getBoolean("Burnt") ? LightBulb.BURNT : LightBulb.GOOD;
        signal = tag.getInt("Signal");
        mode = java.util.Arrays.stream(SignalMode.values()).filter(m -> m.name().equals(tag.getString("SignalMode"))).findAny().orElse(SignalMode.LIGHTS);
        wired = tag.getBoolean("Wired");
        aim = Math.clamp(tag.getInt("Aim"), 0, HeadlightBlock.STEPS);
        brightness.read(tag);
        tilt.read(tag);
        updateLamp();
        if (clientPacket)
            voltage = tag.getDouble("Voltage");
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(Component.translatable(
                getBlockState().getBlock().getDescriptionId() + "." + color().getSerializedName())));
        if (bulb == LightBulb.BURNT) {
            tooltip.add(line("burnt").withStyle(ChatFormatting.RED));
        } else if (bulb == LightBulb.NONE) {
            tooltip.add(line("no_bulb").withStyle(ChatFormatting.GOLD));
        } else {
            boolean high = voltage * dim() > kind().volts * LightKind.ENDURES;
            tooltip.add(line("voltage").withStyle(ChatFormatting.GRAY).append(Component.literal(
                            String.format(Locale.ROOT, " %.1f / %.0f V", voltage, kind().volts))
                    .withStyle(high ? ChatFormatting.RED : glow() == 2 ? ChatFormatting.GREEN : ChatFormatting.GOLD)));
            tooltip.add(line("power").withStyle(ChatFormatting.GRAY).append(Component.literal(
                    String.format(Locale.ROOT, " %.1f W", Math.pow(voltage * dim(), 2) / kind().resistance())).withStyle(ChatFormatting.AQUA)));
        }
        if (HeadlightBlock.canTilt(getBlockState()))
            tooltip.add(Component.literal("     ").append(Component.translatable("powergrid_catenary.light.angle",
                    Math.round(HeadlightBlock.degrees(getBlockState())))).withStyle(ChatFormatting.GRAY));
        if (brightness.isLinked())
            tooltip.add(line("panel_brightness").append(" " + brightness.value() + " / 15").withStyle(ChatFormatting.GOLD));
        if (tilt.isLinked())
            tooltip.add(line("panel_tilt").append(" " + tilt.value() + " / 15").withStyle(ChatFormatting.GOLD));
        // A panel comes before redstone.
        if (!(mode == SignalMode.LOWERS ? tilt : brightness).isLinked())
            tooltip.add(Component.literal("     ").append(Component.translatable(mode.key())).append(" (" + signal + ")").withStyle(ChatFormatting.DARK_GRAY));
        return true;
    }

    private static MutableComponent line(String key) {
        return Component.literal("     ").append(Component.translatable("powergrid_catenary.light." + key));
    }
}
