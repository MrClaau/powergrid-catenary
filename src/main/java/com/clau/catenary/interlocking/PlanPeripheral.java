package com.clau.catenary.interlocking;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.signal.LinesideBlockEntity;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.IPeripheral;
import dan200.computercraft.api.peripheral.PeripheralCapability;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Only loaded with CC:Tweaked: a control desk or a signal manager as a computer sees it. It tells the same as the track
 * diagram and works the same, with the names that are on it: signal S1, and the routes from it by their number. Places
 * are in cells of the diagram, which is a drawing of the railway and not a map of it: every section is as long as the
 * others, and track that comes round to itself is cut and laid out straight, with the same name ("portals") at both
 * ends of the cut. A "path" is x, z, x, z and so on, with false twice where it goes over a cut. "pos" is where a thing
 * stands in the world. A train has a "radio" table only while an antenna by the track that is joined to these managers
 * hears it: its "speed", "permitted" (0 without a limit) and "enforced" (-1 if none) in km/h, the "mode" of its EVC, and
 * whether it is "braking" or "warning". With a schedule it has a "service" table: which "stop" of how many "stops" it
 * is on, the station it is "bound" for, and what it is "doing".
 */
public final class PlanPeripheral implements IPeripheral, com.clau.catenary.control.Wired.Ours {
    private final LinesideBlockEntity block;
    private final String type;

    private PlanPeripheral(LinesideBlockEntity block, String type) {
        this.block = block;
        this.type = type;
    }

    public static void register(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(PeripheralCapability.get(), PowerGridCatenary.CONTROL_DESK_BE.get(), (be, side) -> of(be));
        event.registerBlockEntity(PeripheralCapability.get(), PowerGridCatenary.CABINET_BE.get(), (be, side) -> of(be));
        com.clau.catenary.control.Wired.register(event);
    }

    /** A desk or a signal manager as a peripheral, or {@code null} for any other block. */
    public static PlanPeripheral of(net.minecraft.world.level.block.entity.BlockEntity block) {
        return block instanceof ControlDeskBlockEntity desk ? new PlanPeripheral(desk, "railway_control")
                : block instanceof CabinetBlockEntity manager ? new PlanPeripheral(manager, "railway_manager") : null;
    }

    @Override
    public net.minecraft.world.level.block.entity.BlockEntity block() {
        return block;
    }

    @Override
    public String getType() {
        return type;
    }

    @Override
    public Object getTarget() {
        return block;
    }

    @Override
    public boolean equals(IPeripheral other) {
        return other instanceof PlanPeripheral plan && plan.block == block;
    }

    // --- What a program can ask ---

    /** Everything, with the tracks and the way each route runs: a lot, and it hardly changes. */
    @LuaFunction(mainThread = true)
    public final Map<String, Object> getPlan() throws LuaException {
        return plan(true);
    }

    /** What changes all the time: signals, switches, routes, trains and the blocks that are taken. */
    @LuaFunction(mainThread = true)
    public final Map<String, Object> getState() throws LuaException {
        return plan(false);
    }

    @LuaFunction(mainThread = true)
    public final Object getSignals() throws LuaException {
        return plan(false).get("signals");
    }

    @LuaFunction(mainThread = true)
    public final Object getRoutes() throws LuaException {
        return plan(false).get("routes");
    }

    @LuaFunction(mainThread = true)
    public final Object getTrains() throws LuaException {
        return plan(false).get("trains");
    }

    /** Gives way from a signal to the destination with that number. It is no harm if it was given already. */
    @LuaFunction(mainThread = true)
    public final void setRoute(String signal, int number) throws LuaException {
        TrackPlan.Named named = named(signal);
        int index = index(named, number);
        if (named.cabinet().state(index) == CabinetBlockEntity.State.IDLE)
            named.cabinet().toggle(index);
        named.cabinet().refresh();
    }

    /** Takes back the way given from a signal. @return whether there was one that no train had taken yet */
    @LuaFunction(mainThread = true)
    public final boolean cancelRoute(String signal) throws LuaException {
        TrackPlan.Named named = named(signal);
        CabinetBlockEntity cabinet = named.cabinet();
        for (int i = 0; i < cabinet.plans().size(); i++)
            if (cabinet.plans().get(i).origin().equals(named.signal()) && cabinet.state(i) != CabinetBlockEntity.State.IDLE
                    && cabinet.state(i) != CabinetBlockEntity.State.USED) {
                cabinet.toggle(i);
                cabinet.refresh();
                return true;
            }
        return false;
    }

    @LuaFunction(mainThread = true)
    public final void setAutomatic(String signal, boolean on) throws LuaException {
        TrackPlan.Named named = named(signal);
        named.cabinet().automatic(named.signal(), on);
        named.cabinet().refresh();
    }

    @LuaFunction(mainThread = true)
    public final void setAllAutomatic(boolean on) throws LuaException {
        for (CabinetBlockEntity cabinet : TrackPlan.cabinets(level(), block.getBlockPos())) {
            cabinet.automatic(on);
            cabinet.refresh();
        }
    }

