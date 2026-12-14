package com.clau.catenary.support;

import com.clau.catenary.contact.ContactWire;
import com.clau.catenary.rail.Tracks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.patryk3211.powergrid.electricity.base.ElectricBlock;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;
import org.patryk3211.powergrid.electricity.wire.HangingWireEntity;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Arms on straight track hold the wires a little to one side and the next ones to the other, so that the zigzag wears
 * the whole strip of a pantograph evenly. In bends the wires already run from side to side on their own.
 */
public enum Stagger implements StringRepresentable {
    NONE(0), IN(-1), OUT(1);

    private static final double AMOUNT = 0.25;
    /** As long as a span can be. */
    private static final int LONGEST_SPAN = 48;
    private static final int MAX_ARMS = 2000;

    private final int sign;

    Stagger(int sign) {
        this.sign = sign;
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }

    /** How much farther from the post the wires are. */
    double extra() {
        return sign * AMOUNT;
    }

    private static Stagger of(double sign) {
        return sign < 0 ? IN : OUT;
    }

    /** The side that is opposite to the one of the other arm, which may well be on a post across the track. */
    private static Stagger opposite(BlockState state, BlockState other) {
        Stagger theirs = other.getValue(CantileverBlock.STAGGER);
        return theirs == NONE ? OUT : of(-theirs.sign * CantileverBlock.tip(state).dot(CantileverBlock.tip(other)));
    }

    /** For a new arm, by the nearest one over the same track. */
    static BlockState beside(Level level, BlockPos pos, BlockState state) {
        Vec3 along = straightAlong(level, pos, state);
        if (along == null)
            return state;
        Vec3 tip = CantileverBlock.tip(state).add(pos.getCenter());
        BlockState nearest = null;
        double distance = LONGEST_SPAN;
        int x = SectionPos.blockToSectionCoord(pos.getX()), z = SectionPos.blockToSectionCoord(pos.getZ()), chunks = LONGEST_SPAN / 16;
        for (int cx = x - chunks; cx <= x + chunks; cx++)
            for (int cz = z - chunks; cz <= z + chunks; cz++) {
                if (!level.hasChunk(cx, cz))
                    continue;
                for (var be : level.getChunk(cx, cz).getBlockEntities().values()) {
                    if (!(be instanceof CantileverBlockEntity) || be.getBlockPos().equals(pos))
                        continue;
                    Vec3 offset = CantileverBlock.tip(be.getBlockState()).add(be.getBlockPos().getCenter()).subtract(tip);
                    double ahead = Math.abs(offset.dot(along));
                    double aside = Math.abs(offset.x * along.z - offset.z * along.x);
                    if (ahead > 1 && ahead < distance && aside < 1 && Math.abs(offset.y) < 4) {
                        distance = ahead;
                        nearest = be.getBlockState();
                    }
                }
            }
        return state.setValue(CantileverBlock.STAGGER, nearest == null ? OUT : opposite(state, nearest));
    }

    /** The direction of the track under the wires, or null if it bends or parts there. */
    private static Vec3 straightAlong(Level level, BlockPos pos, BlockState state) {
        Vec3 along = null;
        for (var point : CantileverBlock.tracksNear(level, pos)) {
            if (along == null)
                along = point.along();
            else if (Math.abs(along.dot(point.along())) < 0.995)
                return null;
        }
        return along;
    }

    /**
     * Gives the zigzag to every arm that is joined to this one by contact wires, or takes it away if they all have it.
     *
     * @return how many arms have changed, negative if they have lost it
     */
    static int toggleLine(Level level, BlockPos start) {
        Map<BlockPos, BlockState> wanted = new LinkedHashMap<>();
        // The last staggered arm on the way to each one.
        Map<BlockPos, BlockState> before = new HashMap<>();
        Set<BlockPos> seen = new HashSet<>(Set.of(start));
        ArrayDeque<BlockPos> queue = new ArrayDeque<>(List.of(start));
        while (!queue.isEmpty() && wanted.size() < MAX_ARMS) {
            BlockPos pos = queue.poll();
            BlockState state = level.getBlockState(pos), last = before.get(pos);
            Stagger stagger = straightAlong(level, pos, state) == null ? NONE
                    : last != null ? opposite(state, last)
                    : state.getValue(CantileverBlock.STAGGER) == NONE ? OUT : state.getValue(CantileverBlock.STAGGER);
            BlockState next = state.setValue(CantileverBlock.STAGGER, stagger);
            wanted.put(pos, next);
            for (var wire : level.getEntitiesOfClass(HangingWireEntity.class, new AABB(pos).inflate(LONGEST_SPAN / 2 + 4))) {
                if (!ContactWire.isContactWire(wire.getItem())
                        || !(wire.getEndpoint1() instanceof BlockWireEndpoint a) || !(wire.getEndpoint2() instanceof BlockWireEndpoint b))
                    continue;
                BlockPos other = a.getPos().equals(pos) ? b.getPos() : b.getPos().equals(pos) ? a.getPos() : null;
                if (other == null || !level.isLoaded(other) || !(level.getBlockState(other).getBlock() instanceof CantileverBlock) || !seen.add(other))
                    continue;
                before.put(other, stagger == NONE ? last : next);
                queue.add(other);
            }
        }
        boolean remove = wanted.entrySet().stream().allMatch(e -> level.getBlockState(e.getKey()) == e.getValue());
        int changed = 0;
        for (var entry : wanted.entrySet()) {
            BlockState next = remove ? entry.getValue().setValue(CantileverBlock.STAGGER, NONE) : entry.getValue();
            if (level.getBlockState(entry.getKey()) == next)
                continue;
            level.setBlockAndUpdate(entry.getKey(), next);
            ElectricBlock.refreshConnectionEntities(level, entry.getKey());
            changed++;
        }
        return remove ? -changed : changed;
    }
}
