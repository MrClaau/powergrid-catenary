package com.clau.catenary.interlocking;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.signal.LineSignalBlockEntity;
import com.clau.catenary.signal.LinesideBlockEntity;
import com.simibubi.create.Create;
import com.simibubi.create.content.trains.graph.TrackNode;
import com.simibubi.create.content.trains.signal.SignalBoundary;
import com.simibubi.create.content.trains.signal.SignalEdgeGroup;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * See {@link CabinetBlock}. Its signals are the ones joined to it by cable; it surveys the track from each of them to
 * find the routes they can give, with the switch machines on the way, and sets the ones it is asked for: one at a time
 * where they share a block of track or a switch, the switches first, the signal last. A route is used up once a train
 * goes in, and given back once the train has left it.
 *
 * Each of its signals works by hand or on its own. By hand it stays at stop until someone sets a route from it on the
 * track diagram; on its own the cabinet sets one when a train comes to it, first come first served, by the straightest
 * way that is free and does not end behind another train.
 */
public class CabinetBlockEntity extends LinesideBlockEntity {
    /** How many signals one manager works at most. */
    public static final int MOST = 24;
    private static final int SURVEY = 40, LOOK = 5;
    /** How often it looks up what is joined to it, and how long a signal can be off its cable before it is let go, in ticks. */
    private static final int LOOK_UP = 10, LET_GO = 100;
    /** How near a train has to be for its route to be set on its own, in blocks, and how long after it is gone the route is kept, in ticks. */
    private static final double APPROACH = 256;
    private static final int GONE = 60;

    /** The cabinets that are loaded, so that two of them never give the same track away. */
    private static final Map<Level, Set<CabinetBlockEntity>> LOADED = new java.util.WeakHashMap<>();

    /** Where a route is. */
    public enum State {
        /** Not asked for. */
        IDLE,
        /** Asked for, but another one has a block or a switch of it. */
        WAITING,
        /** The switches are moving. */
        SETTING,
        /** Set: the signal shows proceed when the block is free. */
        SET,
        /** A train went in: the signal is at stop again, and the route is held until the train has left it. */
        USED
    }

    private final List<BlockPos> signals = new ArrayList<>(), machines = new ArrayList<>();
    private List<Survey.Plan> plans = List.of();
    /** The routes asked for, by {@link Survey.Plan#key()}, in the order they were asked for. */
    private final List<String> asked = new ArrayList<>();
    private final Map<String, State> states = new HashMap<>();
    /** The routes whose first block was seen free since they were set: a train that comes in after uses them up. */
    private final Set<String> seenFree = new HashSet<>();
    /** The signals that work on their own, and those of them that a train comes to, since when and until when it was seen. */
    private final Set<BlockPos> automatic = new java.util.LinkedHashSet<>();
    private final Map<BlockPos, long[]> approached = new java.util.LinkedHashMap<>();
    /** The routes that were set without anyone asking: they are given back if the train goes elsewhere. */
    private final Set<String> onItsOwn = new HashSet<>();
    /** What its routes have now. */
    private final Set<UUID> heldGroups = new HashSet<>();
    private final Set<BlockPos> heldMachines = new HashSet<>();
    /** For how long each of its signals has not been found on its cable. */
    private final Map<BlockPos, Integer> missing = new HashMap<>();
    private int age;
    private boolean resurvey = true;
    /** On the client, for the goggles. */
    private int routeCount, routesSet;

    public CabinetBlockEntity(BlockPos pos, BlockState state) {
        super(PowerGridCatenary.CABINET_BE.get(), pos, state);
    }

    @Override
    protected float watts() {
        return 40;
    }

    @Override
    protected int terminals() {
        return 4;
    }

    /** Nothing goes over its cables: they only tell what is joined to it. */
    @Override
    public int[] controlTerminals() {
        return CabinetBlock.CONTROL;
    }

    @Override
    public void emit(int terminal, int[] channels) {
    }

    @Override
    public void receive(int terminal, int[] channels, int members) {
    }

    @Override
    public void initialize() {
        super.initialize();
        if (!level.isClientSide)
            LOADED.computeIfAbsent(level, l -> new java.util.LinkedHashSet<>()).add(this);
    }

    @Override
    public void invalidate() {
        super.invalidate();
        if (level != null && LOADED.containsKey(level))
            LOADED.get(level).remove(this);
    }

