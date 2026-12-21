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
    private SignalState block;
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
        return 4;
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
    private SignalState trackBlock() {
        SignalBoundary boundary = edgePoint.getEdgePoint();
        if (boundary == null)
            return null;
        for (boolean front : new boolean[]{true, false}) {
            var ours = boundary.blockEntities.get(front);
            if (ours.containsKey(worldPosition)) {
                ours.put(worldPosition, holds);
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
        holds = !powered();
        block = trackBlock();
        Aspect aspect;
        if (!powered())
            aspect = Aspect.OFF;
        else if (block == null || block == SignalState.RED || block == SignalState.INVALID)
            aspect = Aspect.STOP;
        else if (block == SignalState.YELLOW || aheadWired && ahead == Aspect.STOP.code)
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
        if (clientPacket) {
            tag.putBoolean("AheadWired", aheadWired);
            tag.putInt("Ahead", ahead);
            tag.putString("Block", block == null ? "" : block.name());
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        channel = Math.clamp(tag.getInt("Channel"), 0, 15);
        holds = tag.getBoolean("Holds");
        if (clientPacket) {
            aheadWired = tag.getBoolean("AheadWired");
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
        if (block == null)
            tooltip.add(line("no_track").withStyle(ChatFormatting.GOLD));
        else
            tooltip.add(line(block == SignalState.GREEN || block == SignalState.YELLOW ? "block_free" : "block_taken").withStyle(ChatFormatting.GRAY));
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
