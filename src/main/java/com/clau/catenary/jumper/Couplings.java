package com.clau.catenary.jumper;

import dev.ryanhcode.sable.api.block.BlockEntitySubLevelActor;
import dev.ryanhcode.sable.companion.SubLevelAccess;
import dev.ryanhcode.sable.sublevel.SubLevel;

/** Asks Sable, so it must not be touched without it. */
final class Couplings {
    private Couplings() {
    }

    /** Whether a coupler holds these two together right now, such as the knuckle of Loconautics. Each block that joins two bodies tells Sable so. */
    static boolean joined(SubLevelAccess a, SubLevelAccess b) {
        return a instanceof SubLevel first && b instanceof SubLevel second && (holds(first, second) || holds(second, first));
    }

    private static boolean holds(SubLevel from, SubLevel to) {
        // Not through the list that Sable keeps of them: after loading a world that one has blocks that are no longer there.
        for (var holder : from.getPlot().getLoadedChunks())
            for (var block : holder.getChunk().getBlockEntities().values())
                if (block instanceof BlockEntitySubLevelActor actor) {
                    var others = actor.sable$getConnectionDependencies();
                    if (others != null)
                        for (SubLevel other : others)
                            if (other == to)
                                return true;
                }
        return false;
    }
}
