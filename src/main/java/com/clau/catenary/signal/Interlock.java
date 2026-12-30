package com.clau.catenary.signal;

import com.simibubi.create.Create;
import com.simibubi.create.content.trains.signal.SignalBoundary;
import com.simibubi.create.content.trains.signal.SignalEdgeGroup;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Where two or more signals lead into the same block of track, as at a junction where two lines join or at both ends of
 * a single line, only one of them may show proceed at a time. Create reserves the block for the trains it drives
 * itself, but a train driven by hand or by a fixed motor reserves nothing: both signals would show green, and two
 * trains that come at the same time would meet in the block.
 * <p>
 * So these signals work with approach control, as real interlockings do: such a signal stays at stop until a train
 * stands in the block behind it, and then clears if the block ahead is free and no other signal into it has it. It
 * keeps the block until the train has left the block behind, which is when the train is all in the block ahead, which
 * from then on is taken. A signal that leads alone into its block works as before.
 */
final class Interlock {
    /** How long, in ticks, a signal that stopped asking is still counted. */
    private static final int STALE = 20;

    private record Claim(BlockPos signal, long seen) {
    }

    private static final class Book {
        /** For each block, the signals that lead into it, and when each was last heard of. */
        final Map<UUID, Map<BlockPos, Long>> entrances = new HashMap<>();
        /** For each block that more than one signal leads into, the signal that has it now. */
        final Map<UUID, Claim> claims = new HashMap<>();
    }

    private static final Map<Level, Book> BOOKS = new WeakHashMap<>();

    private Interlock() {
    }

    /**
     * Whether the signal at {@code pos}, on the {@code side} of {@code boundary}, may show proceed as far as the other
     * signals into the same block go. {@code asks} is false when it is held at stop anyway: it then gives the block up.
     */
    static boolean grants(Level level, BlockPos pos, SignalBoundary boundary, boolean side, boolean asks) {
        UUID ahead = boundary.groups.get(side), behind = boundary.groups.get(!side);
        if (ahead == null || behind == null)
            return true;
        long now = level.getGameTime();
        Book book = BOOKS.computeIfAbsent(level, l -> new Book());
        Map<BlockPos, Long> entrances = book.entrances.computeIfAbsent(ahead, g -> new HashMap<>());
        entrances.put(pos, now);
        entrances.values().removeIf(seen -> now - seen > STALE);

        // A route that a cabinet has set over the block keeps every other train out of it.
        if (level instanceof net.minecraft.server.level.ServerLevel server && com.clau.catenary.interlocking.Interlockings.of(server).claimed(ahead, null)) {
            book.claims.remove(ahead);
            return false;
        }
        Claim claim = book.claims.get(ahead);
        if (claim != null && now - claim.seen() > STALE) {
            book.claims.remove(ahead);
            claim = null;
        }
        boolean mine = claim != null && claim.signal().equals(pos);
        if (entrances.size() < 2) {
            if (mine)
                book.claims.remove(ahead);
            return true;
        }
        var groups = Create.RAILWAYS.signalEdgeGroups;
        SignalEdgeGroup before = groups.get(behind), after = groups.get(ahead);
        boolean approached = before != null && before.isOccupiedUnless(boundary);
        if (mine) {
            if (!asks || !approached) {
                book.claims.remove(ahead);
                return false;
            }
            book.claims.put(ahead, new Claim(pos, now));
            return true;
        }
        if (claim != null || !asks || !approached || after == null || after.isOccupiedUnless(boundary))
            return false;
        book.claims.put(ahead, new Claim(pos, now));
        return true;
    }

}
