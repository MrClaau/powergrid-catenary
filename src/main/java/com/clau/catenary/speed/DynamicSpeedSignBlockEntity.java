package com.clau.catenary.speed;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.interlocking.PointMachineBlockEntity;
import com.clau.catenary.interlocking.Route;
import com.clau.catenary.linking.Linkable;
import com.clau.catenary.menu.BarMenu;
import com.clau.catenary.menu.MenuSlot;
import com.clau.catenary.signal.Aspect;
import com.clau.catenary.signal.LineSignalBlockEntity;
import com.clau.catenary.signal.LinesideBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BehaviourType;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/** See {@link DynamicSpeedSignBlock}. */
public class DynamicSpeedSignBlockEntity extends LinesideBlockEntity implements SpeedSign, Linkable {
    private static final BehaviourType<BarMenu> HIGH_MENU = new BehaviourType<>("powergrid_catenary_dynamic_high");
    private static final BehaviourType<BarMenu> LOW_MENU = new BehaviourType<>("powergrid_catenary_dynamic_low");
    private static final int[] NONE = {};
    /** 120 and 60 km/h when it is placed. */
    private int high = 23, low = 11;
    private final List<BlockPos> watched = new ArrayList<>();
    private boolean reduced;

    public DynamicSpeedSignBlockEntity(BlockPos pos, BlockState state) {
        super(PowerGridCatenary.DYNAMIC_SPEED_SIGN_BE.get(), pos, state);
    }

    @Override
    protected float watts() {
        return 15;
    }

    @Override
    protected int terminals() {
        return 2;
    }

    @Override
    public int[] controlTerminals() {
        return NONE;
    }

    @Override
    public void emit(int terminal, int[] channels) {
    }

    @Override
    public void receive(int terminal, int[] channels, int members) {
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        behaviours.add(new BarMenu("powergrid_catenary.menu.speed_high", this, HIGH_MENU, 0, new MenuSlot(0, () -> 2),
                STEPS - 1, 4, () -> high, s -> {
            high = s;
            notifyUpdate();
        }, s -> SpeedUnit.shown(SpeedSign.kmh(s))));
        behaviours.add(new BarMenu("powergrid_catenary.menu.speed_low", this, LOW_MENU, 1, new MenuSlot(1, () -> 2),
                STEPS - 1, 4, () -> low, s -> {
            low = s;
            notifyUpdate();
        }, s -> SpeedUnit.shown(SpeedSign.kmh(s))));
    }

    @Override
    public Boolean link(BlockPos pos, BlockEntity other) {
        if (!(other instanceof LineSignalBlockEntity) && !(other instanceof PointMachineBlockEntity))
            return null;
        boolean joined = !watched.remove(pos);
        if (joined)
            watched.add(pos.immutable());
        notifyUpdate();
        return joined;
    }

    public List<BlockPos> watched() {
        return watched;
    }

    /** Whether something it watches asks for the lower speed. */
    private boolean restricted() {
        for (BlockPos pos : watched) {
            if (!level.isLoaded(pos))
                continue;
            var be = level.getBlockEntity(pos);
            if (be instanceof LineSignalBlockEntity signal && (signal.aspect() == Aspect.STOP || signal.aspect() == Aspect.OFF))
                return true;
            if (be instanceof PointMachineBlockEntity points && (points.moving() || points.position() == Route.Setting.REVERSE))
                return true;
        }
        return false;
    }

    public boolean reduced() {
        return reduced;
    }

    @Override
    public int shown() {
        if (!powered())
            return 0;
        return SpeedSign.kmh(reduced ? low : high);
    }

    @Override
    public int forTrains() {
        return powered() ? shown() : SpeedSign.kmh(Math.min(low, high));
    }

    @Override
    public void tick() {
        super.tick();
        if (level.isClientSide)
            return;
        boolean now = restricted();
        if (now != reduced) {
            reduced = now;
            notifyUpdate();
        }
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putInt("High", high);
        tag.putInt("Low", low);
        ListTag list = new ListTag();
        for (BlockPos pos : watched)
            list.add(NbtUtils.writeBlockPos(pos));
        tag.put("Watched", list);
        tag.putBoolean("Reduced", reduced);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        high = tag.contains("High") ? Math.clamp(tag.getInt("High"), 0, STEPS - 1) : 23;
        low = tag.contains("Low") ? Math.clamp(tag.getInt("Low"), 0, STEPS - 1) : 11;
        watched.clear();
        for (Tag entry : tag.getList("Watched", Tag.TAG_INT_ARRAY))
            NbtUtils.readBlockPos(wrap(entry), "P").ifPresent(watched::add);
        reduced = tag.getBoolean("Reduced");
    }

    private static CompoundTag wrap(Tag entry) {
        CompoundTag tag = new CompoundTag();
        tag.put("P", entry);
        return tag;
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        supplyTooltip(tooltip);
        tooltip.add(Component.literal("     ").append(Component.translatable("powergrid_catenary.sign.limit",
                SpeedUnit.shown(forTrains()))).withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.literal("     ").append(Component.translatable(watched.isEmpty() ? "powergrid_catenary.sign.unlinked"
                : reduced ? "powergrid_catenary.sign.reduced" : "powergrid_catenary.sign.normal", watched.size())).withStyle(ChatFormatting.GRAY));
        return true;
    }
}
