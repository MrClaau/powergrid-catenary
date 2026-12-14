package com.clau.catenary.client;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.menu.BarMenu;
import com.clau.catenary.menu.ChoiceMenu;
import com.clau.catenary.menu.HoldMenu;
import com.simibubi.create.CreateClient;
import com.simibubi.create.content.equipment.goggles.GogglesItem;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBox;
import com.simibubi.create.foundation.utility.CreateLang;
import net.createmod.catnip.outliner.Outliner;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.List;

/** Draws the boxes of the menus on the block that is pointed at, the way Create does for its own. */
@EventBusSubscriber(modid = PowerGridCatenary.ID, value = Dist.CLIENT)
public final class MenuBoxes {
    private static final AABB BOX = new AABB(-.5, -.5, -.125, .5, .5, .375);

    private MenuBoxes() {
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.player.isSpectator() || !(mc.hitResult instanceof BlockHitResult hit)
                || !(mc.level.getBlockEntity(hit.getBlockPos()) instanceof SmartBlockEntity be))
            return;
        boolean free = true;
        for (var behaviour : be.getAllBehaviours()) {
            if (!(behaviour instanceof HoldMenu menu) || !menu.isActive())
                continue;
            boolean meant = menu.testHit(hit.getLocation()) && !menu.bypassesInput(mc.player.getMainHandItem()) && free;
            ValueBox box = switch (menu) {
                case ChoiceMenu<?> choice -> new ValueBox.IconValueBox(menu.label(), choice.get(), BOX, hit.getBlockPos());
                case BarMenu bar -> new ValueBox.TextValueBox(menu.label(), BOX, hit.getBlockPos(), Component.literal(bar.text()));
                default -> null;
            };
            if (box == null)
                continue;
            // While one is lit up, Create leaves out what the goggles show.
            box.passive(!meant || GogglesItem.isWearingGoggles(mc.player)).wideOutline();
            Outliner.getInstance().showOutline(menu, box.transform(menu.getSlotPositioning())).highlightFace(hit.getDirection());
            if (meant) {
                free = false;
                hint(menu.label());
            }
        }
    }

    static void hint(MutableComponent label) {
        CreateClient.VALUE_SETTINGS_HANDLER.showHoverTip(List.of(label.copy(), CreateLang.translateDirect("gui.value_settings.hold_to_edit")));
    }
}
