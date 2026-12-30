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
public class PointMachineBlockEntity extends LinesideBlockEntity implements com.clau.catenary.linking.Linkable, TurnoutView {
    private static final BehaviourType<ChoiceMenu<?>> SETTING_MENU = new BehaviourType<>("powergrid_catenary_points_setting");
    private static final BehaviourType<com.clau.catenary.menu.BarMenu> CHANNEL_MENU = new BehaviourType<>("powergrid_catenary_points_channel");
    private static final int[] CONTROL = {PointMachineBlock.CONTROL};
    /** How long it takes to throw, in ticks. */
    public static final int THROW = 30;
    /** How far from the fork a train keeps it from moving, in blocks. */
    static final double GUARD = 4;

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
    /** On the client: whether a route holds it, for the goggles. */
    private boolean routeLocked;
    /**
     * The middle of each way from the fork on, for the first blocks: what its blades are drawn along. From the corner
     * of this block: x, y, z and so on.
     */
    private float[] normalLine = new float[0], reverseLine = new float[0];
    /** From the middle of the track to the middle of a rail, in blocks; 0 for a track with no rails to move. */
    private float gauge;
    /** On the client: how far the blades are over, from 0 for the normal way to 1 for the other, now and a tick ago. */
    private float thrown, thrownBefore;
    private boolean toldOnce;
    private boolean drawn;
    /** The blades it draws and the rails of the track they stand for; none on a track that is not of this mod. */
    private BladeRails blades = BladeRails.NONE;
    /** On the client: what is done when the blades of a machine change or it goes; the place, and the blades or {@code null}. */
    public static java.util.function.BiConsumer<BlockPos, BladeRails> bladesTold = (pos, blades) -> {
    };

    /** On the client: the shape of its switch, worked out when it is first drawn. */
    private Turnout turnout;
    private AABB reach;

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

    /** What an interlocking cabinet that has a route over it sets it to, and when it last said so. */
    private Route.Setting commanded;
    private long commandedAt = Long.MIN_VALUE;

    /** From an interlocking cabinet, every tick while a route over it is set: nothing else can move it then. */
    public void command(Route.Setting setting) {
        commanded = setting;
        commandedAt = level.getGameTime();
    }

    /** Whether an interlocking holds it now: it says so here, or on the mark of the switch on the track. */
    public boolean locked() {
        if (level == null)
            return false;
        long now = level.getGameTime();
        PointsEdgePoint point = edgePoint == null ? null : edgePoint.getEdgePoint();
        return commanded != null && now - commandedAt <= 2 || point != null && point.locked(now);
    }

    /** What it is asked for now. */
    public Route.Setting wanted() {
        if (commanded != null && level != null && level.getGameTime() - commandedAt <= 2)
            return commanded;
        PointsEdgePoint point = edgePoint == null || level == null ? null : edgePoint.getEdgePoint();
        if (point != null && point.locked(level.getGameTime()))
            return point.commanded(level.getGameTime());
        return free();
    }

    /** What it goes to when no route holds it. */
    private Route.Setting free() {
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
        if (level.isClientSide) {
            // The blades go over in the time the machine takes to throw.
            float to = position == Route.Setting.REVERSE ? 1 : 0;
            thrownBefore = drawn ? thrown : to;
            thrown = drawn ? Math.clamp(to, thrown - 1f / THROW, thrown + 1f / THROW) : to;
            drawn = true;
            return;
        }
        // The switch is kept on its mark on the track, where it can be thrown while this chunk is not loaded: what
        // was done to it there meanwhile is how it lies.
        PointsEdgePoint point = edgePoint.getEdgePoint();
        if (point != null && point.known && (point.lies != position || point.moving != moving)) {
            position = point.lies;
            moving = point.moving;
            notifyUpdate();
        }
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
        if (point != null)
            point.tell(position, moving, powered(), free(), level.getGameTime());
    }

