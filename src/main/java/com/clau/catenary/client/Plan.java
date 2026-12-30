package com.clau.catenary.client;

import com.clau.catenary.interlocking.CabinetBlockEntity.State;
import com.clau.catenary.interlocking.PlanPackets;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The track diagram as this client was last told it, for the screen of a player and for the ones on the desk and on
 * the signal manager themselves. Its places are in cells of the diagram, not in blocks: see the server's {@code Diagram}.
 * It is a diagram as a traffic control office has it, and not a map: every section is drawn as long as the others, and
 * track that comes round to itself is cut and laid out straight, with the same name at both ends of the cut. In a
 * line, {@link Float#NaN} says that it is cut there.
 */
final class Plan {
    record Track(int block, float[] path) {
    }

    record Station(String name, float x, float z) {
    }

    /** The name at one end of a track that was cut; the same name stands where it goes on. @param way -1 if it stands left of that end, 1 if right */
    record Portal(String name, float x, float z, int way) {
    }

    record Signal(BlockPos pos, float x, float z, float dx, float dz, String aspect, boolean ours, int cabinet, boolean other, String name, boolean automatic) {
    }

    record Switch(String name, float x, float z, float[] normal, float[] reverse, boolean reversed, boolean moving, boolean locked) {
    }

    record Way(int cabinet, String key, BlockPos from, BlockPos to, State state, List<String> ways, float[] path) {
    }

    /** The diagrams that were looked at lately, by the block that shows them. */
    private static final Map<BlockPos, Plan> PLANS = new HashMap<>();
    /** The tracks are asked for anew only once in so many times. */
    private static final int WHOLE = 12;

    final BlockPos at;
    boolean told, powered, desk;
    List<BlockPos> cabinets = List.of();
    List<Track> tracks = List.of();
    List<Station> stations = List.of();
    List<Portal> portals = List.of();
    List<Signal> signals = List.of();
    List<Switch> switches = List.of();
    List<Way> ways = List.of();
    List<Train> trains = List.of();
    Set<Integer> taken = Set.of();
    /** What else is done when it is told anew. */
    Runnable then = () -> {
    };
    private long asked, askedWhole, used;
    /** Which lay-out the tracks it has are of: when the server draws them elsewhere, they are asked for anew. */
    private int layout;

    private Plan(BlockPos at) {
        this.at = at;
    }

    static Plan of(BlockPos at) {
        long now = System.currentTimeMillis();
        PLANS.values().removeIf(p -> now - p.used > 60000);
        Plan plan = PLANS.computeIfAbsent(at.immutable(), Plan::new);
        plan.used = now;
        return plan;
    }

    static void tell(PlanPackets.Shown shown) {
        Plan plan = PLANS.get(shown.at());
        if (plan != null)
            plan.tell(shown.plan());
    }

    /** Asks the server how it is now, unless it was asked less than so many milliseconds ago. */
    void ask(int every) {
        long now = System.currentTimeMillis();
        used = now;
        if (now - asked < every)
            return;
        asked = now;
        boolean whole = tracks.isEmpty() || now - askedWhole > WHOLE * every;
        if (whole)
            askedWhole = now;
        PacketDistributor.sendToServer(new PlanPackets.Look(at, whole));
    }

    private void tell(CompoundTag plan) {
        told = true;
        powered = plan.getBoolean("Powered");
        desk = plan.getBoolean("Desk");
        cabinets = list(plan, "Cabinets").map(t -> pos(t, "Pos")).toList();
        signals = list(plan, "Signals").map(t -> new Signal(pos(t, "Pos"), at(t, "At", 0), at(t, "At", 1),
                t.getIntArray("Heading")[0] / 1000f, t.getIntArray("Heading")[1] / 1000f, t.getString("Aspect"), t.getBoolean("Ours"), t.getInt("Cabinet"),
                t.getBoolean("Other"), t.getString("Name"), t.getBoolean("Automatic"))).toList();
        switches = list(plan, "Switches").map(t -> new Switch(t.getString("Name"), at(t, "At", 0), at(t, "At", 1),
                floats(t.getIntArray("NORMAL")), floats(t.getIntArray("REVERSE")), t.getBoolean("Reverse"), t.getBoolean("Moving"), t.getBoolean("Locked"))).toList();
        taken = new HashSet<>();
        for (int block : plan.getIntArray("Taken"))
            taken.add(block);
        List<Way> before = ways;
        ways = list(plan, "Routes").map(t -> {
            String key = t.getString("Key");
            // The way a route runs comes only with the whole diagram: it is kept from then on.
            float[] path = t.contains("Path") ? floats(t.getIntArray("Path"))
                    : before.stream().filter(w -> w.key.equals(key)).findFirst().map(Way::path).orElse(new float[0]);
            return new Way(t.getInt("Cabinet"), key, pos(t, "From"), pos(t, "To"), State.valueOf(t.getString("State")),
                    t.getList("Ways", Tag.TAG_STRING).stream().map(Tag::getAsString).toList(), path);
        }).toList();
        if (plan.contains("Tracks")) {
            layout = plan.getInt("Layout");
            tracks = list(plan, "Tracks").map(t -> new Track(t.getInt("Block"), floats(t.getIntArray("Path")))).toList();
            stations = list(plan, "Stations").map(t -> new Station(t.getString("Name"), at(t, "At", 0), at(t, "At", 1))).toList();
            portals = list(plan, "Portals").map(t -> new Portal(t.getString("Name"), at(t, "At", 0), at(t, "At", 1), t.getInt("Way"))).toList();
        } else if (plan.getInt("Layout") != layout || ways.stream().anyMatch(w -> w.path.length == 0))
            askedWhole = 0;
        List<Train> were = trains;
        trains = list(plan, "Trains").map(t -> {
            int id = t.getInt("Id");
            Train train = were.stream().filter(w -> w.id == id).findFirst().orElseGet(() -> new Train(id));
            train.tell(t);
            return train;
        }).toList();
        then.run();
    }

    private static java.util.stream.Stream<CompoundTag> list(CompoundTag tag, String name) {
        return tag.getList(name, Tag.TAG_COMPOUND).stream().map(t -> (CompoundTag) t);
    }

    private static BlockPos pos(CompoundTag tag, String name) {
        return tag.contains(name) ? NbtUtils.readBlockPos(tag, name).orElse(null) : null;
    }

    private static float at(CompoundTag tag, String name, int i) {
        return tag.getIntArray(name)[i] / com.clau.catenary.interlocking.TrackPlan.SCALE;
    }

    private static float[] floats(int[] parts) {
        float[] out = new float[parts.length];
        for (int i = 0; i < out.length; i++)
            out[i] = parts[i] == com.clau.catenary.interlocking.TrackPlan.BREAK ? Float.NaN : parts[i] / com.clau.catenary.interlocking.TrackPlan.SCALE;
        return out;
    }

    /**
     * What is worth showing, from left to right and from top to bottom: all the track if it is not much more than what
     * can be worked from here; if it is, only the routes of the cabinets. {@code null} if there is nothing.
     */
    float[] bounds() {
        List<float[]> drawn = new java.util.ArrayList<>(tracks.stream().map(Track::path).toList());
        portals.forEach(portal -> drawn.add(new float[]{portal.x, portal.z}));
        float[] all = bounds(drawn), worked = bounds(ways.stream().map(Way::path).toList());
        return worked == null || all != null && Math.max(all[1] - all[0], all[3] - all[2]) < 3 * Math.max(worked[1] - worked[0], worked[3] - worked[2]) ? all : worked;
    }

    private static float[] bounds(List<float[]> paths) {
        float[] out = {Float.MAX_VALUE, -Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE};
        for (float[] path : paths)
            for (int i = 0; i + 1 < path.length; i += 2) {
                if (Float.isNaN(path[i]))
                    continue;
                out[0] = Math.min(out[0], path[i]);
                out[1] = Math.max(out[1], path[i]);
                out[2] = Math.min(out[2], path[i + 1]);
                out[3] = Math.max(out[3], path[i + 1]);
            }
        return out[0] > out[1] ? null : out;
    }

    /**
     * A train on the diagram, as the panel of a signal box shows one: it stands in the middle of the section it is in,
     * and steps on to the next one when the server says so. Nothing moves in between.
     */
    static final class Train {
        final int id;
        String name = "";
        /** How many vehicles it is made of. */
        int cars;
        /** Whether an antenna by the track hears it: only then is the rest of this line known. */
        boolean radio;
        /** As its EVC told over the radio: in km/h; no limit is 0, none enforced is -1. */
        double speed;
        int permitted, enforced = -1;
        String mode = "";
        boolean braking, warning;
        /** By its schedule: which stop of how many, the station it goes to, and what it is doing. No stops without one. */
        int stop, stops;
        String bound = "", doing = "";
        /** Whether the way it goes is known. */
        boolean heads;
        BlockPos next;
        /** How far it is from its next signal, in blocks: known only over the radio. */
        double distance;
        /** The track it goes on along, as far as it is known. */
        float[] ahead = new float[0];
        /** Where it stands, and the way it goes there. */
        private float x, z, dx, dz;

        private Train(int id) {
            this.id = id;
        }

        private void tell(CompoundTag tag) {
            name = tag.getString("Name");
            cars = tag.getInt("Cars");
            radio = tag.contains("Radio");
            CompoundTag told = tag.getCompound("Radio");
            speed = told.getDouble("Speed");
            permitted = told.getInt("Permitted");
            enforced = radio ? told.getInt("Enforced") : -1;
            mode = told.getString("Mode");
            braking = told.getBoolean("Braking");
            warning = told.getBoolean("Warning");
            CompoundTag service = tag.getCompound("Service");
            stop = service.getInt("Stop");
            stops = service.getInt("Stops");
            bound = service.getString("Bound");
            doing = service.getString("Doing");
            heads = tag.getBoolean("Heads");
            next = pos(tag, "Next");
            distance = tag.getDouble("Distance");
            x = at(tag, "At", 0);
            z = at(tag, "At", 1);
            int[] heading = tag.getIntArray("Heading");
            dx = heads && heading.length >= 2 ? heading[0] / 1000f : 1;
            dz = heads && heading.length >= 2 ? heading[1] / 1000f : 0;
            ahead = floats(tag.getIntArray("Path"));
        }

        /** Where it stands: x, z, and the way it goes there, of length 1; level while that is not known. */
        float[] shown() {
            return new float[]{x, z, dx, dz};
        }
    }
}
