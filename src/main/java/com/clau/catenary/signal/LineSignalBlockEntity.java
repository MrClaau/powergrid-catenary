package com.clau.catenary.signal;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.menu.BarMenu;
import com.clau.catenary.menu.MenuSlot;
import com.simibubi.create.content.trains.graph.EdgePointType;
import com.simibubi.create.content.trains.signal.SignalBlockEntity.SignalState;
import com.simibubi.create.content.trains.signal.SignalBoundary;
import com.simibubi.create.content.trains.track.TrackTargetingBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.BehaviourType;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/** See {@link LineSignalBlock}. */
public class LineSignalBlockEntity extends LinesideBlockEntity implements com.clau.catenary.linking.Linkable {
    private static final BehaviourType<BarMenu> CHANNEL_MENU = new BehaviourType<>("powergrid_catenary_signal_channel");

    /** Of the control cables, where the aspect travels. The same for the signal ahead and for the one behind. */
    private int channel;
    /** What the signal ahead shows, and whether there is a cable to it at all. */
    private int ahead;
    private boolean aheadWired;
    private boolean holds;
    /** Whether another signal into the same block has it, or no train is coming to take it: see {@link Interlock}. */
    private boolean waits;
    /**
     * The signal manager it belongs to, if any: the one its yellow terminal is joined to. Then it is a controlled
     * signal, which shows proceed only for a route the manager has set, and without a cable to the next signal the
     * manager tells it what that one shows. Without a manager it is an automatic signal, which clears whenever the block
     * ahead is free.
     */
    private BlockPos cabinet;

    public void managedBy(BlockPos cabinet) {
        this.cabinet = cabinet == null ? null : cabinet.immutable();
        notifyUpdate();
    }

    public BlockPos cabinet() {
        return cabinet;
    }

    /**
     * The working of its manager, which is kept with the world and is there whether the chunk of the manager is loaded
     * or not; {@code null} if it has none.
     */
    private com.clau.catenary.interlocking.Interlocking manager() {
        return cabinet != null && level instanceof net.minecraft.server.level.ServerLevel server
                ? com.clau.catenary.interlocking.Interlockings.of(server).at(cabinet) : null;
    }

    /** Whether its cabinet lets it show proceed. A cabinet that is gone lets the signal go back to working on its own. */
    private boolean cabinetAllows() {
        var box = manager();
        if (box != null && box.has(worldPosition))
            return box.allows(worldPosition);
        // A manager from before its working was kept with the world has none until its chunk is loaded once.
        if (box == null && (!level.isLoaded(cabinet) || level.getBlockEntity(cabinet) instanceof com.clau.catenary.interlocking.CabinetBlockEntity))
            return false;
        // Its manager is gone, or has let go of it, or never had it, as with a signal that was copied from another place.
        cabinet = null;
        notifyUpdate();
        return false;
    }

    /** Whether the signal that the train comes to next is at stop, as far as it is known. */
    private boolean nextStops() {
        if (aheadWired || cabinet == null)
            return aheadWired && ahead == Aspect.STOP.code;
        var box = manager();
        Aspect next = box == null ? null : box.aheadOf(worldPosition);
        return next == Aspect.STOP || next == Aspect.OFF;
    }

    private SignalState block;
    /** Whether it has said that it keeps a train waiting for its turn. */
    private boolean queued;
    public TrackTargetingBehaviour<SignalBoundary> edgePoint;

    public LineSignalBlockEntity(BlockPos pos, BlockState state) {
        super(PowerGridCatenary.LINE_SIGNAL_BE.get(), pos, state);
    }

    @Override
    protected float watts() {
        return 20;
    }

    @Override
    protected int terminals() {
        return 5;
    }

    @Override
    public int[] controlTerminals() {
        return LineSignalBlock.CONTROL;
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        edgePoint = new TrackTargetingBehaviour<>(this, EdgePointType.SIGNAL);
        behaviours.add(edgePoint);
        behaviours.add(channelMenu("powergrid_catenary.menu.channel", CHANNEL_MENU, 0, new MenuSlot(0, () -> 1), () -> channel, c -> channel = c));
    }

    public Aspect aspect() {
        return getBlockState().getValue(LineSignalBlock.ASPECT);
    }

    /** Whether it holds the trains: its lamps are out. */
    public boolean holds() {
        return holds;
    }

    /**
     * Tells Create whether it holds the trains, as redstone does on its own signal, and returns what Create makes of
     * the block of track behind it: green when it is free.
     */
    private SignalState trackBlock(boolean asks) {
        SignalBoundary boundary = edgePoint.getEdgePoint();
        if (boundary == null)
            return null;
        for (boolean front : new boolean[]{true, false}) {
            var ours = boundary.blockEntities.get(front);
            if (ours.containsKey(worldPosition)) {
                // A controlled signal waits for its route; an automatic one, where other signals lead into the same
                // block, may have to wait its turn for it.
                waits = cabinet != null ? !cabinetAllows() : !Interlock.grants(level, worldPosition, boundary, front, asks);
                ours.put(worldPosition, holds || waits);
                return boundary.getStateFor(worldPosition);
            }
        }
        return null;
    }

