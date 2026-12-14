package com.clau.catenary.test;

import net.minecraft.core.BlockPos;
import org.patryk3211.powergrid.electricity.creative.CreativeSourceBlockEntity;
import org.patryk3211.powergrid.electricity.wire.HangingWireEntity;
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
public class RoofDemo {
    private static int ticks = -1;

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (!"rooflook".equals(System.getProperty("catenary.demo")))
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
            case 100 -> {
                var server = mc.getSingleplayerServer();
                server.execute(() -> build(server.overworld()));
                c.sendCommand("item replace entity @s hotbar.0 with powergrid_catenary:roof_transformer");
            }
            case 900 -> mc.stop();
            default -> {
            }
        }
        if (ticks < 120 || ticks >= 899)
            return;
        int shot = (ticks - 120) / 40;
        double[][] v = {{4, -55.5, 6, 0, -58.5, 0}, {0, -54, 2.2, 0, -58, 0}, {2.5, -57.6, 3, 0, -58, 0}, {0.5, -59.95, 0.95, 0.5, -57.9, 0.5}, {-3, -56.4, 2.2, 0, -58, 0}, {6, -55, 7, 6, -58, 0}, {9.5, -56.5, 3, 6.5, -58, 0}, {-3, -56.5, 0.5, 0, -57.8, 0.5}, {13, -57, 4, 11, -58.5, 0}};
        if (shot >= v.length + 1) {
            ticks = 899;
            return;
        }
        if (shot == v.length) {
            mc.options.hideGui = false;
            if ((ticks - 120) % 40 == 1)
                c.sendCommand("gamemode creative");
        }
        double[] a = v[Math.min(shot, v.length - 1)];
        mc.player.moveTo(a[0], a[1] - mc.player.getEyeHeight(), a[2]);
        mc.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, new net.minecraft.world.phys.Vec3(a[3], a[4], a[5]));
        if ((ticks - 120) % 40 >= (shot == 1 ? 36 : 39))
            Screenshot.grab(mc.gameDirectory, "trafo" + shot + "_" + (ticks - 120) % 40 + ".png", mc.getMainRenderTarget(), m -> {});
    }

    private static void build(net.minecraft.server.level.ServerLevel level) {
        var block = com.clau.catenary.PowerGridCatenary.ROOF_TRANSFORMER.get();
        var part = com.clau.catenary.transformer.RoofTransformerBlock.PART;
        var face = org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock.HORIZONTAL_FACING;
        for (int x = -4; x <= 13; x++)
            for (int z = -1; z <= 1; z++)
                level.setBlockAndUpdate(new BlockPos(x, -59, z), net.minecraft.world.level.block.Blocks.WHITE_CONCRETE.defaultBlockState());
        for (int x : new int[]{0, 6}) {
            BlockPos main = new BlockPos(x, -58, 0);
            level.setBlockAndUpdate(main.below(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            com.clau.catenary.transformer.RoofTransformerBlock.fill(level, main, block.defaultBlockState().setValue(part, com.clau.catenary.transformer.RoofPart.MIDDLE).setValue(face, net.minecraft.core.Direction.EAST));
        }
        level.setBlockAndUpdate(new BlockPos(11, -58, 0), block.defaultBlockState().setValue(face, net.minecraft.core.Direction.EAST));
        var be = (com.clau.catenary.transformer.RoofTransformerBlockEntity) level.getBlockEntity(new BlockPos(0, -58, 0));
        var wire = org.patryk3211.powergrid.collections.ModdedItems.WIRE.get();
        be.makePrimary(0, 1, 216, wire);
        be.makeSecondary(2, 3, 18, wire);
        BlockPos source = new BlockPos(1, -60, 3);
        level.setBlockAndUpdate(source, org.patryk3211.powergrid.collections.ModdedBlocks.CREATIVE_VOLTAGE_SOURCE.getDefaultState());
        ((CreativeSourceBlockEntity) level.getBlockEntity(source)).setValue(250);
        // Fed from below, through the roof.
        for (int k = 0; k < 2; k++)
            level.addFreshEntity(HangingWireEntity.create(level, new org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint(source, k),
                    new org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint(new BlockPos(0, -58, 0), k + 2), new net.minecraft.world.item.ItemStack(wire, 3), null));
    }
}
