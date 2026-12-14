package com.clau.catenary.test;

import com.clau.catenary.PowerGridCatenary;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Started with -Pdemo=tests: runs the tests in a flat world near the origin, takes screenshots and quits. */
@EventBusSubscriber(modid = PowerGridCatenary.ID, value = Dist.CLIENT)
public class Demo {
    private static int ticks = -1;

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (!"tests".equals(System.getProperty("catenary.demo")))
            return;
        if (ticks < 0 && mc.screen instanceof TitleScreen && mc.getOverlay() == null) {
            ticks = 0;
            mc.options.pauseOnLostFocus = false;
            mc.options.hideGui = true;
            GameRules rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("demo" + System.currentTimeMillis(),
                    new LevelSettings("demo", GameType.CREATIVE, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(1, false, false),
                    reg -> reg.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.level == null)
            return;
        ticks++;
        var c = mc.player.connection;
        switch (ticks) {
            case 60 -> {
                c.sendCommand("time set 6000");
                c.sendCommand("gamemode spectator");
                c.sendCommand("tp @s 0 -60 0");
            }
            case 80 -> c.sendCommand("test runall");
            case 2000 -> mc.stop();
            default -> {
            }
        }
        // Follow whichever pantograph is running.
        if (ticks > 80 && CatenaryTests.watch != null) {
            var at = CatenaryTests.watch;
            int angle = (ticks / 40) % 3;
            double dx = new double[]{-3, 1, 5}[angle], dy = new double[]{1.5, 0.8, 3}[angle], dz = new double[]{5, 4.5, 5}[angle];
            var eye = at.add(dx, dy, dz);
            mc.player.moveTo(eye.x, eye.y - mc.player.getEyeHeight(), eye.z);
            mc.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, at.add(0, 1, 0));
            if (ticks % 40 == 38)
                Screenshot.grab(mc.gameDirectory, "demo" + ticks + ".png", mc.getMainRenderTarget(), m -> System.out.println("DEMO " + m.getString()));
        }
        if (CatenaryTests.done >= 2 && ticks < 1990)
            ticks = 1990;
    }
}
