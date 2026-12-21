package com.clau.catenary.interlocking;

import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;

/** Only loaded with Sable: whether something it carries, as a train of Loconautics, is over a piece of track. */
final class SableOccupancy {
    private SableOccupancy() {
    }

    static boolean taken(ServerLevel level, AABB box) {
        var container = SubLevelContainer.getContainer(level);
        if (container == null)
            return false;
        for (var subLevel : container.getAllSubLevels()) {
            var bounds = subLevel.boundingBox();
            if (bounds != null && bounds.intersects(box))
                return true;
        }
        return false;
    }
}