    /** The cabinets of a level that are loaded now. */
    public static List<CabinetBlockEntity> loaded(Level level) {
        return List.copyOf(LOADED.getOrDefault(level, Set.of()));
    }

    /** Whether a route of some cabinet other than {@code asking} has a block of track. */
    public static boolean claimed(Level level, UUID group, CabinetBlockEntity asking) {
        for (var cabinet : LOADED.getOrDefault(level, Set.of()))
            if (cabinet != asking && cabinet.heldGroups.contains(group))
                return true;
        return false;
    }

    private boolean machineClaimed(BlockPos machine) {
        for (var cabinet : LOADED.getOrDefault(level, Set.of()))
            if (cabinet != this && cabinet.heldMachines.contains(machine))
                return true;
        return false;
    }

    // --- What the signals and switches ask ---

    /** Whether the signal at {@code pos} may show proceed: a route from it is set. */
    public boolean allows(BlockPos pos) {
        if (!powered())
            return false;
        for (Survey.Plan plan : plans)
            if (plan.origin().equals(pos) && states.get(plan.key()) == State.SET)
                return true;
        return false;
    }

    // --- Asking for routes ---

    /** The routes it found. */
    public List<Survey.Plan> plans() {
        return plans;
    }

    public State state(int index) {
        return index < 0 || index >= plans.size() ? State.IDLE : states.getOrDefault(plans.get(index).key(), State.IDLE);
    }

    /** Asks for a route, or gives it back if it was asked for and no train has gone in yet. */
    public void toggle(int index) {
        if (index < 0 || index >= plans.size())
            return;
        toggle(plans.get(index).key());
    }

    /** The same, for whoever knows the route by its key. Taking back the route of an automatic signal takes it in hand. */
    public void toggle(String key) {
        Survey.Plan plan = plans.stream().filter(p -> p.key().equals(key)).findFirst().orElse(null);
        if (plan == null)
            return;
        if (!asked.contains(key)) {
            // One route at a time from a signal: another one that was asked for and not used yet gives way.
            for (Survey.Plan other : plans)
                if (other.origin().equals(plan.origin()) && asked.contains(other.key()))
                    cancel(other.key());
            ask(key);
        } else if (states.get(key) != State.USED) {
            cancel(key);
            automatic(plan.origin(), false);
        }
    }

    private void ask(String key) {
        if (!asked.contains(key)) {
            asked.add(key);
            states.put(key, State.WAITING);
            notifyUpdate();
        }
    }

    private void cancel(String key) {
        if (states.get(key) == State.USED)
            return;
        asked.remove(key);
        states.remove(key);
        seenFree.remove(key);
        onItsOwn.remove(key);
        notifyUpdate();
    }

    public boolean automatic(BlockPos signal) {
        return automatic.contains(signal);
    }

    /** Lets a signal of it work on its own, or takes it in hand: then what was set for no one is given back. */
    public void automatic(BlockPos signal, boolean on) {
        if (!signals.contains(signal) || on == automatic.contains(signal))
            return;
        if (on)
            automatic.add(signal.immutable());
        else {
            automatic.remove(signal);
            approached.remove(signal);
            for (Survey.Plan plan : plans)
                if (plan.origin().equals(signal) && onItsOwn.contains(plan.key()))
                    cancel(plan.key());
        }
        notifyUpdate();
    }

    public void automatic(boolean on) {
        for (BlockPos signal : List.copyOf(signals))
            automatic(signal, on);
    }

    // --- Working ---

