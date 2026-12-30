package com.clau.catenary.interlocking;

import com.clau.catenary.interlocking.CabinetBlockEntity.State;
import com.clau.catenary.signal.Aspect;
import com.clau.catenary.signal.LineSignalBlockEntity;
import com.simibubi.create.Create;
import com.simibubi.create.content.trains.graph.TrackNode;
import com.simibubi.create.content.trains.signal.SignalBlockEntity.SignalState;
import com.simibubi.create.content.trains.signal.SignalBoundary;
import com.simibubi.create.content.trains.signal.SignalEdgeGroup;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The working of a signal manager. Its signals are the ones joined to its block by cable; it surveys the track from
 * each of them to find the routes they can give, with the switch machines on the way, and sets the ones it is asked for:
 * one at a time where they share a block of track or a switch, the switches first, the signal last. A route is used up
 * once a train goes in, and given back once the train has left it.
 * <p>
 * Each of its signals works by hand or on its own. By hand it stays at stop until someone sets a route from it on the
 * track diagram; on its own the manager sets one when a train comes to it, first come first served, by the straightest
 * way that is free and does not end behind another train.
 * <p>
 * It is kept with the world and not in the block, and it works on the track graph of Create and not on the blocks of
 * its signals and switches: a signal is held or let go on its boundary, a switch is thrown on its mark. The graph is
 * whole whatever chunks are loaded, and the trains go on running on it with nobody near, so the manager goes on working
 * too, by hand from a desk or on its own: with its own chunk loaded or not, and those of its signals or not.
 */
public final class Interlocking {
    /** How many signals one manager works at most. */
    public static final int MOST = 24;
    private static final int SURVEY = 40, LOOK = 5;
    /** How near a train has to be for its route to be set on its own, in blocks, and how long after it is gone the route is kept, in ticks. */
    private static final double APPROACH = 256;
    private static final int GONE = 60;
    /** How long after the block of a signal last told, the signal is still left to its block, in ticks. */
    private static final int HEARD = 2;

    private final Interlockings home;
    private final BlockPos pos;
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
    /** Its signals that had no supply, and those that redstone held, when their blocks last told. */
    private final Set<BlockPos> unlit = new HashSet<>(), forced = new HashSet<>();
    /** When the block of each signal last told. */
    private final Map<BlockPos, Long> heard = new HashMap<>();
    /** Where its signals are on the track, and the switch machines of the level, as last looked up. */
    private final Map<BlockPos, Marks.Signal> marks = new HashMap<>();
    private Map<BlockPos, Marks.Machine> forks = Map.of();
    /** Whether its block had its supply when it last worked. */
    private boolean powered;
    /** When its block last worked it, and when it last worked at all. */
    private long byBlock = Long.MIN_VALUE, worked = Long.MIN_VALUE;
    private int age, version, strikes;
    /** The signals that were looked for on the track since the last survey and are not there. */
    private final Set<BlockPos> notFound = new HashSet<>();
    private boolean resurvey = true;

    Interlocking(Interlockings home, BlockPos pos) {
        this.home = home;
        this.pos = pos.immutable();
    }

    public BlockPos pos() {
        return pos;
    }

    private ServerLevel level() {
        return home.level();
    }

    private void changed() {
        version++;
        home.setDirty();
    }

    /** Goes up whenever something that its block shows has changed. */
    int version() {
        return version;
    }

    // --- What its block tells ---

    /** From its block, every tick that it is loaded: whether it has its supply. */
    void power(boolean on, long now) {
        byBlock = now;
        strikes = 0;
        if (powered != on) {
            powered = on;
            changed();
        }
    }

    public boolean powered() {
        return powered;
    }

    /** Whether its block is not working it: its chunk is not loaded. */
    boolean away(long now) {
        return now < byBlock || now - byBlock > 1;
    }

    /** Counts one more time that its block was looked for where it should be, and was not there. */
    int strike() {
        return ++strikes;
    }

    // --- What the signals and switches ask ---

    /** Whether the signal at {@code pos} may show proceed: a route from it is set. */
    public boolean allows(BlockPos pos) {
        if (!powered)
            return false;
        for (Survey.Plan plan : plans)
            if (plan.origin().equals(pos) && states.get(plan.key()) == State.SET)
                return true;
        return false;
    }