    // --- How it is told ---

    private ServerLevel level() throws LuaException {
        if (block.isRemoved() || !(block.getLevel() instanceof ServerLevel level))
            throw new LuaException("The block is gone");
        return level;
    }

    private TrackPlan.Named named(String signal) throws LuaException {
        TrackPlan.Named named = TrackPlan.named(level(), block.getBlockPos(), signal);
        if (named == null)
            throw new LuaException("No signal " + signal + " here");
        return named;
    }

    private static int index(TrackPlan.Named named, int number) throws LuaException {
        int n = 0;
        for (int i = 0; i < named.cabinet().plans().size(); i++)
            if (named.cabinet().plans().get(i).origin().equals(named.signal()) && ++n == number)
                return i;
        throw new LuaException("No route " + number + " from that signal: it has " + n);
    }

    private Map<String, Object> plan(boolean whole) throws LuaException {
        CompoundTag tag = TrackPlan.of(level(), block.getBlockPos(), whole);
        Map<BlockPos, String> names = new HashMap<>();
        for (Tag signal : tag.getList("Signals", Tag.TAG_COMPOUND))
            NbtUtils.readBlockPos((CompoundTag) signal, "Pos").ifPresent(pos -> names.put(pos, ((CompoundTag) signal).getString("Name")));
        // Each route with the number it has on the diagram, among those from its signal.
        Map<BlockPos, Integer> count = new HashMap<>();
        for (Tag route : tag.getList("Routes", Tag.TAG_COMPOUND))
            NbtUtils.readBlockPos((CompoundTag) route, "From").ifPresent(from -> ((CompoundTag) route).putInt("Number", count.merge(from, 1, Integer::sum)));
        // What the next signal of each train shows, as one that no cabinet here works has no name to look it up by.
        Map<BlockPos, String> aspects = new HashMap<>();
        for (Tag signal : tag.getList("Signals", Tag.TAG_COMPOUND))
            NbtUtils.readBlockPos((CompoundTag) signal, "Pos").ifPresent(pos -> aspects.put(pos, ((CompoundTag) signal).getString("Aspect")));
        for (Tag train : tag.getList("Trains", Tag.TAG_COMPOUND))
            NbtUtils.readBlockPos((CompoundTag) train, "Next").ifPresent(pos -> ((CompoundTag) train).putString("NextAspect", aspects.getOrDefault(pos, "off")));
        return table(tag, names);
    }

    private static Map<String, Object> table(CompoundTag tag, Map<BlockPos, String> names) {
        Map<String, Object> out = new HashMap<>();
        for (String key : tag.getAllKeys())
            switch (key) {
                // By its name, or an empty one if it is a signal that no cabinet here works.
                case "From", "To", "Next" -> out.put(key.toLowerCase(Locale.ROOT), NbtUtils.readBlockPos(tag, key).map(pos -> names.getOrDefault(pos, "")).orElse(""));
                case "Pos" -> NbtUtils.readBlockPos(tag, key).ifPresent(pos -> out.put("pos", Map.of("x", pos.getX(), "y", pos.getY(), "z", pos.getZ())));
                case "NORMAL" -> out.put("normalEnd", place(tag.getIntArray(key), TrackPlan.SCALE));
                case "REVERSE" -> out.put("reverseEnd", place(tag.getIntArray(key), TrackPlan.SCALE));
                case "At" -> out.put("at", place(tag.getIntArray(key), TrackPlan.SCALE));
                case "Heading" -> out.put("heading", place(tag.getIntArray(key), 1000));
                case "Path" -> {
                    List<Object> path = new ArrayList<>();
                    for (int part : tag.getIntArray(key))
                        path.add(part == TrackPlan.BREAK ? Boolean.FALSE : (Object) (part / (double) TrackPlan.SCALE));
                    out.put("path", path);
                }
                case "State" -> out.put("state", tag.getString(key).toLowerCase(Locale.ROOT));
                // What only the screen of a player needs.
                case "Key" -> out.put("key", tag.getString(key));
                default -> out.put(key.substring(0, 1).toLowerCase(Locale.ROOT) + key.substring(1), value(tag.get(key), names));
            }
        return out;
    }

    private static Object value(Tag tag, Map<BlockPos, String> names) {
        return switch (tag) {
            case CompoundTag compound -> table(compound, names);
            case ListTag list -> list.stream().map(t -> value(t, names)).toList();
            case ByteTag flag -> flag.getAsByte() != 0;
            case IntArrayTag ints -> java.util.Arrays.stream(ints.getAsIntArray()).boxed().toList();
            case NumericTag number -> number.getAsDouble();
            // The way a route goes at a switch comes as the key of its text: a program wants the word.
            default -> tag.getAsString().replace("powergrid_catenary.route.", "");
        };
    }

    private static Map<String, Object> place(int[] at, double scale) {
        return Map.of("x", at[0] / scale, "z", at[1] / scale);
    }
}
