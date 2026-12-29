package com.clau.catenary.control;

import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.fml.ModList;

import java.util.List;

/**
 * The wired networks of CC:Tweaked, for the rest of the mod, which works without it too. With it, the signals, the
 * signal managers and the control desks are nodes of such a network: a networking cable beside one, or a control cord
 * of Power Grid Utilities plugged into it, joins it to the others as a control cable of this mod does.
 */
public final class WiredLink {
    public static final boolean PRESENT = ModList.get().isLoaded("computercraft");

    private WiredLink() {
    }

    /** The other blocks of this mod on the wired network of one, on the server. */
    public static List<BlockEntity> seen(BlockEntity block) {
        return PRESENT ? Wired.seen(block) : List.of();
    }

    /** From a block that is unloaded or broken: it leaves its network. */
    public static void gone(BlockEntity block) {
        if (PRESENT)
            Wired.gone(block);
    }
}
