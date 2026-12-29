package com.clau.catenary.radio;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.control.ControlNetworks;
import com.clau.catenary.interlocking.CabinetBlock;
import com.clau.catenary.interlocking.CabinetBlockEntity;
import com.clau.catenary.signal.LinesideBlockEntity;
import com.simibubi.create.content.redstone.link.LinkBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * See {@link TrackAntennaBlock}. It keeps what each train last told it, for as long as that is good for, and it talks
 * to the other antennas on its frequency: two items in two boxes, as a redstone link of Create has them.
 */
public class TrackAntennaBlockEntity extends LinesideBlockEntity {
    private static final int[] CONTROL = {TrackAntennaBlock.MANAGER};

    private final Map<UUID, Radio.Report> heard = new HashMap<>();
    private LinkBehaviour frequency;
    /**
     * The antennas it talked to when it last looked. One whose chunk is not loaded stays here: it cannot be asked, and
     * what hangs from it is not to be taken for cut off.
     */
    private final List<BlockPos> peers = new ArrayList<>();
    private boolean wired;
    /** How many trains it hears and how many antennas it talks to, for the goggles. */
    private int count, linked, sent = -1;
    /** The frequency it had when it last looked for the others; none yet, when it has just been loaded. */
    private Object rememberedOn;

    public TrackAntennaBlockEntity(BlockPos pos, BlockState state) {
        super(PowerGridCatenary.TRACK_ANTENNA_BE.get(), pos, state);
    }

    @Override
    protected float watts() {
        return 20;
    }

    @Override
    protected int terminals() {
        return 3;
    }

    @Override
    public int[] controlTerminals() {
        return CONTROL;
    }

