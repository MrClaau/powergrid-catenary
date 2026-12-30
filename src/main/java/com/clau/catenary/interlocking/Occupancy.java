package com.clau.catenary.interlocking;

import com.simibubi.create.Create;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

/** Whether a train stands on a piece of track: a train of Create, or one of Loconautics, which Sable carries. */
public final class Occupancy {
    private Occupancy() {
    }

    public static boolean taken(Level level, AABB box) {
        for (var train : Create.RAILWAYS.sided(level).trains.values()) {
            if (train.graph == null || train.carriages == null)
                continue;
            for (var carriage : train.carriages) {
                var leading = carriage.getLeadingPoint();
                var trailing = carriage.getTrailingPoint();
                if (leading == null || trailing == null || leading.edge == null || trailing.edge == null)
                    continue;
                if (leading.node1 != null && !level.dimension().equals(leading.node1.getLocation().getDimension()))
                    continue;
                Vec3 a = leading.getPosition(train.graph), b = trailing.getPosition(train.graph);
                for (int i = 0; i <= 8; i++)
                    if (box.contains(a.lerp(b, i / 8.0)))
                        return true;
            }
        }
        return level instanceof ServerLevel server && ModList.get().isLoaded("sable") && SableOccupancy.taken(server, box);
    }

    /**
     * The same where no chunk is loaded: a train of Loconautics is not in the world there and only has its place on the
     * track, which is where it is looked for, between each two places of it that are near each other.
     */
    public static boolean takenUnloaded(ServerLevel level, AABB box) {
        if (taken(level, box))
            return true;
        for (Traffic.Sight train : Traffic.of(level)) {
            Vec3 last = null;
            for (Traffic.Place place : train.places()) {
                Vec3 at = place.position();
                if (box.contains(at))
                    return true;
                if (last != null && last.distanceToSqr(at) < 48 * 48)
                    for (int i = 1; i < 8; i++)
                        if (box.contains(last.lerp(at, i / 8.0)))
                            return true;
                last = at;
            }
        }
        return false;
    }
}
