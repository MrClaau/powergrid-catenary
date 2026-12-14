package com.clau.catenary.client;

import com.clau.catenary.link.LightControl;
import com.clau.catenary.link.LinkPacket;
import com.clau.catenary.menu.ChoiceMenu;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

/**
 * Asks what a switch is to control of a lamp, on the screen Create has for such things. It opens at once; whoever lets go right
 * away gets to choose with a click.
 */
public class LinkScreen extends ValueSettingsScreen {
    private static final int CLICK = 6;
    private final BlockPos pos;
    private final InteractionHand hand;
    private int age;

    private LinkScreen(BlockPos pos, InteractionHand hand, LightControl now) {
        super(pos, ChoiceMenu.board(Component.translatable("powergrid_catenary.link.title"), List.of(LightControl.values())),
                new ValueSettingsBehaviour.ValueSettings(0, now.ordinal()), hovered -> {}, 0);
        this.pos = pos;
        this.hand = hand;
    }

    public static void open(BlockPos pos, InteractionHand hand, LightControl now) {
        Minecraft.getInstance().setScreen(new LinkScreen(pos, hand, now));
    }

    @Override
    public void tick() {
        super.tick();
        age++;
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        // Any button will do for the click.
        if (age > CLICK)
            saveAndClose(x, y);
        return true;
    }

    @Override
    public boolean keyReleased(int key, int scan, int modifiers) {
        return age <= CLICK || super.keyReleased(key, scan, modifiers);
    }

    @Override
    protected void saveAndClose(double x, double y) {
        int chosen = getClosestCoordinate((int) x, (int) y).value();
        PacketDistributor.sendToServer(new LinkPacket(pos, hand == InteractionHand.OFF_HAND, LightControl.values()[Math.clamp(chosen, 0, 1)]));
        onClose();
    }
}