    @Override
    public void tick() {
        super.tick();
        if (level.isClientSide)
            return;
        ++age;
        if (age % LOOK_UP == 0) {
            members();
            light();
        }
        if (resurvey || age % SURVEY == 0) {
            survey();
            resurvey = false;
        }
        boolean changed = false;
        heldGroups.clear();
        heldMachines.clear();
        // The routes in use hold what they have first; the others get it in the order they were asked for.
        List<Survey.Plan> order = new ArrayList<>();
        for (State first : new State[]{State.USED, State.SET, State.SETTING, State.WAITING})
            for (String key : asked)
                if (states.get(key) == first)
                    plans.stream().filter(p -> p.key().equals(key)).findFirst().ifPresent(order::add);
        for (Survey.Plan plan : order) {
            String key = plan.key();
            State was = states.get(key), now = was;
            SignalBoundary boundary = boundaryOf(plan.origin());
            boolean conflict = conflicts(plan);
            if (was == State.USED) {
                hold(plan);
                if (plan.groups().stream().noneMatch(g -> taken(g, boundary))) {
                    asked.remove(key);
                    states.remove(key);
                    seenFree.remove(key);
                    onItsOwn.remove(key);
                    changed = true;
                    continue;
                }
            } else if (conflict || !powered()) {
                now = State.WAITING;
            } else {
                hold(plan);
                now = plan.needs().stream().allMatch(this::inPlace) ? State.SET : State.SETTING;
                if (now == State.SET) {
                    boolean firstTaken = taken(plan.entry(), boundary);
                    if (!firstTaken)
                        seenFree.add(key);
                    else if (seenFree.contains(key))
                        now = State.USED;
                } else
                    seenFree.remove(key);
            }
            if (now != State.WAITING) {
                heldGroups.addAll(crossing(plan.groups()));
                plan.needs().forEach(n -> heldMachines.add(n.machine()));
            }
            if (now != was) {
                states.put(key, now);
                changed = true;
            }
        }
        if (powered() && age % LOOK == 0)
            workOnItsOwn();
        if (changed)
            notifyUpdate();
    }

    /** Whether a route has to wait for another one: they share a block, or blocks that cross, or a switch. */
    private boolean conflicts(Survey.Plan plan) {
        for (UUID group : crossing(plan.groups()))
            if (heldGroups.contains(group) || claimed(level, group, this))
                return true;
        for (Survey.Need need : plan.needs())
            if (heldMachines.contains(need.machine()) || machineClaimed(need.machine()))
                return true;
        return false;
    }

    /** The blocks, and the ones whose tracks cross them. */
    private static Set<UUID> crossing(Set<UUID> groups) {
        Set<UUID> all = new HashSet<>(groups);
        for (UUID id : groups) {
            SignalEdgeGroup group = Create.RAILWAYS.signalEdgeGroups.get(id);
            if (group != null && !group.intersecting.isEmpty())
                for (SignalEdgeGroup other : group.intersectingResolved)
                    all.add(other.id);
        }
        return all;
    }

    /** Sets routes for the trains that come to the signals that work on their own, the train that came first before the others. */
    private void workOnItsOwn() {
        long now = level.getGameTime();
        for (Traffic.Sight train : Traffic.of((net.minecraft.server.level.ServerLevel) level))
            for (Traffic.Ahead ahead : train.ahead())
                if (ahead.distance() <= APPROACH && automatic.contains(ahead.signal()))
                    approached.computeIfAbsent(ahead.signal().immutable(), p -> new long[2])[1] = now;
        approached.values().removeIf(seen -> now - seen[1] > GONE || seen[1] > now);
        for (BlockPos signal : List.copyOf(automatic)) {
            Survey.Plan set = plans.stream().filter(p -> p.origin().equals(signal) && asked.contains(p.key())).findFirst().orElse(null);
            if (!approached.containsKey(signal)) {
                // The train turned back or was taken away: the track is for others again.
                if (set != null && onItsOwn.contains(set.key()))
                    cancel(set.key());
            } else if (set != null && onItsOwn.contains(set.key()) && states.get(set.key()) != State.USED && !free(set, true)) {
                Survey.Plan other = way(signal);
                if (other != null && other != set) {
                    cancel(set.key());
                    askOnItsOwn(other);
                }
            }
        }
        for (BlockPos signal : List.copyOf(approached.keySet())) {
            if (plans.stream().anyMatch(p -> p.origin().equals(signal) && asked.contains(p.key())))
                continue;
            Survey.Plan way = way(signal);
            if (way != null)
                askOnItsOwn(way);
        }
    }

    private void askOnItsOwn(Survey.Plan plan) {
        ask(plan.key());
        onItsOwn.add(plan.key());
        // It has its track from now on, for the next train that is looked at.
        heldGroups.addAll(crossing(plan.groups()));
        plan.needs().forEach(n -> heldMachines.add(n.machine()));
    }

    /**
     * The way on from a signal that is free now: first one that the train can go on from, so that it is not sent to stand
     * behind another one, then through the fewest switches set aside, and then the shortest.
     */
    private Survey.Plan way(BlockPos signal) {
        return plans.stream().filter(p -> p.origin().equals(signal) && free(p, false))
                .min(java.util.Comparator.<Survey.Plan, Boolean>comparing(p -> occupied(p.beyond())).thenComparingLong(p -> p.needs().stream().filter(n -> n.setting() == Route.Setting.REVERSE).count())
                        .thenComparingDouble(Survey.Plan::length)).orElse(null);
    }

