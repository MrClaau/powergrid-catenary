package com.clau.catenary.client;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Coloured light in places where there is no block that gives it. */
public interface LightSource {
    Set<LightSource> ALL = ConcurrentHashMap.newKeySet();

    List<BlockPos> cells();

    /** A block with light of the same colour. */
    BlockState looks();
}
