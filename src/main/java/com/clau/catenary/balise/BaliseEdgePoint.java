package com.clau.catenary.balise;

import com.simibubi.create.content.trains.graph.DimensionPalette;
import com.simibubi.create.content.trains.signal.SingleBlockEntityEdgePoint;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;

/** A balise group on the track graph of Create, where trains find it. Its block keeps the message up to date. */
public class BaliseEdgePoint extends SingleBlockEntityEdgePoint {
    public Telegram telegram = Telegram.DEFAULT;

    @Override
    public void read(CompoundTag tag, HolderLookup.Provider registries, boolean migration, DimensionPalette dimensions) {
        super.read(tag, registries, migration, dimensions);
        if (!migration)
            telegram = Telegram.read(tag.getCompound("Telegram"));
    }

    @Override
    public void write(CompoundTag tag, HolderLookup.Provider registries, DimensionPalette dimensions) {
        super.write(tag, registries, dimensions);
        tag.put("Telegram", telegram.write());
    }

    @Override
    public void read(FriendlyByteBuf buf, DimensionPalette dimensions) {
        super.read(buf, dimensions);
        telegram = Telegram.read(buf);
    }

    @Override
    public void write(FriendlyByteBuf buf, DimensionPalette dimensions) {
        super.write(buf, dimensions);
        telegram.write(buf);
    }
}