    private static boolean occupied(UUID group) {
        return group != null && TrackPlan.occupied(group);
    }

    private boolean free(Survey.Plan plan, boolean itsOwn) {
        SignalBoundary boundary = boundaryOf(plan.origin());
        return (itsOwn ? states.get(plan.key()) != State.WAITING : !conflicts(plan)) && plan.groups().stream().noneMatch(g -> taken(g, boundary));
    }

    private SignalBoundary boundaryOf(BlockPos signal) {
        return level.getBlockEntity(signal) instanceof LineSignalBlockEntity be ? be.edgePoint.getEdgePoint() : null;
    }

    private static boolean taken(UUID group, SignalBoundary boundary) {
        if (group == null)
            return false;
        SignalEdgeGroup edgeGroup = Create.RAILWAYS.signalEdgeGroups.get(group);
        return edgeGroup != null && boundary != null && edgeGroup.isOccupiedUnless(boundary);
    }

    private void hold(Survey.Plan plan) {
        for (Survey.Need need : plan.needs())
            if (level.getBlockEntity(need.machine()) instanceof PointMachineBlockEntity machine)
                machine.command(need.setting());
    }

    private boolean inPlace(Survey.Need need) {
        return level.getBlockEntity(need.machine()) instanceof PointMachineBlockEntity machine && machine.powered()
                && !machine.moving() && machine.position() == need.setting() && machine.route() != Route.OFF;
    }

