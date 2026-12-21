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
}