    /** The way that is not open, closed for the trains; while it throws, the way it comes from is still the open one. */
    private void close() {
        if (junction == null)
            Points.set(level, worldPosition, List.of());
        else
            Points.close(level, worldPosition, junction, position, moving > 0);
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
            TurnoutLines.Shape shape = TurnoutLines.of(level, junction, worldPosition);
            float[] normal = shape.normal(), reverse = shape.reverse();
            float rails = shape.gauge();
            BladeRails nowBlades = shape.blades();
            if (n != normalRoute || r != reverseRoute || !found || rails != gauge || !Arrays.equals(normal, normalLine) || !Arrays.equals(reverse, reverseLine)
                    || !nowBlades.equals(blades)) {
                blades = nowBlades;
                normalRoute = n;
                reverseRoute = r;
                normalLine = normal;
                reverseLine = reverse;
                gauge = rails;
                found = true;
                notifyUpdate();
            }
        } else if (found || was != null) {
            found = false;
            normalLine = reverseLine = new float[0];
            blades = BladeRails.NONE;
            notifyUpdate();
        }
    }

    /** The middle of the normal way and of the other one from the fork on, from the corner of this block; empty if it has no fork. */
    public float[] line(Route.Setting way) {
        return way == Route.Setting.NORMAL ? normalLine : reverseLine;
    }

    public float gauge() {
        return gauge;
    }

    /** The blades it draws; none where the track is not of this mod. */
    public BladeRails blades() {
        return blades;
    }

    @Override
    public BlockPos origin() {
        return worldPosition;
    }

    @Override
    public net.minecraft.world.level.Level world() {
        return level;
    }

    /** On the client: the shape of its switch, from the two ways it was told; {@code null} if it draws none. */
    public Turnout turnout() {
        if (turnout == null && !blades.none() && normalLine.length >= 6 && reverseLine.length >= 6)
            turnout = new Turnout(normalLine, reverseLine, blades.side());
        return blades.none() ? null : turnout;
    }

    /** All that it draws lies in this box: the machine itself and its switch, which may be blocks away. */
    public AABB reach() {
        if (reach == null)
            reach = createRenderBoundingBox();
        return reach;
    }

    @Override
    public void invalidate() {
        super.invalidate();
        if (level != null && level.isClientSide)
            bladesTold.accept(worldPosition, null);
    }

    /** On the client: how far its blades are over, from 0 for the normal way to 1 for the other. */
    public float thrown(float partialTicks) {
        return thrownBefore + (thrown - thrownBefore) * partialTicks;
    }

    @Override
    public void remove() {
        super.remove();
        if (level != null && !level.isClientSide) {
            Points.set(level, worldPosition, List.of());
            Points.forget(worldPosition);
        }
    }

    @Override
    protected AABB createRenderBoundingBox() {
        AABB box = new AABB(worldPosition).inflate(24, 3, 24);
        // Its switch is drawn where the fork is, which may be farther, and its long sleepers reach under both ways.
        for (float[] line : new float[][]{normalLine, reverseLine})
            for (int i = 0; i + 2 < line.length; i += 3)
                box = box.minmax(new AABB(worldPosition).move(line[i], line[i + 1], line[i + 2]).inflate(4, 2, 4));
        return box;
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
            tag.putBoolean("RouteLocked", locked());
            tag.putFloat("Gauge", gauge);
            tag.put("NormalLine", floats(normalLine));
            tag.put("ReverseLine", floats(reverseLine));
            tag.put("Blades", blades.write());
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
            routeLocked = tag.getBoolean("RouteLocked");
            gauge = tag.getFloat("Gauge");
            float[] normal = floats(tag, "NormalLine"), reverse = floats(tag, "ReverseLine");
            if (!Arrays.equals(normal, normalLine) || !Arrays.equals(reverse, reverseLine)) {
                normalLine = normal;
                reverseLine = reverse;
                turnout = null;
                reach = null;
                invalidateRenderBoundingBox();
            }
            BladeRails told = BladeRails.read(tag.getCompound("Blades"));
            if (!told.equals(blades) || !toldOnce) {
                blades = told;
                turnout = null;
                toldOnce = true;
                bladesTold.accept(worldPosition, blades);
            }
        }
    }

    private static net.minecraft.nbt.ListTag floats(float[] values) {
        var list = new net.minecraft.nbt.ListTag();
        for (float value : values)
            list.add(net.minecraft.nbt.FloatTag.valueOf(value));
        return list;
    }

    private static float[] floats(CompoundTag tag, String name) {
        var list = tag.getList(name, net.minecraft.nbt.Tag.TAG_FLOAT);
        float[] values = new float[list.size()];
        for (int i = 0; i < values.length; i++)
            values[i] = list.getFloat(i);
        return values;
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
            if (routeLocked)
                tooltip.add(points("route_locked").withStyle(ChatFormatting.AQUA));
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