    /** From the block of one of its signals, every tick that it is loaded: whether it has its supply, and whether redstone holds it. */
    public void told(BlockPos signal, boolean lit, boolean held, long now) {
        if (!signals.contains(signal))
            return;
        heard.put(signal, now);
        boolean change = lit ? unlit.remove(signal) : unlit.add(signal.immutable());
        change |= held ? forced.add(signal.immutable()) : forced.remove(signal);
        if (change)
            home.setDirty();
    }

    public boolean has(BlockPos signal) {
        return signals.contains(signal);
    }

    /**
     * What a train finds at the end of the route that is set from one of its signals: what the signal there shows, a
     * stop at the end of the track, or {@code null} if no route is set or no one knows.
     */
    public Aspect aheadOf(BlockPos signal) {
        for (Survey.Plan plan : plans)
            if (plan.origin().equals(signal) && states.get(plan.key()) == State.SET)
                return plan.destination() == null ? Aspect.STOP : shown(plan.destination(), false);
        return null;
    }

    /**
     * What a signal shows: its block says so if its chunk is loaded, and if not, and it is one of its own, what the
     * track and its own routes make of it. {@code null} if no one knows.
     */
    public Aspect shown(BlockPos signal) {
        return shown(signal, true);
    }

    private Aspect shown(BlockPos signal, boolean far) {
        ServerLevel level = level();
        boolean own = signals.contains(signal);
        // Its block tells while it works. One of its own whose block does not, shows what it showed last: not that.
        if ((!own || fresh(signal, level.getGameTime())) && level.isLoaded(signal) && level.getBlockEntity(signal) instanceof LineSignalBlockEntity block)
            return block.aspect();
        if (!own) {
            Interlocking other = home.managing(signal);
            if (other != null && other != this)
                return other.shown(signal, false);
            // No manager has it: the track still tells whether it is at stop.
            Marks.Signal mark = locate(signal);
            SignalState state = mark == null ? null : mark.boundary().getStateFor(signal);
            return state == null ? null : state == SignalState.RED || state == SignalState.INVALID ? Aspect.STOP : state == SignalState.YELLOW ? Aspect.CAUTION : Aspect.CLEAR;
        }
        Marks.Signal mark = mark(signal);
        if (mark == null)
            return null;
        if (unlit.contains(signal))
            return Aspect.OFF;
        SignalState state = mark.boundary().getStateFor(signal);
        if (state == null || state == SignalState.RED || state == SignalState.INVALID || forced.contains(signal) || !allows(signal))
            return Aspect.STOP;
        if (state == SignalState.YELLOW)
            return Aspect.CAUTION;
        if (far) {
            Aspect next = aheadOf(signal);
            if (next == Aspect.STOP || next == Aspect.OFF)
                return Aspect.CAUTION;
        }
        return Aspect.CLEAR;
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
            changed();
        }
    }

    private void cancel(String key) {
        if (states.get(key) == State.USED)
            return;
        asked.remove(key);
        states.remove(key);
        seenFree.remove(key);
        onItsOwn.remove(key);
        changed();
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
        changed();
    }

    public void automatic(boolean on) {
        for (BlockPos signal : List.copyOf(signals))
            automatic(signal, on);
    }

    public int automaticCount() {
        return automatic.size();
    }

    public int routesSet() {
        return (int) states.values().stream().filter(st -> st == State.SET || st == State.USED).count();
    }

    // --- Working ---

    /** Once a tick, from its block while its chunk is loaded and from the level while it is not. */
    void work() {
        ServerLevel level = level();
        long now = level.getGameTime();
        if (worked == now)
            return;
        worked = now;
        ++age;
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
            State was = states.get(key), next = was;
            SignalBoundary boundary = boundaryOf(plan.origin());
            boolean conflict = conflicts(plan);
            if (was == State.USED) {
                hold(plan, now);
                if (plan.groups().stream().noneMatch(g -> taken(g, boundary))) {
                    asked.remove(key);
                    states.remove(key);
                    seenFree.remove(key);
                    onItsOwn.remove(key);
                    changed = true;
                    continue;
                }
            } else if (conflict || !powered) {
                next = State.WAITING;
            } else {
                hold(plan, now);
                next = plan.needs().stream().allMatch(this::inPlace) ? State.SET : State.SETTING;
                if (next == State.SET) {
                    boolean firstTaken = taken(plan.entry(), boundary);
                    if (!firstTaken)
                        seenFree.add(key);
                    else if (seenFree.contains(key))
                        next = State.USED;
                } else
                    seenFree.remove(key);
            }
            if (next != State.WAITING) {
                heldGroups.addAll(crossing(plan.groups()));
                plan.needs().forEach(n -> heldMachines.add(n.machine()));
            }
            if (next != was) {
                states.put(key, next);
                changed = true;
            }
        }
        if (powered && age % LOOK == 0)
            workOnItsOwn();
        if (changed)
            changed();
        tellSignals(now);
    }

    /**
     * Holds or lets go, on the track, each of its signals whose block is not doing so itself because its chunk is not
     * loaded: the trains that run there find it as its block would show it.
     */
    private void tellSignals(long now) {
        for (BlockPos signal : signals) {
            if (fresh(signal, now))
                continue;
            Marks.Signal mark = mark(signal);
            if (mark == null)
                continue;
            boolean hold = unlit.contains(signal) || forced.contains(signal) || !allows(signal);
            var ours = mark.boundary().blockEntities.get(mark.side());
            if (!Boolean.valueOf(hold).equals(ours.get(signal))) {
                ours.put(signal, hold);
                Create.RAILWAYS.markTracksDirty();
            }
        }
    }

    /** Whether the block of a signal is working: it told a moment ago. */
    private boolean fresh(BlockPos signal, long now) {
        Long last = heard.get(signal);
        return last != null && now >= last && now - last <= HEARD;
    }

    /** Where a signal is on the track, also one that is not its own; one that is not there is looked for once between two surveys. */
    private Marks.Signal locate(BlockPos signal) {
        Marks.Signal mark = marks.get(signal);
        if (mark != null && mark.holds(signal))
            return mark;
        marks.remove(signal);
        if (!notFound.add(signal.immutable()))
            return null;
        mark = Marks.signal(level(), signal);
        if (mark != null) {
            marks.put(signal.immutable(), mark);
            notFound.remove(signal);
        }
        return mark;
    }

    boolean holds(UUID group) {
        return heldGroups.contains(group);
    }

    boolean holds(BlockPos machine) {
        return heldMachines.contains(machine);
    }

    /** Whether a route has to wait for another one: they share a block, or blocks that cross, or a switch. */
    private boolean conflicts(Survey.Plan plan) {
        for (UUID group : crossing(plan.groups()))
            if (heldGroups.contains(group) || home.claimed(group, this))
                return true;
        for (Survey.Need need : plan.needs())
            if (heldMachines.contains(need.machine()) || home.machineClaimed(need.machine(), this))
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
        long now = level().getGameTime();
        for (Traffic.Sight train : Traffic.of(level()))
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

    /** Where one of its signals is on the track, or {@code null} if the track has it no more. */
    Marks.Signal mark(BlockPos signal) {
        Marks.Signal mark = marks.get(signal);
        if (mark != null && !mark.holds(signal))
            // The track was changed under it: it is looked for again, and so are its routes.
            resurvey = true;
        return locate(signal);
    }

    /** A switch machine of the level, as it was at the last survey; {@code null} if it has no fork. */
    Marks.Machine fork(BlockPos machine) {
        return forks.get(machine);
    }

    private SignalBoundary boundaryOf(BlockPos signal) {
        Marks.Signal mark = mark(signal);
        return mark == null ? null : mark.boundary();
    }

    private static boolean taken(UUID group, SignalBoundary boundary) {
        if (group == null)
            return false;
        SignalEdgeGroup edgeGroup = Create.RAILWAYS.signalEdgeGroups.get(group);
        return edgeGroup != null && boundary != null && edgeGroup.isOccupiedUnless(boundary);
    }

    private void hold(Survey.Plan plan, long now) {
        for (Survey.Need need : plan.needs()) {
            Marks.Machine machine = forks.get(need.machine());
            if (machine != null)
                machine.point().command(need.setting(), now);
        }
    }

    private boolean inPlace(Survey.Need need) {
        Marks.Machine machine = forks.get(need.machine());
        return machine != null && machine.point().known && machine.point().powered && machine.point().moving == 0 && machine.point().lies == need.setting();
    }

    /** Finds the routes again: the track or the switches may have changed. */
    private void survey() {
        ServerLevel level = level();
        notFound.clear();
        marks.keySet().removeIf(pos -> !signals.contains(pos));
        forks = Marks.machines(level);
        Map<TrackNode, Marks.Machine> byFork = new HashMap<>();
        forks.values().forEach(machine -> byFork.put(machine.junction().fork(), machine));
        List<Survey.Plan> found = new ArrayList<>();
        for (BlockPos signal : signals)
            found.addAll(survey(signal, byFork));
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
            changed();
    }

    /** Looks for its routes at once, after what it works has changed. */
    void refresh() {
        if (resurvey) {
            survey();
            resurvey = false;
        }
    }

    private List<Survey.Plan> survey(BlockPos signal, Map<TrackNode, Marks.Machine> byFork) {
        Marks.Signal mark = Marks.signal(level(), signal);
        if (mark == null) {
            marks.remove(signal);
            return List.of();
        }
        marks.put(signal, mark);
        TrackNode from = mark.from(), to = mark.to();
        double at = Marks.along(mark);
        return from == null || to == null || at < 0 ? List.of() : Survey.from(level(), signal, mark.graph(), from, to, at, mark.boundary(), byFork);
    }

    static List<BlockPos> sorted(java.util.Collection<BlockPos> list) {
        return list.stream().sorted(java.util.Comparator.<BlockPos>comparingInt(net.minecraft.core.Vec3i::getX).thenComparingInt(net.minecraft.core.Vec3i::getZ)
                .thenComparingInt(net.minecraft.core.Vec3i::getY)).toList();
    }

    // --- What is joined to it ---

    /** A signal it takes goes on working on its own, so that nothing stops for it until someone takes it in hand. */
    boolean take(BlockPos signal) {
        if (signals.contains(signal) || signals.size() >= MOST)
            return false;
        signals.add(signal.immutable());
        automatic.add(signal.immutable());
        resurvey = true;
        changed();
        return true;
    }

    /**
     * When it is taken away: on the track each of its signals goes back to what it holds by itself. The block of a
     * signal goes on from there when it is loaded; until then the trains that run there are not kept for a route that
     * no one can set any more.
     */
    void release() {
        for (BlockPos signal : signals)
            release(signal);
    }

    private void release(BlockPos signal) {
        Marks.Signal mark = locate(signal);
        if (mark == null)
            return;
        mark.boundary().blockEntities.get(mark.side()).put(signal, unlit.contains(signal) || forced.contains(signal));
        Create.RAILWAYS.markTracksDirty();
    }

    void drop(BlockPos signal) {
        if (!signals.remove(signal))
            return;
        release(signal);
        automatic.remove(signal);
        approached.remove(signal);
        unlit.remove(signal);
        forced.remove(signal);
        heard.remove(signal);
        marks.remove(signal);
        for (Survey.Plan plan : plans)
            if (plan.origin().equals(signal))
                cancel(plan.key());
        resurvey = true;
        changed();
    }

    public List<BlockPos> signals() {
        return signals;
    }

    public List<BlockPos> machines() {
        return machines;
    }

    // --- Saving ---

    void write(CompoundTag tag) {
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
        tag.put("Unlit", positions(List.copyOf(unlit)));
        tag.put("Forced", positions(List.copyOf(forced)));
        tag.putBoolean("Supplied", powered);
    }

    void read(CompoundTag tag) {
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
        for (var into : List.of(Map.entry("Automatic", automatic), Map.entry("Unlit", unlit), Map.entry("Forced", forced))) {
            List<BlockPos> list = new ArrayList<>();
            read(tag, into.getKey(), list);
            into.getValue().clear();
            into.getValue().addAll(list);
        }
        powered = tag.getBoolean("Supplied");
        resurvey = true;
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
}
