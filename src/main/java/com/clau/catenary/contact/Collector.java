package com.clau.catenary.contact;

import com.clau.catenary.link.PanelInput;
import com.clau.catenary.menu.ChoiceMenu;
import com.clau.catenary.menu.MenuSlot;
import com.clau.catenary.rail.RailContactBlockEntity;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.behaviour.BehaviourType;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;

import java.util.List;

/** What a pantograph and the shoe for a third rail have in common: something that is put against a conductor, or taken off it. */
public abstract class Collector extends ElectricBlockEntity implements IHaveGoggleInformation, Metered {
    private static final double CONTACT_RESISTANCE = 0.02;
    /** Current that draws an arc when it is interrupted, in amperes. */
    private static final double ARC_CURRENT = 1;
    /** Below this it does not spark at all, and it never sparks on more than this share of ticks. */
    private static final double SPARK_CURRENT = 0.5, MAX_SPARK_CHANCE = 0.3;
    private static final BehaviourType<ChoiceMenu<?>> SIGNAL_MENU = new BehaviourType<>("powergrid_catenary_pantograph_signal");

    private final SlidingContact contact;
    private final Readout readout = new Readout();
    /** For its texts. */
    private final String name;

    private boolean raised = true;
    private boolean powered;
    /** Whether redstone raises it instead of lowering it. */
    private boolean inverted;
    private final PanelInput panel = new PanelInput("Panel");
    /** Whether a button on a panel is held down. */
    private boolean pressed;

    protected Collector(BlockEntityType<?> type, BlockPos pos, BlockState state, String name) {
        super(type, pos, state);
        this.name = "powergrid_catenary." + name + ".";
        contact = new SlidingContact(pos, 0);
        setLazyTickRate(5);
    }

    /** Moves the part that touches the conductor. It runs on both sides, so it needs no packets to follow it. */
    protected abstract void move();

    /** Where sparks come from. */
    protected abstract Vec3 tip();

