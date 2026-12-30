package com.clau.catenary.onboard;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;

/**
 * Where the EVC of an antenna, a screen or a radio is. It is kept as a position, and the blocks of a train are moved
 * together more than once: when the train is assembled, and when Loconautics takes it through a portal and it does not
 * get the same plot of Sable on the other side. So the block also remembers where it was itself, and if it finds itself
 * somewhere else it looks for the EVC moved by as much.
 */
final class CabinetLink {
    @Nullable
    private BlockPos evc;
    /** Where the EVC is if it moved along with this block, and where this block was. Tried the first time it is asked for. */
    @Nullable
    private BlockPos moved, from;

    /** Links to that EVC, or lets go of it if it was the one. */
    boolean toggle(BlockPos pos) {
        evc = pos.equals(evc) ? null : pos.immutable();
        moved = from = null;
        return evc != null;
    }

    @Nullable
    BlockPos pos() {
        return evc;
    }

    @Nullable
    EvcBlockEntity find(@Nullable Level level) {
        if (level == null)
            return null;
        if (moved != null && level.isLoaded(moved)) {
            // If the EVC did not come along, this block was moved on its own and the EVC is where it always was.
            if (level.getBlockEntity(moved) instanceof EvcBlockEntity)
                evc = moved;
            moved = from = null;
        }
        return evc != null && level.isLoaded(evc) && level.getBlockEntity(evc) instanceof EvcBlockEntity unit ? unit : null;
    }

    void write(CompoundTag tag, BlockPos self) {
        if (evc == null)
            return;
        tag.put("Evc", NbtUtils.writeBlockPos(evc));
        tag.put("Self", NbtUtils.writeBlockPos(from != null ? from : self));
    }

    void read(CompoundTag tag, BlockPos self) {
        evc = tag.contains("Evc") ? NbtUtils.readBlockPos(tag, "Evc").orElse(null) : null;
        from = evc != null && tag.contains("Self") ? NbtUtils.readBlockPos(tag, "Self").filter(was -> !was.equals(self)).orElse(null) : null;
        moved = from == null ? null : evc.offset(self.subtract(from));
    }
}
