package com.clau.catenary.rail;

import com.clau.catenary.PowerGridCatenary;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Every place where the rails of a dimension are wired to the grid. It is saved so that a substation still counts
 * while its chunk is not loaded.
 */
public class RailBonds extends SavedData {
    private static final Factory<RailBonds> FACTORY = new Factory<>(RailBonds::new, RailBonds::load);

    private final LongSet positions = new LongOpenHashSet();

    public static RailBonds of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, PowerGridCatenary.ID + "_rail_bonds");
    }

    private static RailBonds load(CompoundTag tag, HolderLookup.Provider registries) {
        RailBonds bonds = new RailBonds();
        for (long pos : tag.getLongArray("Bonds"))
            bonds.positions.add(pos);
        return bonds;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLongArray("Bonds", positions.toLongArray());
        return tag;
    }

    public void set(BlockPos pos, boolean bonded) {
        if (bonded ? positions.add(pos.asLong()) : positions.remove(pos.asLong()))
            setDirty();
    }

    public LongSet positions() {
        return positions;
    }
}
