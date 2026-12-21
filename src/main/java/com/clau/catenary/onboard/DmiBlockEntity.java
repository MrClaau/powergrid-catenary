package com.clau.catenary.onboard;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.linking.Linkable;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/** The screen in the cab, the DMI: it shows what the EVC it is linked to knows, in the units of whoever looks. */
public class DmiBlockEntity extends SmartBlockEntity implements Linkable {
    private BlockPos evc;

    public DmiBlockEntity(BlockPos pos, BlockState state) {
        super(PowerGridCatenary.DMI_BE.get(), pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
    }

    @Override
    public Boolean link(BlockPos pos, BlockEntity other) {
        if (!(other instanceof EvcBlockEntity))
            return null;
        evc = pos.equals(evc) ? null : pos.immutable();
        notifyUpdate();
        return evc != null;
    }

    public EvcBlockEntity evc() {
        return evc != null && level != null && level.isLoaded(evc) && level.getBlockEntity(evc) instanceof EvcBlockEntity unit ? unit : null;
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (evc != null)
            tag.put("Evc", NbtUtils.writeBlockPos(evc));
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        evc = tag.contains("Evc") ? NbtUtils.readBlockPos(tag, "Evc").orElse(null) : null;
    }
}