    /** What a redstone signal can do: first take it off the conductor, then put it against it. */
    protected abstract List<? extends INamedIconOptions> signals();

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(1);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        behaviours.add(new ChoiceMenu<INamedIconOptions>("powergrid_catenary.menu.redstone", this, SIGNAL_MENU, new MenuSlot(0, () -> 1),
                () -> List.copyOf(signals()), () -> signals().get(inverted ? 1 : 0),
                chosen -> setInverted(chosen == signals().get(1))).onClick(this::toggle));
    }

    public void toggle(Player player) {
        if (panel.isLinked()) {
            player.displayClientMessage(Component.translatable(name + "panel"), true);
            return;
        }
        raised = !raised;
        player.displayClientMessage(Component.translatable(name + (isUp() ? "raised" : raised ? "held" : "lowered")), true);
        notifyUpdate();
    }

    /** From here on the signal alone decides, whatever was done by hand before. */
    public void setInverted(boolean inverted) {
        this.inverted = inverted;
        raised = true;
        notifyUpdate();
    }

    /** From a panel of Loconautics. A switch or a lever says where it has to be, a button moves it each time it is pressed. */
    public void command(int signal, boolean button) {
        if (!button) {
            panel.report(level, signal);
            return;
        }
        if (signal > 0 && !pressed && !panel.isLinked()) {
            raised = !raised;
            notifyUpdate();
        }
        pressed = signal > 0;
    }

    /** Whether it is meant to be against the conductor. */
    public boolean isUp() {
        return panel.isLinked() ? panel.value() > 0 : raised && powered == inverted;
    }

    public boolean isConnected() {
        return contact.isConnected();
    }

    public double current() {
        return contact.current();
    }

    /** Between the conductor and the rails. */
    public double voltage() {
        var node = electricBehaviour.getTerminal(0);
        return node == null ? 0 : node.getVoltage() - RailContactBlockEntity.railVoltage(level, frame().base());
    }

    /** Kept up to date on the client as well, a few times a second. */
    @Override
    public Readout readout() {
        return readout;
    }

    protected Frame frame() {
        return Frame.of(level, worldPosition, getBlockState().getValue(HorizontalElectricBlock.HORIZONTAL_FACING));
    }

    @Override
    public void tick() {
        super.tick();
        if (!level.isClientSide && panel.update()) {
            // When the switch is taken off, it stays where it was.
            if (panel.isLinked())
                raised = panel.value() > 0;
            notifyUpdate();
        }
        move();
        if (!level.isClientSide)
            updateContact();
        else
            spark();
    }

    private Vec3 lastTip;

    /**
     * Now and then a few sparks where it touches the conductor: more often the more current it takes and the faster it
     * slides, and more again when the wire or rail is wet. Never more than a few at a time.
     */
    private void spark() {
        Vec3 at = tip();
        double speed = lastTip == null ? 0 : Math.min(at.distanceTo(lastTip), 2);
        lastTip = at;
        if (!readout.connected())
            return;
        double amperes = Math.abs(readout.current());
        if (amperes < SPARK_CURRENT)
            return;
        boolean wet = level.isRainingAt(BlockPos.containing(at).above());
        double chance = 0.012 * Math.log(1 + amperes) / Math.log(2) * (0.25 + Math.min(speed / 0.6, 1)) * (wet ? 2.5 : 1);
        var random = level.getRandom();
        if (random.nextDouble() >= Math.min(chance, MAX_SPARK_CHANCE))
            return;
        int sparks = 1 + random.nextInt(wet ? 4 : 3);
        for (int i = 0; i < sparks; i++)
            level.addParticle(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z,
                    random.triangle(0, 0.12), random.nextDouble() * 0.08, random.triangle(0, 0.12));
        if (random.nextInt(5) == 0)
            level.playLocalSound(at.x, at.y, at.z, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.06f, 1.9f + random.nextFloat() * 0.1f, false);
    }

    /** The conductor it touches now, or null. */
    @org.jetbrains.annotations.Nullable
    protected abstract Conductor touching();

    /** @param fraction where along the wire it is touched */
    public record Conductor(org.patryk3211.powergrid.electricity.wire.WireEntity wire, double fraction) {
    }

    private void updateContact() {
        Conductor conductor = touching();
        if (conductor != null) {
            Tap tap = Tap.at(conductor.fraction, conductor.wire.getResistance(), CONTACT_RESISTANCE);
            contact.connect(level, conductor.wire.getEndpoint1(), tap.toStart(), conductor.wire.getEndpoint2(), tap.toEnd());
        } else if (contact.isConnected()) {
            if (Math.abs(contact.current()) > ARC_CURRENT)
                arc();
            contact.disconnect(level);
        }
    }

    private void arc() {
        Vec3 at = tip();
        ((ServerLevel) level).sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 20, 0.2, 0.05, 0.2, 0.3);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.4f, 1.8f);
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        if (level.isClientSide)
            return;
        boolean signal = level.hasNeighborSignal(worldPosition);
        boolean changed = signal != powered;
        powered = signal;
        changed |= readout.set(isConnected(), isConnected() ? voltage() : 0, current());
        if (changed)
            sendData();
    }

    /** Called both when the block goes away and when its chunk unloads. */
    @Override
    public void invalidate() {
        if (level != null && !level.isClientSide)
            contact.disconnect(level);
        super.invalidate();
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putBoolean("Raised", raised);
        tag.putBoolean("Powered", powered);
        tag.putBoolean("Inverted", inverted);
        panel.write(tag);
        readout.writeScales(tag);
        if (clientPacket)
            readout.write(tag);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        raised = !tag.contains("Raised") || tag.getBoolean("Raised");
        powered = tag.getBoolean("Powered");
        inverted = tag.getBoolean("Inverted");
        panel.read(tag);
        readout.readScales(tag);
        if (clientPacket)
            readout.read(tag);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        readout.addTo(tooltip, getBlockState().getBlock().getName());
        tooltip.add(Component.literal("     ").append(Component.translatable(
                panel.isLinked() ? name + "panel" : name + "signal_" + (inverted ? "raises" : "lowers"))).withStyle(ChatFormatting.GRAY));
        return true;
    }
}
