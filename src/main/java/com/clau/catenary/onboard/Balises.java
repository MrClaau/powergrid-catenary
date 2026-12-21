package com.clau.catenary.onboard;

import com.clau.catenary.balise.BaliseBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Where the balises of each world lie on the track, so that an antenna going by can find the ones under it. */
public final class Balises {
    private static final Map<ResourceKey<Level>, Map<BlockPos, Vec3>> SPOTS = new ConcurrentHashMap<>();

    private Balises() {
    }

    public static void put(Level level, BlockPos block, Vec3 spot) {
        SPOTS.computeIfAbsent(level.dimension(), d -> new ConcurrentHashMap<>()).put(block.immutable(), spot);
    }

    public static void remove(Level level, BlockPos block) {
        var spots = SPOTS.get(level.dimension());
        if (spots != null)
            spots.remove(block);
    }

    /** The balises whose spot on the track is within reach of a point of the world. */
    public static List<BaliseBlockEntity> near(Level level, Vec3 at, double reach) {
        var spots = SPOTS.get(level.dimension());
        List<BaliseBlockEntity> found = new ArrayList<>();
        if (spots == null)
            return found;
        double reach2 = reach * reach;
        for (var entry : spots.entrySet()) {
            Vec3 spot = entry.getValue();
            double dx = spot.x - at.x, dz = spot.z - at.z, dy = spot.y - at.y;
            if (dx * dx + dz * dz > reach2 || Math.abs(dy) > 3)
                continue;
            if (level.isLoaded(entry.getKey()) && level.getBlockEntity(entry.getKey()) instanceof BaliseBlockEntity balise)
                found.add(balise);
            else
                spots.remove(entry.getKey());
        }
        return found;
    }
}
