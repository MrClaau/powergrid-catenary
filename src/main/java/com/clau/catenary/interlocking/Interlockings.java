package com.clau.catenary.interlocking;

import com.clau.catenary.PowerGridCatenary;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The signal managers of a level, each by the place of its block: see {@link Interlocking}. They are saved with the
 * level, and every tick the ones whose block is not loaded are worked from here, so that the railway goes on being
 * signalled where nobody is.
 */
public final class Interlockings extends SavedData {
    private static final Factory<Interlockings> FACTORY = new Factory<>(Interlockings::new, Interlockings::load);

    /** How often a manager that is not worked by its block is looked for, in ticks, and how many times it has to be missing to be let go. */
    private static final int GONE = 20, STRIKES = 5;
    /** How long after the block of a signal last said that it waits, it is still taken to be working, in ticks. */
    private static final int HEARD = 2;

    private final Map<BlockPos, Interlocking> all = new LinkedHashMap<>();
    /**
     * The signals with no manager that keep a train waiting for its turn, each with what it holds by itself and when
     * its block last said so: the turn is given by the block, so that a signal whose block stops working while it
     * waits would keep its train for good.
     */
    private final Map<BlockPos, Turn> waiting = new HashMap<>();
    private ServerLevel level;

    private record Turn(boolean rest, long told) {
    }

    public static Interlockings of(ServerLevel level) {
        Interlockings found = level.getDataStorage().computeIfAbsent(FACTORY, PowerGridCatenary.ID + "_interlockings");
        found.level = level;
        return found;
    }

    ServerLevel level() {
        return level;
    }

    /** The manager whose block is at {@code pos}, or {@code null}: there is none, or its block was never loaded since it is kept here. */
    public Interlocking at(BlockPos pos) {
        return all.get(pos);
    }

    /** The manager of a block, made if it is new. @param kept what the block had saved in itself before, or {@code null} */
    Interlocking claim(BlockPos pos, CompoundTag kept) {
        Interlocking one = all.get(pos);
        if (one == null) {
            one = new Interlocking(this, pos);
            if (kept != null)
                one.read(kept);
            all.put(pos.immutable(), one);
            setDirty();
        }
        return one;
    }

    /** When the block is taken away: its signals go back to working on their own, also those whose blocks are not loaded. */
    void remove(BlockPos pos) {
        Interlocking one = all.remove(pos);
        if (one == null)
            return;
        one.release();
        setDirty();
    }

    /**
     * From the block of a signal with no manager, every tick that it keeps a train waiting for its turn.
     * @param rest whether it holds the trains anyway: it is dark, or redstone holds it
     */
    public void waits(BlockPos signal, boolean rest, long now) {
        Turn was = waiting.put(signal.immutable(), new Turn(rest, now));
        if (was == null || was.rest != rest)
            setDirty();
    }

    /** From that block, when the train has its turn. */
    public void settled(BlockPos signal) {
        if (waiting.remove(signal) != null)
            setDirty();
    }

    /**
     * A signal whose block has stopped saying that it waits, because its chunk was put away or is no longer worked:
     * on the track it goes back to what it holds by itself, and the block of track behind it does the rest, as it does
     * for a signal of Create.
     */
    private void settle(ServerLevel level, long now) {
        for (var each = waiting.entrySet().iterator(); each.hasNext(); ) {
            var entry = each.next();
            long told = entry.getValue().told;
            if (now >= told && now - told <= HEARD)
                continue;
            Marks.Signal mark = Marks.signal(level, entry.getKey());
            if (mark != null) {
                mark.boundary().blockEntities.get(mark.side()).put(entry.getKey(), entry.getValue().rest);
                com.simibubi.create.Create.RAILWAYS.markTracksDirty();
            }
            each.remove();
            setDirty();
        }
    }

    /** Whether a route of some manager other than {@code asking} has a block of track. */
    public boolean claimed(UUID group, Interlocking asking) {
        for (Interlocking one : all.values())
            if (one != asking && one.holds(group))
                return true;
        return false;
    }

    /** The manager that works a signal, or {@code null} if none does. */
    Interlocking managing(BlockPos signal) {
        for (Interlocking one : all.values())
            if (one.has(signal))
                return one;
        return null;
    }

    boolean machineClaimed(BlockPos machine, Interlocking asking) {
        for (Interlocking one : all.values())
            if (one != asking && one.holds(machine))
                return true;
        return false;
    }

    /** Every tick of a level, before its blocks and its trains: what is not loaded is worked from here. */
    public static void onTick(LevelTickEvent.Pre event) {
        if (!(event.getLevel() instanceof ServerLevel level))
            return;
        Points.tick(level);
        Interlockings here = of(level);
        long now = level.getGameTime();
        if (!here.waiting.isEmpty())
            here.settle(level, now);
        for (Interlocking one : List.copyOf(here.all.values())) {
            if (!one.away(now))
                continue;
            // One whose block is gone without having said so, as when its chunk was written over, goes too.
            if (now % GONE == 0 && level.isLoaded(one.pos()) && !(level.getBlockEntity(one.pos()) instanceof CabinetBlockEntity)) {
                if (one.strike() >= STRIKES)
                    here.remove(one.pos());
                continue;
            }
            one.work();
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        all.forEach((pos, one) -> {
            CompoundTag entry = new CompoundTag();
            entry.put("Pos", NbtUtils.writeBlockPos(pos));
            one.write(entry);
            list.add(entry);
        });
        tag.put("Managers", list);
        ListTag turns = new ListTag();
        waiting.forEach((pos, turn) -> {
            CompoundTag entry = new CompoundTag();
            entry.put("Pos", NbtUtils.writeBlockPos(pos));
            entry.putBoolean("Rest", turn.rest);
            turns.add(entry);
        });
        if (!turns.isEmpty())
            tag.put("Waiting", turns);
        return tag;
    }

    private static Interlockings load(CompoundTag tag, HolderLookup.Provider registries) {
        Interlockings loaded = new Interlockings();
        for (Tag t : tag.getList("Managers", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) t;
            NbtUtils.readBlockPos(entry, "Pos").ifPresent(pos -> {
                Interlocking one = new Interlocking(loaded, pos);
                one.read(entry);
                loaded.all.put(pos.immutable(), one);
            });
        }
        // Not told since: each is put right on the first tick, and says so again if its block is there and still waits.
        for (Tag t : tag.getList("Waiting", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) t;
            NbtUtils.readBlockPos(entry, "Pos").ifPresent(pos -> loaded.waiting.put(pos.immutable(), new Turn(entry.getBoolean("Rest"), -1 - HEARD)));
        }
        return loaded;
    }
}
