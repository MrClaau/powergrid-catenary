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
    private final CabinetLink link = new CabinetLink();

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
        boolean linked = link.toggle(pos);
        notifyUpdate();
        return linked;
    }

    public EvcBlockEntity evc() {
        return link.find(level);
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        link.write(tag, worldPosition);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        link.read(tag, worldPosition);
    }
}
