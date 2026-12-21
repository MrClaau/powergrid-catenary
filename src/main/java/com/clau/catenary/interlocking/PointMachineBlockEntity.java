package com.clau.catenary.interlocking;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.control.ControlNetworks;
import com.clau.catenary.menu.ChoiceMenu;
import com.clau.catenary.menu.MenuSlot;
import com.clau.catenary.signal.LinesideBlockEntity;
import com.simibubi.create.content.trains.track.TrackTargetingBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.BehaviourType;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.Arrays;
import java.util.List;

/** See {@link PointMachineBlock}. */
public class PointMachineBlockEntity extends LinesideBlockEntity implements com.clau.catenary.linking.Linkable {
    private static final BehaviourType<ChoiceMenu<?>> SETTING_MENU = new BehaviourType<>("powergrid_catenary_points_setting");
    private static final BehaviourType<com.clau.catenary.menu.BarMenu> CHANNEL_MENU = new BehaviourType<>("powergrid_catenary_points_channel");
    private static final int[] CONTROL = {PointMachineBlock.CONTROL};
    /** How long it takes to throw, in ticks. */
    public static final int THROW = 30;
    /** How far from the fork a train keeps it from moving, in blocks. */
    private static final double GUARD = 4;

    public TrackTargetingBehaviour<PointsEdgePoint> edgePoint;
    /** What the wrench sets; a redstone signal turns it the other way, and a channel overrides both. */
    private Route.Setting chosen = Route.Setting.NORMAL;
    /** Where it lies now; while it moves, where it is going. */
    private Route.Setting position = Route.Setting.NORMAL;
    private int moving;
    private int channel = 0;
    private int code;
    private boolean redstone;
    private boolean occupied;
    private Junction junction;
    private Route normalRoute = Route.STRAIGHT, reverseRoute = Route.LEFT;
    private boolean found;

    public PointMachineBlockEntity(BlockPos pos, BlockState state) {
        super(PowerGridCatenary.POINT_MACHINE_BE.get(), pos, state);
    }

    @Override
    protected float watts() {
        return 60;
    }

    @Override
    protected int terminals() {
        return 3;
    }

    @Override
    public int[] controlTerminals() {
        return CONTROL;
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        edgePoint = new TrackTargetingBehaviour<>(this, PowerGridCatenary.POINTS_POINT);
        behaviours.add(edgePoint);
        behaviours.add(new ChoiceMenu<>("powergrid_catenary.menu.points", this, SETTING_MENU, 0, new MenuSlot(0, () -> 2),
                () -> Arrays.asList(Route.Setting.values()), () -> chosen, s -> {
            chosen = s;
            notifyUpdate();
        }));
        // Channel 1 carries the aspects of the signals: a switch listens to another one, or to none.
        behaviours.add(new com.clau.catenary.menu.BarMenu("powergrid_catenary.menu.channel", this, CHANNEL_MENU, 1, new MenuSlot(1, () -> 2),
                ControlNetworks.CHANNELS - 1, 4, () -> channel, c -> {
            channel = c;
            notifyUpdate();
        }, c -> c == 0 ? "-" : String.valueOf(c + 1)));
    }

    /** What it is asked for now. */
    public Route.Setting wanted() {
        if (code == 1)
            return Route.Setting.NORMAL;
        if (code == 2)
            return Route.Setting.REVERSE;
        return redstone ? other(chosen) : chosen;
    }

    private static Route.Setting other(Route.Setting setting) {
        return setting == Route.Setting.NORMAL ? Route.Setting.REVERSE : Route.Setting.NORMAL;
    }

    public Route.Setting position() {
        return position;
    }

    public boolean moving() {
        return moving > 0;
    }

    public boolean occupied() {
        return occupied;
    }

    /** Where the trains from the trunk go now, for the screens; dark while it moves or if it finds no fork. */
    public Route route() {
        if (moving > 0 || !found)
            return Route.OFF;
        return position == Route.Setting.NORMAL ? normalRoute : reverseRoute;
    }

    public Junction junction() {
        return junction;
    }

    void redstoneChanged() {
        boolean now = level.hasNeighborSignal(worldPosition);
        if (now != redstone) {
            redstone = now;
            setChanged();
        }
    }

    @Override
    public void initialize() {
        super.initialize();
        if (!level.isClientSide)
            redstone = level.hasNeighborSignal(worldPosition);
    }

    @Override
    public void tick() {
        super.tick();
        if (level.isClientSide)
            return;
        if (junction == null || level.getGameTime() % 20 == 0)
            locate();
        occupied = junction != null && Occupancy.taken(level, new AABB(junction.position(), junction.position()).inflate(GUARD, 3, GUARD));
        if (moving > 0) {
            // It goes on throwing once started, if it has power; a train that comes meanwhile finds the old way open.
            if (powered() && --moving == 0) {
                level.playSound(null, worldPosition, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.6f, 0.7f);
                notifyUpdate();
            }
        } else if (wanted() != position && powered() && !occupied) {
            position = wanted();
            moving = THROW;
            level.playSound(null, worldPosition, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.5f, 0.6f);
            notifyUpdate();
        }
        close();
    }