    /**
     * The two boxes of its frequency are the ones of Create, so they are filled, shown and copied as on a redstone
     * link. It is a listener that does nothing with what it hears: a redstone link on the same two items does not move it.
     */
    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        frequency = LinkBehaviour.receiver(this, ValueBoxTransform.Dual.makeSlots(FrequencySlot::new), strength -> {
        });
        behaviours.add(frequency);
    }

    @Override
    public void initialize() {
        super.initialize();
        if (!level.isClientSide) {
            Radio.put(level, worldPosition);
            // An antenna that lost a block of its five others, or never had them, has them again.
            TrackAntennaBlock.raise(level, worldPosition, getBlockState());
        }
    }

    @Override
    public void invalidate() {
        super.invalidate();
        if (level != null && !level.isClientSide)
            Radio.remove(level, worldPosition);
    }

    // --- The link with the other antennas ---

    /** Whether it has a frequency: with both boxes empty it talks to no other antenna. */
    public boolean tuned() {
        return frequency != null && !(frequency.getNetworkKey().getFirst().getStack().isEmpty() && frequency.getNetworkKey().getSecond().getStack().isEmpty());
    }

    /** The two items of its frequency, by name: the first box and the second. */
    public List<String> frequencyNames() {
        var key = frequency.getNetworkKey();
        return List.of(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(key.getFirst().getStack().getItem()).toString(),
                net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(key.getSecond().getStack().getItem()).toString());
    }

    public boolean sameFrequency(TrackAntennaBlockEntity other) {
        return frequency != null && other.frequency != null && frequency.getNetworkKey().equals(other.frequency.getNetworkKey());
    }

    /** As a player does with an item in hand on one of its two boxes. */
    public void tune(ItemStack first, ItemStack second) {
        frequency.setFrequency(true, first);
        frequency.setFrequency(false, second);
        setChanged();
    }

    /** How many antennas it talks to now. */
    public int linked() {
        return linked;
    }

    /** Whether one of the antennas it talked to cannot be asked now, its chunk not being loaded. */
    public boolean awaiting() {
        if (!tuned())
            return false;
        for (BlockPos pos : peers)
            if (!level.isLoaded(pos))
                return true;
        return false;
    }

    /** Its cable goes on from the antennas it talks to, as if one ran between them. */
    @Override
    public List<ControlNetworks.Port> bridges(int terminal) {
        List<ControlNetworks.Port> ports = new ArrayList<>();
        for (TrackAntennaBlockEntity other : Radio.peers(this))
            ports.add(new ControlNetworks.Port(other.getBlockPos(), TrackAntennaBlock.MANAGER));
        return ports;
    }

    /** Nothing of its own goes over its cable: it only carries what the others put on it. */
    @Override
    public void emit(int terminal, int[] channels) {
    }

    @Override
    public void receive(int terminal, int[] channels, int members) {
    }

    /** Whether its cable or its link reaches a signal manager: without one it hears the trains and nobody listens to it. */
    public boolean wired() {
        return wired;
    }

    /** From the radio of a train in range. */
    public void hear(Radio.Report report) {
        if (powered())
            heard.put(report.train(), report);
    }

    /** What the trains in range told it lately. */
    public List<Radio.Report> heard() {
        long now = level.getGameTime();
        heard.values().removeIf(report -> !powered() || now - report.tick() > Radio.FRESH || now < report.tick());
        return List.copyOf(heard.values());
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        if (level.isClientSide)
            return;
        count = heard().size();
        List<TrackAntennaBlockEntity> now = Radio.peers(this);
        List<BlockPos> talking = new ArrayList<>();
        for (TrackAntennaBlockEntity other : now)
            talking.add(other.getBlockPos());
        // The ones it cannot ask are remembered, but only on the frequency it talked to them on.
        Object key = frequency.getNetworkKey();
        boolean same = tuned() && (rememberedOn == null || rememberedOn.equals(key));
        rememberedOn = key;
        List<BlockPos> known = new ArrayList<>(talking);
        for (BlockPos pos : peers)
            if (same && !level.isLoaded(pos) && !known.contains(pos))
                known.add(pos);
        if (!known.equals(peers)) {
            peers.clear();
            peers.addAll(known);
            setChanged();
        }
        linked = talking.size();
        boolean managed = false;
        for (var joined : ControlNetworks.joined(level, worldPosition, TrackAntennaBlock.MANAGER))
            managed |= joined.block() instanceof CabinetBlockEntity && joined.terminal() == CabinetBlock.SIGNALS;
        if (!managed)
            for (BlockEntity seen : com.clau.catenary.control.WiredLink.seen(this))
                managed |= seen instanceof CabinetBlockEntity;
        wired = managed;
        int state = count | linked << 8 | (wired ? 1 << 20 : 0);
        if (state != sent) {
            sent = state;
            sendData();
        }
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (clientPacket) {
            tag.putInt("Heard", count);
            tag.putBoolean("Wired", wired);
            tag.putInt("Linked", linked);
        } else
            tag.putLongArray("Peers", peers.stream().mapToLong(BlockPos::asLong).toArray());
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (clientPacket) {
            count = tag.getInt("Heard");
            wired = tag.getBoolean("Wired");
            linked = tag.getInt("Linked");
        } else {
            peers.clear();
            for (long pos : tag.getLongArray("Peers"))
                peers.add(BlockPos.of(pos));
        }
    }

    /** How its link with the other antennas is, in a line: for the goggles and for the coverage meter. */
    public Component linkLine() {
        if (!tuned())
            return Component.translatable("powergrid_catenary.radio.link.untuned").withStyle(ChatFormatting.DARK_GRAY);
        if (linked == 0)
            return Component.translatable("powergrid_catenary.radio.link.alone", (int) Radio.LINK).withStyle(ChatFormatting.GOLD);
        return Component.translatable(linked == 1 ? "powergrid_catenary.radio.link.one" : "powergrid_catenary.radio.link.many", linked).withStyle(ChatFormatting.GREEN);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        supplyTooltip(tooltip);
        if (!wired)
            tooltip.add(Component.literal("     ").append(Component.translatable("powergrid_catenary.radio.no_manager")).withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.literal("     ").append(Component.translatable("powergrid_catenary.radio.range", (int) Radio.RANGE)).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal("     ").append(Component.translatable("powergrid_catenary.radio.hears", count))
                .withStyle(count > 0 ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY));
        tooltip.add(Component.literal("     ").append(linkLine()));
        return true;
    }
}
