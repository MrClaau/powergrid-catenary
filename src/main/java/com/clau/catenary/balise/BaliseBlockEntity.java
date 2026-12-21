package com.clau.catenary.balise;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.control.ControlNetworks;
import com.clau.catenary.control.ControlNode;
import com.clau.catenary.menu.BarMenu;
import com.clau.catenary.menu.ChoiceMenu;
import com.clau.catenary.menu.MenuSlot;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.content.trains.track.TrackTargetingBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.BehaviourType;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;

import java.util.Arrays;
import java.util.List;

/** See {@link BaliseBlock}. */
public class BaliseBlockEntity extends ElectricBlockEntity implements ControlNode, IHaveGoggleInformation, com.clau.catenary.linking.Linkable {
    private static final BehaviourType<ChoiceMenu<?>> MESSAGE_MENU = new BehaviourType<>("powergrid_catenary_balise_message");
    private static final BehaviourType<BarMenu> SPEED_MENU = new BehaviourType<>("powergrid_catenary_balise_speed");
    private static final BehaviourType<BarMenu> CHANNEL_MENU = new BehaviourType<>("powergrid_catenary_balise_channel");
    private static final BehaviourType<ChoiceMenu<?>> MODE_MENU = new BehaviourType<>("powergrid_catenary_balise_mode");
    /** Speeds go in tens of km/h, from 10 to 320. */
    public static final int SPEED_STEPS = 32, SPEED_STEP = 10;

    public TrackTargetingBehaviour<BaliseEdgePoint> edgePoint;
    private FixedMessage message = FixedMessage.SPEED;
    private int speed = 7;
    /** For a switchable one: the channel the LEU puts its message on, and what is there. */
    private int channel = 1;
    private int code;
    private boolean wired;
    private BaliseMode mode = BaliseMode.ACT;
    /** A speed sign it takes its speed from, instead of its own. */
    private BlockPos sign;
    /** Where it is on the track and the way it looks, for the trains that read it; worked out again now and then. */
    private net.minecraft.world.phys.Vec3 spot, facing;

    public BaliseBlockEntity(BlockPos pos, BlockState state) {
        super(PowerGridCatenary.BALISE_BE.get(), pos, state);
        setLazyTickRate(10);
    }

    public boolean switchable() {
        return ((BaliseBlock) getBlockState().getBlock()).switchable;
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(switchable() ? 1 : 0);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        edgePoint = new TrackTargetingBehaviour<>(this, PowerGridCatenary.BALISE_POINT);
        behaviours.add(edgePoint);
        if (switchable()) {
            behaviours.add(modeMenu(1, 2));
            behaviours.add(new BarMenu("powergrid_catenary.menu.channel", this, CHANNEL_MENU, 0, new MenuSlot(0, () -> 2),
                    ControlNetworks.CHANNELS - 1, 4, () -> channel, c -> {
                channel = c;
                notifyUpdate();
            }, c -> String.valueOf(c + 1)));
            return;
        }
        behaviours.add(new ChoiceMenu<>("powergrid_catenary.menu.message", this, MESSAGE_MENU, new MenuSlot(0, this::menus),
                () -> Arrays.asList(FixedMessage.values()), () -> message, m -> {
            message = m;
            notifyUpdate();
        }));
        behaviours.add(new BarMenu("powergrid_catenary.menu.speed", this, SPEED_MENU, 1, new MenuSlot(1, this::menus),
                SPEED_STEPS - 1, 4, () -> speed, s -> {
            speed = s;
            notifyUpdate();
        }, s -> com.clau.catenary.speed.SpeedUnit.shown((s + 1) * SPEED_STEP)).onlyWhen(() -> message == FixedMessage.SPEED && sign == null));
        behaviours.add(modeMenu(2, -1));
    }

    private int menus() {
        return message == FixedMessage.SPEED && sign == null ? 3 : 2;
    }

    private ChoiceMenu<BaliseMode> modeMenu(int id, int slots) {
        return new ChoiceMenu<>("powergrid_catenary.menu.balise_mode", this, MODE_MENU, id,
                new MenuSlot(() -> slots > 0 ? slots - 1 : menus() - 1, slots > 0 ? () -> slots : this::menus),
                () -> Arrays.asList(BaliseMode.values()), () -> mode, m -> {
            mode = m;
            notifyUpdate();
        });
    }

    public BaliseMode mode() {
        return mode;
    }

    @Override
    public Boolean link(BlockPos pos, net.minecraft.world.level.block.entity.BlockEntity other) {
        if (!(other instanceof com.clau.catenary.speed.SpeedSign) || switchable())
            return null;
        sign = pos.equals(sign) ? null : pos.immutable();
        if (sign != null)
            message = FixedMessage.SPEED;
        notifyUpdate();
        return sign != null;
    }

    /** The sign it is linked to, if it is still there. */
    public com.clau.catenary.speed.SpeedSign sign() {
        return sign != null && level != null && level.isLoaded(sign) && level.getBlockEntity(sign) instanceof com.clau.catenary.speed.SpeedSign s ? s : null;
    }

    public BlockPos signPos() {
        return sign;
    }

