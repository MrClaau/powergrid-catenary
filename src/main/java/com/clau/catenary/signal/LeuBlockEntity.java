package com.clau.catenary.signal;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.balise.Telegram;
import com.clau.catenary.menu.BarMenu;
import com.clau.catenary.menu.MenuSlot;
import com.simibubi.create.foundation.blockEntity.behaviour.BehaviourType;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * See {@link LeuBlock}. It reads an aspect on one channel and puts the message for the balises on another, as
 * {@link Telegram#leuCode}: 0, which is also what is there without it, leaves them with their default message.
 */
public class LeuBlockEntity extends LinesideBlockEntity {
    private static final BehaviourType<BarMenu> IN_MENU = new BehaviourType<>("powergrid_catenary_leu_in");
    private static final BehaviourType<BarMenu> OUT_MENU = new BehaviourType<>("powergrid_catenary_leu_out");
    private static final int[] CONTROL = {LeuBlock.CONTROL};

    private int in, out = 1;
    private int read;
    private boolean wired;

    public LeuBlockEntity(BlockPos pos, BlockState state) {
        super(PowerGridCatenary.LEU_BE.get(), pos, state);
    }

    @Override
    protected float watts() {
        return 30;
    }

    @Override
    protected int terminals() {
        return 3;
    }

    @Override
    public int[] controlTerminals() {
        return CONTROL;
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        behaviours.add(channelMenu("powergrid_catenary.menu.channel_in", IN_MENU, 0, new MenuSlot(0, () -> 2), () -> in, c -> in = c));
        behaviours.add(channelMenu("powergrid_catenary.menu.channel_out", OUT_MENU, 1, new MenuSlot(1, () -> 2), () -> out, c -> out = c));
    }

    /** Whether it can work: with power, and not reading what it writes itself. */
    private boolean working() {
        return powered() && in != out;
    }

    /** The message it gives the balises. */
    public Telegram telegram() {
        return working() ? Telegram.ofLeu(Telegram.leuCode(Aspect.ofCode(read))) : Telegram.DEFAULT;
    }

    @Override
    public void emit(int terminal, int[] channels) {
        if (working())
            channels[out] = Telegram.leuCode(Aspect.ofCode(read));
    }

    @Override
    public void receive(int terminal, int[] channels, int members) {
        read = channels[in];
        wired = members > 1;
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        if (!level.isClientSide)
            sendData();
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putInt("In", in);
        tag.putInt("Out", out);
        if (clientPacket) {
            tag.putInt("Read", read);
            tag.putBoolean("Wired", wired);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        in = Math.clamp(tag.getInt("In"), 0, 15);
        out = Math.clamp(tag.contains("Out") ? tag.getInt("Out") : 1, 0, 15);
        if (clientPacket) {
            read = tag.getInt("Read");
            wired = tag.getBoolean("Wired");
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        supplyTooltip(tooltip);
        if (in == out)
            tooltip.add(line("same_channel").withStyle(ChatFormatting.RED));
        if (!wired)
            tooltip.add(line("no_cable").withStyle(ChatFormatting.GOLD));
        tooltip.add(line("reads", Component.translatable(Aspect.ofCode(read).key()), in + 1).withStyle(ChatFormatting.GRAY));
        tooltip.add(line("sends", telegram().describe(), out + 1).withStyle(ChatFormatting.AQUA));
        return true;
    }
}
