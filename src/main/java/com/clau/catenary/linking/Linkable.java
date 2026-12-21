package com.clau.catenary.linking;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;

/** A block that takes something from another, joined to it with the {@link LinkerItem}. */
public interface Linkable {
    /** How far apart two linked blocks can be. */
    int REACH = 64;

    /**
     * Joins the other to this one, or parts them if they were joined.
     * @return {@code null} if this one takes nothing from that kind of block, else whether they are joined now
     */
    Boolean link(BlockPos pos, BlockEntity other);
}