    /** Finds the routes again: the track or the switches may have changed. */
    private void survey() {
        Map<TrackNode, PointMachineBlockEntity> forks = new HashMap<>();
        for (BlockPos pos : Points.machines(level))
            if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof PointMachineBlockEntity machine && machine.junction() != null)
                forks.put(machine.junction().fork(), machine);
        List<Survey.Plan> found = new ArrayList<>();
        for (BlockPos pos : signals)
            found.addAll(survey(pos, forks));
        // The switch machines on the way of its routes are its own.
        Set<BlockPos> used = new HashSet<>();
        found.forEach(p -> p.needs().forEach(n -> used.add(n.machine())));
        List<BlockPos> onTheWay = sorted(used);
        boolean others = !onTheWay.equals(machines);
        if (others) {
            machines.clear();
            machines.addAll(onTheWay);
        }
        boolean same = found.size() == plans.size();
        for (int i = 0; same && i < found.size(); i++)
            same = found.get(i).key().equals(plans.get(i).key()) && java.util.Objects.equals(found.get(i).destination(), plans.get(i).destination());
        plans = found;
        // A route that is no longer there cannot be asked for, unless a train is in it.
        Set<String> keys = new HashSet<>();
        found.forEach(p -> keys.add(p.key()));
        boolean dropped = asked.removeIf(k -> !keys.contains(k) && states.get(k) != State.USED);
        states.keySet().removeIf(k -> !asked.contains(k));
        if (!same || dropped || others)
            notifyUpdate();
    }

    /** Looks for its routes at once, after what it works has changed. */
    void refresh() {
        if (resurvey) {
            survey();
            resurvey = false;
        }
    }

    private List<Survey.Plan> survey(BlockPos pos, Map<TrackNode, PointMachineBlockEntity> forks) {
        if (!level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof LineSignalBlockEntity signal) || !signal.edgePoint.hasValidTrack())
            return List.of();
        SignalBoundary own = signal.edgePoint.getEdgePoint();
        var location = signal.edgePoint.determineGraphLocation();
        if (own == null || location == null)
            return List.of();
        TrackNode from = location.graph.locateNode(location.edge.getFirst()), to = location.graph.locateNode(location.edge.getSecond());
        return from == null || to == null ? List.of() : Survey.from(level, pos, location.graph, from, to, location.position, own, forks);
    }

    // --- What is joined to it ---

    /**
     * Takes the signals whose yellow terminal is joined to its own, by a control cable of this mod, with antennas
     * by the track that talk to each other on the way or without, or over a wired network of CC:Tweaked, and lets go
     * of those that no longer are. One that is not loaded is kept: its cable cannot be seen.
     */
    private void members() {
        Set<BlockPos> wired = new HashSet<>();
        for (var joined : com.clau.catenary.control.ControlNetworks.joined(level, worldPosition, CabinetBlock.SIGNALS))
            if (joined.block() instanceof LineSignalBlockEntity && joined.terminal() == com.clau.catenary.signal.LineSignalBlock.MANAGER)
                wired.add(joined.block().getBlockPos());
        for (BlockEntity seen : com.clau.catenary.control.WiredLink.seen(this))
            if (seen instanceof LineSignalBlockEntity)
                wired.add(seen.getBlockPos());
        // A radio link that goes on through an antenna whose chunk is not loaded cannot be followed: what was at the
        // far end of it is kept until that antenna can be asked again.
        boolean blind = false;
        for (var antenna : antennas())
            blind |= antenna.awaiting();
        boolean changed = false;
        for (BlockPos pos : sorted(wired)) {
            if (signals.contains(pos) || signals.size() >= MOST || !(level.getBlockEntity(pos) instanceof LineSignalBlockEntity signal))
                continue;
            // Joined to two managers at once, the one that had it keeps it.
            BlockPos has = signal.cabinet();
            if (has != null && !has.equals(worldPosition) && level.isLoaded(has) && level.getBlockEntity(has) instanceof CabinetBlockEntity other && other.signals.contains(pos))
                continue;
            take(signal);
            changed = true;
        }
        for (BlockPos pos : List.copyOf(signals)) {
            if (wired.contains(pos) || !level.isLoaded(pos) || blind)
                missing.remove(pos);
            else if (missing.merge(pos, LOOK_UP, Integer::sum) >= LET_GO) {
                drop(pos);
                changed = true;
            }
        }
        if (changed) {
            resurvey = true;
            notifyUpdate();
        }
    }

    private static List<BlockPos> sorted(java.util.Collection<BlockPos> list) {
        return list.stream().sorted(java.util.Comparator.<BlockPos>comparingInt(net.minecraft.core.Vec3i::getX).thenComparingInt(net.minecraft.core.Vec3i::getZ)
                .thenComparingInt(net.minecraft.core.Vec3i::getY)).toList();
    }

    /** A signal it takes goes on working on its own, so that nothing stops for it until someone takes it in hand. */
    private void take(LineSignalBlockEntity signal) {
        BlockPos pos = signal.getBlockPos().immutable();
        if (!signals.contains(pos))
            signals.add(pos);
        automatic.add(pos);
        missing.remove(pos);
        signal.managedBy(worldPosition);
    }

    private void drop(BlockPos pos) {
        signals.remove(pos);
        missing.remove(pos);
        automatic.remove(pos);
        approached.remove(pos);
        for (Survey.Plan plan : plans)
            if (plan.origin().equals(pos))
                cancel(plan.key());
        if (level.getBlockEntity(pos) instanceof LineSignalBlockEntity signal && worldPosition.equals(signal.cabinet()))
            signal.managedBy(null);
    }

    /** Its lamps are lit while it has its supply, on both of its halves. */
    private void light() {
        boolean lit = powered();
        if (getBlockState().getValue(CabinetBlock.LIT) != lit)
            level.setBlock(worldPosition, getBlockState().setValue(CabinetBlock.LIT, lit), net.minecraft.world.level.block.Block.UPDATE_ALL);
        BlockPos above = worldPosition.above();
        BlockState top = level.getBlockState(above);
        if (top.getBlock() instanceof CabinetTopBlock && top.getValue(CabinetTopBlock.LIT) != lit)
            level.setBlock(above, top.setValue(CabinetTopBlock.LIT, lit), net.minecraft.world.level.block.Block.UPDATE_ALL);
        else if (top.isAir())
            CabinetBlock.placeTop(level, worldPosition, getBlockState());
    }

    /**
     * What a train finds at the end of the route that is set from one of its signals: what the signal there shows, a
     * stop at the end of the track, or {@code null} if no route is set or no one knows.
     */
    public com.clau.catenary.signal.Aspect aheadOf(BlockPos signal) {
        for (Survey.Plan plan : plans)
            if (plan.origin().equals(signal) && states.get(plan.key()) == State.SET) {
                if (plan.destination() == null)
                    return com.clau.catenary.signal.Aspect.STOP;
                return level.isLoaded(plan.destination()) && level.getBlockEntity(plan.destination()) instanceof LineSignalBlockEntity next ? next.aspect() : null;
            }
        return null;
    }

    public List<BlockPos> signals() {
        return signals;
    }

    public List<BlockPos> machines() {
        return machines;
    }

    /**
     * The radio antennas by the track that are joined to it as its signals are, by a control cable to its yellow
     * terminal or over a wired network of CC:Tweaked: what they hear of the trains shows on its diagram.
     */
    public List<com.clau.catenary.radio.TrackAntennaBlockEntity> antennas() {
        List<com.clau.catenary.radio.TrackAntennaBlockEntity> found = new ArrayList<>();
        for (var joined : com.clau.catenary.control.ControlNetworks.joined(level, worldPosition, CabinetBlock.SIGNALS))
            if (joined.block() instanceof com.clau.catenary.radio.TrackAntennaBlockEntity antenna && !found.contains(antenna))
                found.add(antenna);
        for (BlockEntity seen : com.clau.catenary.control.WiredLink.seen(this))
            if (seen instanceof com.clau.catenary.radio.TrackAntennaBlockEntity antenna && !found.contains(antenna))
                found.add(antenna);
        return found;
    }

    @Override
    public void remove() {
        super.remove();
        if (level != null && !level.isClientSide)
            for (BlockPos pos : signals)
                if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof LineSignalBlockEntity signal)
                    signal.managedBy(null);
    }

    // --- Saving and showing ---

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.put("Signals", positions(signals));
        tag.put("Machines", positions(machines));
        ListTag askedTag = new ListTag();
        for (String key : asked) {
            CompoundTag entry = new CompoundTag();
            entry.putString("Key", key);
            entry.putString("State", states.getOrDefault(key, State.WAITING).name());
            entry.putBoolean("OnItsOwn", onItsOwn.contains(key));
            askedTag.add(entry);
        }
        tag.put("Asked", askedTag);
        tag.put("Automatic", positions(List.copyOf(automatic)));
        if (clientPacket) {
            tag.putInt("Routes", plans.size());
            tag.putInt("Set", (int) states.values().stream().filter(st -> st == State.SET || st == State.USED).count());
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        read(tag, "Signals", signals);
        read(tag, "Machines", machines);
        asked.clear();
        states.clear();
        onItsOwn.clear();
        for (Tag t : tag.getList("Asked", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) t;
            String key = entry.getString("Key");
            asked.add(key);
            states.put(key, state(entry.getString("State")));
            if (entry.getBoolean("OnItsOwn"))
                onItsOwn.add(key);
        }
        List<BlockPos> own = new ArrayList<>();
        read(tag, "Automatic", own);
        automatic.clear();
        automatic.addAll(own);
        resurvey = true;
        if (clientPacket) {
            routeCount = tag.getInt("Routes");
            routesSet = tag.getInt("Set");
        }
    }

    private static State state(String name) {
        for (State state : State.values())
            if (state.name().equals(name))
                return state;
        return State.WAITING;
    }

    private static ListTag positions(List<BlockPos> list) {
        ListTag out = new ListTag();
        for (BlockPos pos : list) {
            CompoundTag entry = new CompoundTag();
            entry.put("Pos", NbtUtils.writeBlockPos(pos));
            out.add(entry);
        }
        return out;
    }

    private static void read(CompoundTag tag, String name, List<BlockPos> into) {
        into.clear();
        for (Tag t : tag.getList(name, Tag.TAG_COMPOUND))
            NbtUtils.readBlockPos((CompoundTag) t, "Pos").ifPresent(into::add);
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        if (!level.isClientSide)
            sendData();
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        supplyTooltip(tooltip);
        if (signals.isEmpty())
            tooltip.add(cabinet("no_signals").withStyle(ChatFormatting.GOLD));
        tooltip.add(cabinet("objects", signals.size(), machines.size()).withStyle(ChatFormatting.GRAY));
        tooltip.add(cabinet("routes", routeCount, routesSet).withStyle(ChatFormatting.AQUA));
        tooltip.add(cabinet("working", automatic.size(), signals.size() - automatic.size()).withStyle(ChatFormatting.GRAY));
        tooltip.add(cabinet("open").withStyle(ChatFormatting.DARK_GRAY));
        return true;
    }

    private static net.minecraft.network.chat.MutableComponent cabinet(String key, Object... args) {
        return Component.literal("     ").append(Component.translatable("powergrid_catenary.cabinet." + key, args));
    }
}
