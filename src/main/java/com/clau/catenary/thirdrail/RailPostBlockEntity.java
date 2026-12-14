package com.clau.catenary.thirdrail;

import com.clau.catenary.PowerGridCatenary;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;

import java.util.Optional;

public class RailPostBlockEntity extends ElectricBlockEntity {
    /** Where the rail passes, so that another one can go on from here. */
    @Nullable
    private Anchor anchor;

    public RailPostBlockEntity(BlockPos pos, BlockState state) {
        super(PowerGridCatenary.RAIL_POST_BE.get(), pos, state);
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(1);
    }

    @Nullable
    public Anchor anchor() {
        return anchor;
    }

    void setAnchor(Anchor anchor) {
        this.anchor = anchor;
        notifyUpdate();
    }

    boolean isUnused() {
        return electricBehaviour.getConnections().values().stream().allMatch(wires -> wires.stream().allMatch(wire -> wire.isRemoved()));
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (anchor != null)
            Anchor.CODEC.encodeStart(NbtOps.INSTANCE, anchor).ifSuccess(data -> tag.put("Anchor", data));
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        // The post is wherever this block is now, even if it was copied from another place.
        anchor = Anchor.CODEC.parse(NbtOps.INSTANCE, tag.get("Anchor")).result()
                .map(saved -> new Anchor(saved.track(), saved.rail(), Optional.of(worldPosition))).orElse(null);
    }
}