    @Override
    public void tick() {
        super.tick();
        if (level.isClientSide)
            return;
        // Redstone holds it at stop, as it does a signal of Create: the way a signalman keeps a train waiting.
        boolean forced = level.hasNeighborSignal(worldPosition);
        holds = !powered() || forced;
        waits = false;
        // Its manager goes on with it when this chunk is put away: it has to know how it was left.
        var box = manager();
        if (box != null)
            box.told(worldPosition, powered(), forced, level.getGameTime());
        block = trackBlock(!holds);
        // The turn of a train that waits is given here: if this block stops working meanwhile, the level takes the
        // signal back to what it holds by itself, so that the trains that run where nobody is are not kept for good.
        if (level instanceof net.minecraft.server.level.ServerLevel server) {
            boolean queues = waits && cabinet == null;
            if (queues)
                com.clau.catenary.interlocking.Interlockings.of(server).waits(worldPosition, holds, level.getGameTime());
            else if (queued)
                com.clau.catenary.interlocking.Interlockings.of(server).settled(worldPosition);
            queued = queues;
        }
        Aspect aspect;
        if (!powered())
            aspect = Aspect.OFF;
        else if (forced || waits || block == null || block == SignalState.RED || block == SignalState.INVALID)
            aspect = Aspect.STOP;
        else if (block == SignalState.YELLOW || nextStops())
            aspect = Aspect.CAUTION;
        else
            aspect = Aspect.CLEAR;
        if (aspect != aspect())
            level.setBlock(worldPosition, getBlockState().setValue(LineSignalBlock.ASPECT, aspect), Block.UPDATE_ALL);
        BlockPos above = worldPosition.above();
        BlockState head = level.getBlockState(above);
        if (head.getBlock() instanceof LineSignalHeadBlock && head.getValue(LineSignalHeadBlock.LIT) != (aspect != Aspect.OFF))
            level.setBlock(above, head.setValue(LineSignalHeadBlock.LIT, aspect != Aspect.OFF), Block.UPDATE_ALL);
        else if (head.isAir())
            LineSignalBlock.placeHead(level, worldPosition, getBlockState());
    }

    @Override
    public void emit(int terminal, int[] channels) {
        if (terminal == LineSignalBlock.BEHIND)
            channels[channel] = aspect().code;
    }

    @Override
    public void receive(int terminal, int[] channels, int members) {
        if (terminal != LineSignalBlock.AHEAD)
            return;
        ahead = channels[channel];
        aheadWired = members > 1;
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putInt("Channel", channel);
        tag.putBoolean("Holds", holds);
        if (cabinet != null)
            tag.put("Cabinet", net.minecraft.nbt.NbtUtils.writeBlockPos(cabinet));
        if (clientPacket) {
            tag.putBoolean("AheadWired", aheadWired);
            tag.putBoolean("Waits", waits);
            tag.putInt("Ahead", ahead);
            tag.putString("Block", block == null ? "" : block.name());
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        channel = Math.clamp(tag.getInt("Channel"), 0, 15);
        holds = tag.getBoolean("Holds");
        cabinet = tag.contains("Cabinet") ? net.minecraft.nbt.NbtUtils.readBlockPos(tag, "Cabinet").orElse(null) : null;
        if (clientPacket) {
            aheadWired = tag.getBoolean("AheadWired");
            waits = tag.getBoolean("Waits");
            ahead = tag.getInt("Ahead");
            String name = tag.getString("Block");
            block = name.isEmpty() ? null : SignalState.valueOf(name);
        }
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        // What the goggles show of the track and of the signal ahead.
        if (!level.isClientSide)
            sendData();
    }

    @Override
    protected net.minecraft.world.phys.AABB createRenderBoundingBox() {
        // The mark on the track may be some blocks away.
        return new net.minecraft.world.phys.AABB(worldPosition).inflate(24);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        Aspect aspect = aspect();
        tooltip.add(Component.literal("    ").append(Component.translatable(aspect.key()))
                .withStyle(aspect == Aspect.CLEAR ? ChatFormatting.GREEN : aspect == Aspect.CAUTION ? ChatFormatting.YELLOW : ChatFormatting.RED));
        supplyTooltip(tooltip);
        if (cabinet != null)
            tooltip.add(line(waits ? "no_route" : "route_set").withStyle(waits ? ChatFormatting.GOLD : ChatFormatting.AQUA));
        else if (waits)
            tooltip.add(line("waits").withStyle(ChatFormatting.GOLD));
        else if (block == null)
            tooltip.add(line("no_track").withStyle(ChatFormatting.GOLD));
        else
            tooltip.add(line(block == SignalState.GREEN || block == SignalState.YELLOW ? "block_free" : "block_taken").withStyle(ChatFormatting.GRAY));
        if (cabinet == null || aheadWired)
            tooltip.add(aheadWired ? line("ahead", Component.translatable(Aspect.ofCode(ahead).key())).withStyle(ChatFormatting.GRAY)
                    : line("ahead_none").withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(line("channel", channel + 1).withStyle(ChatFormatting.DARK_GRAY));
        return true;
    }

    /** Others link to it; it takes nothing itself. */
    @Override
    public Boolean link(BlockPos pos, net.minecraft.world.level.block.entity.BlockEntity other) {
        return null;
    }
}