    /** The way that is not open, closed for the trains; while it throws, the way it comes from is still the open one. */
    private void close() {
        if (junction == null) {
            Points.set(key(), List.of());
            return;
        }
        Route.Setting open = moving > 0 ? other(position) : position;
        var shut = junction.branch(other(open));
        Points.set(key(), List.of(new Points.Closed(junction.fork().getLocation(), shut.next().getLocation())));
        Points.machine(junction.fork().getLocation(), worldPosition);
    }

    private Object key() {
        return new Key(level.dimension(), worldPosition);
    }

    private record Key(Object dimension, BlockPos pos) {
    }

    private void locate() {
        Junction was = junction;
        junction = null;
        if (edgePoint != null && edgePoint.hasValidTrack()) {
            var location = edgePoint.determineGraphLocation();
            if (location != null)
                junction = Junction.find(location.graph, location.edge, location.position);
        }
        boolean nowFound = junction != null;
        if (nowFound) {
            Route n = junction.normal().route(), r = junction.reverse().route();
            if (n != normalRoute || r != reverseRoute || !found) {
                normalRoute = n;
                reverseRoute = r;
                found = true;
                notifyUpdate();
            }
        } else if (found || was != null) {
            found = false;
            notifyUpdate();
        }
    }

    @Override
    public void remove() {
        super.remove();
        if (level != null && !level.isClientSide) {
            Points.set(key(), List.of());
            Points.forget(worldPosition);
        }
    }

    @Override
    protected AABB createRenderBoundingBox() {
        return new AABB(worldPosition).inflate(24);
    }

    @Override
    public void emit(int terminal, int[] channels) {
    }

    @Override
    public void receive(int terminal, int[] channels, int members) {
        code = channel == 0 ? 0 : channels[channel];
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        if (!level.isClientSide)
            sendData();
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putString("Chosen", chosen.name());
        tag.putString("Position", position.name());
        tag.putInt("Moving", moving);
        tag.putInt("Channel", channel);
        tag.putString("Normal", normalRoute.name());
        tag.putString("Reverse", reverseRoute.name());
        tag.putBoolean("Found", found);
        if (clientPacket) {
            tag.putBoolean("Occupied", occupied);
            tag.putInt("Code", code);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        chosen = setting(tag.getString("Chosen"));
        position = setting(tag.getString("Position"));
        moving = Math.clamp(tag.getInt("Moving"), 0, THROW);
        channel = Math.clamp(tag.getInt("Channel"), 0, ControlNetworks.CHANNELS - 1);
        normalRoute = route(tag.getString("Normal"), Route.STRAIGHT);
        reverseRoute = route(tag.getString("Reverse"), Route.LEFT);
        found = tag.getBoolean("Found");
        if (clientPacket) {
            occupied = tag.getBoolean("Occupied");
            code = tag.getInt("Code");
        }
    }

    private static Route.Setting setting(String name) {
        return Route.Setting.REVERSE.name().equals(name) ? Route.Setting.REVERSE : Route.Setting.NORMAL;
    }

    private static Route route(String name, Route fallback) {
        for (Route route : Route.values())
            if (route.name().equals(name))
                return route;
        return fallback;
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        supplyTooltip(tooltip);
        if (!edgePoint.hasValidTrack())
            tooltip.add(line("no_track").withStyle(ChatFormatting.RED));
        else if (!found)
            tooltip.add(points("no_fork").withStyle(ChatFormatting.RED));
        else {
            Route open = position == Route.Setting.NORMAL ? normalRoute : reverseRoute;
            tooltip.add(points(moving > 0 ? "throwing" : "set", Component.translatable(open.key())).withStyle(ChatFormatting.AQUA));
            if (occupied)
                tooltip.add(points("locked").withStyle(ChatFormatting.GOLD));
            if (wanted() != position && moving == 0)
                tooltip.add(points("waiting").withStyle(ChatFormatting.GOLD));
        }
        if (channel > 0)
            tooltip.add(line("channel", channel + 1).withStyle(ChatFormatting.DARK_GRAY));
        return true;
    }

    private static net.minecraft.network.chat.MutableComponent points(String key, Object... args) {
        return Component.literal("     ").append(Component.translatable("powergrid_catenary.points." + key, args));
    }

    /** Others link to it; it takes nothing itself. */
    @Override
    public Boolean link(BlockPos pos, net.minecraft.world.level.block.entity.BlockEntity other) {
        return null;
    }
}