    /** Where trains pass over it, in the world; {@code null} if it is on no track. */
    public net.minecraft.world.phys.Vec3 spot() {
        return spot;
    }

    /** The way a train has to go over it to take its message. */
    public net.minecraft.world.phys.Vec3 facing() {
        return facing;
    }

    private void locate() {
        spot = facing = null;
        if (edgePoint == null || !edgePoint.hasValidTrack())
            return;
        var location = edgePoint.determineGraphLocation();
        if (location == null)
            return;
        var graph = location.graph;
        var first = graph.locateNode(location.edge.getFirst());
        var second = graph.locateNode(location.edge.getSecond());
        if (first == null || second == null)
            return;
        var edge = graph.getConnectionsFrom(first).get(second);
        if (edge == null)
            return;
        double t = Math.clamp(location.position / Math.max(edge.getLength(), 1e-6), 0, 1);
        spot = edge.getPosition(graph, t);
        // As Create does for its signals: the arrow on the track shows the way the trains go that take it.
        var along = edge.getDirectionAt(location.position);
        facing = edgePoint.getTargetDirection() == net.minecraft.core.Direction.AxisDirection.POSITIVE ? along : along.reverse();
    }

    @Override
    public void initialize() {
        super.initialize();
        ControlNetworks.join(this);
    }

    @Override
    public void invalidate() {
        super.invalidate();
        ControlNetworks.leave(this);
    }

    /** What it says now. */
    public Telegram telegram() {
        if (switchable())
            return Telegram.ofLeu(code).acting(mode == BaliseMode.ACT);
        var linked = sign();
        int kmh = linked != null ? linked.forTrains() : (speed + 1) * SPEED_STEP;
        return new Telegram(message.kind, message == FixedMessage.SPEED ? kmh : 0, mode == BaliseMode.ACT);
    }

    @Override
    public void tick() {
        super.tick();
        if (level.isClientSide)
            return;
        var point = edgePoint.getEdgePoint();
        if (point != null)
            point.telegram = telegram();
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        if (level.isClientSide)
            return;
        locate();
        if (spot != null)
            com.clau.catenary.onboard.Balises.put(level, worldPosition, spot);
        else
            com.clau.catenary.onboard.Balises.remove(level, worldPosition);
        if (switchable() || sign != null)
            sendData();
    }

    @Override
    public void remove() {
        super.remove();
        if (level != null && !level.isClientSide)
            com.clau.catenary.onboard.Balises.remove(level, worldPosition);
    }

    @Override
    public int[] controlTerminals() {
        return switchable() ? BaliseBlock.CONTROL : BaliseBlock.NONE;
    }

    @Override
    public void emit(int terminal, int[] channels) {
    }

    @Override
    public void receive(int terminal, int[] channels, int members) {
        code = channels[channel];
        wired = members > 1;
    }

    @Override
    protected AABB createRenderBoundingBox() {
        // The balises are drawn on the track, which may be some blocks away.
        return new AABB(worldPosition).inflate(24);
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putString("Message", message.name());
        tag.putInt("Speed", speed);
        tag.putInt("Channel", channel);
        tag.putString("Mode", mode.name());
        if (sign != null)
            tag.put("Sign", net.minecraft.nbt.NbtUtils.writeBlockPos(sign));
        if (clientPacket) {
            tag.putInt("Code", code);
            tag.putBoolean("Wired", wired);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        message = Arrays.stream(FixedMessage.values()).filter(m -> m.name().equals(tag.getString("Message"))).findAny().orElse(FixedMessage.SPEED);
        speed = tag.contains("Speed") ? Math.clamp(tag.getInt("Speed"), 0, SPEED_STEPS - 1) : 7;
        channel = tag.contains("Channel") ? Math.clamp(tag.getInt("Channel"), 0, 15) : 1;
        mode = tag.getString("Mode").equals(BaliseMode.INFORM.name()) ? BaliseMode.INFORM : BaliseMode.ACT;
        sign = tag.contains("Sign") ? net.minecraft.nbt.NbtUtils.readBlockPos(tag, "Sign").orElse(null) : null;
        if (clientPacket) {
            code = tag.getInt("Code");
            wired = tag.getBoolean("Wired");
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(telegram().describe()).withStyle(ChatFormatting.AQUA));
        if (!edgePoint.hasValidTrack())
            tooltip.add(line("no_track").withStyle(ChatFormatting.RED));
        if (sign != null)
            tooltip.add(line(sign() != null ? "linked_sign" : "lost_sign").withStyle(sign() != null ? ChatFormatting.GRAY : ChatFormatting.RED));
        if (switchable()) {
            if (!wired)
                tooltip.add(line("no_cable").withStyle(ChatFormatting.GOLD));
            else if (code == 0)
                tooltip.add(line("no_leu").withStyle(ChatFormatting.GOLD));
            tooltip.add(line("channel", channel + 1).withStyle(ChatFormatting.DARK_GRAY));
        }
        return true;
    }

    private static net.minecraft.network.chat.MutableComponent line(String key, Object... args) {
        return Component.literal("     ").append(Component.translatable("powergrid_catenary.balise." + key, args));
    }
}
