package com.clau.catenary.test;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.support.CantileverBlock;
import com.simibubi.create.content.trains.track.TrackShape;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;
import org.patryk3211.powergrid.electricity.wire.HangingWireEntity;

import java.util.ArrayList;
import java.util.List;

/** Started with -Pdemo=armreload: arms turned by hand, the world left and opened again, and where the client draws the wires. */
@EventBusSubscriber(modid = PowerGridCatenary.ID, value = Dist.CLIENT)
public class ReloadDemo {
    private static final boolean ON = "armreload".equals(System.getProperty("catenary.demo"));
    private static final int Y = -60;
    private static String world;
    private static boolean reloaded, built;
    private static int ticks;

    @SubscribeEvent
    static void client(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (!ON)
            return;
        if (mc.screen instanceof TitleScreen && mc.getOverlay() == null) {
            mc.options.pauseOnLostFocus = false;
            // Short, so that one end of a wire can be in a chunk the client does not have yet.
            mc.options.renderDistance().set(6);
            ticks = 0;
            if (world == null) {
                world = "armreload" + System.currentTimeMillis();
                GameRules rules = new GameRules();
                rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
                rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
                mc.createWorldOpenFlows().createFreshLevel(world,
                        new LevelSettings(world, GameType.CREATIVE, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT),
                        new WorldOptions(1, false, false),
                        reg -> reg.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), mc.screen);
            } else {
                reloaded = true;
                System.out.println("ARMRELOAD reopening the world");
                mc.createWorldOpenFlows().openWorld(world, () -> {});
            }
            return;
        }
        if (mc.player == null || mc.level == null)
            return;
        ticks++;
        if (ticks == 30 && !reloaded) {
            mc.player.connection.sendCommand("time set 6000");
            mc.player.connection.sendCommand("gamemode spectator");
        }
        if (ticks > 40) {
            mc.options.hideGui = true;
            // After the reload, first far away, so that the last arm's chunk is not sent, then walk up to it.
            double x = !reloaded ? -6 : ticks > 200 ? 118 : -90;
            mc.player.moveTo(x, Y + 9 - mc.player.getEyeHeight(), -10);
            mc.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, new Vec3(x + 25, Y + 4, 0));
            if (!reloaded && ticks >= 100 && ticks < 140) {
                // Close to the first arm and the girders it hangs from.
                Vec3 eye = ticks < 120 ? new Vec3(6.5, Y + 7.5, -5) : new Vec3(-1.5, Y + 6.8, -4.5);
                mc.player.moveTo(eye.x, eye.y - mc.player.getEyeHeight(), eye.z);
                mc.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, new Vec3(2.5, Y + 6.8, -1));
                if (ticks == 115 || ticks == 135)
                    Screenshot.grab(mc.gameDirectory, "girder" + ticks + ".png", mc.getMainRenderTarget(), m -> {});
            }
        }
        if (reloaded && ticks == 300) {
            // As when the wire reaches the client before the chunk with the far arm: Power Grid works out its ends without that arm.
            var far = new net.minecraft.world.level.ChunkPos(new BlockPos(200, Y, -2));
            mc.level.getChunkSource().drop(far);
            for (var wire : mc.level.getEntitiesOfClass(HangingWireEntity.class, new AABB(-20, Y - 5, -20, 260, Y + 20, 30)))
                if (((BlockWireEndpoint) wire.getEndpoint2()).getPos().getX() == 200 || ((BlockWireEndpoint) wire.getEndpoint1()).getPos().getX() == 200) {
                    wire.grabEndpointPositions();
                    wire.updateCurveParams();
                }
            report(mc, "chunkmissing");
            var server = mc.getSingleplayerServer();
            server.execute(() -> {
                var player = server.getPlayerList().getPlayers().get(0);
                player.connection.chunkSender.markChunkPendingToSend(server.overworld().getChunk(far.x, far.z));
            });
        }
        if (ticks == 160 || ticks == 260 || ticks == 302 || ticks == 340 || ticks == 400) {
            report(mc, (reloaded ? "after" : "before") + ticks);
            Screenshot.grab(mc.gameDirectory, "armreload_" + (reloaded ? "after" : "before") + ticks + ".png", mc.getMainRenderTarget(), m -> {});
        }
        if (ticks == 420) {
            if (reloaded) {
                mc.stop();
            } else {
                mc.level.disconnect();
                mc.disconnect(new TitleScreen());
            }
        }
    }

    /** How far each end of each wire is drawn from where the server has it. */
    private static void report(Minecraft mc, String when) {
        var server = mc.getSingleplayerServer().overworld();
        int wrong = 0, all = 0;
        for (var wire : mc.level.getEntitiesOfClass(HangingWireEntity.class, new AABB(-20, Y - 5, -20, 260, Y + 20, 30))) {
            if (!(server.getEntity(wire.getUUID()) instanceof HangingWireEntity real))
                continue;
            if (real.terminalPos1 == null || real.terminalPos2 == null) {
                System.out.println("ARMRELOAD " + when + " the server has no ends yet for " + ((BlockWireEndpoint) wire.getEndpoint1()).getPos());
                continue;
            }
            double off = Math.max(wire.terminalPos1 == null ? 99 : wire.terminalPos1.distanceTo(real.terminalPos1), wire.terminalPos2 == null ? 99 : wire.terminalPos2.distanceTo(real.terminalPos2));
            all++;
            if (off > 0.01) {
                wrong++;
                System.out.printf("ARMRELOAD %s wire %s-%s drawn %.2f off%n", when, ((BlockWireEndpoint) wire.getEndpoint1()).getPos(), ((BlockWireEndpoint) wire.getEndpoint2()).getPos(), off);
            }
        }
        System.out.printf("ARMRELOAD %s: %d of %d wires out of place%n", when, wrong, all);
    }

    @SubscribeEvent
    static void server(ServerTickEvent.Post event) {
        if (!ON || built || reloaded || event.getServer().getPlayerList().getPlayers().isEmpty() || ticks < 50)
            return;
        built = true;
        ServerLevel level = event.getServer().overworld();
        var line = new CurveLine(level, event.getServer().getPlayerList().getPlayers().get(0));
        BlockPos start = new BlockPos(0, Y, 0);
        line.track(start, 1, 0, 230, TrackShape.XO);
        var way = CurveLine.straight(start.getBottomCenter(), start.getBottomCenter().add(229, 0, 0));
        List<BlockPos> arms = new ArrayList<>();
        // The last span long, so that its far end's chunk reaches the client a while after the wire does.
        int[] at = {20, 420, 810, 1300, 2000};
        for (int i = 0; i < at.length; i++) {
            arms.add(line.arm(way, at[i], false, 6));
            if (i > 0)
                line.wire(arms.get(i - 1), arms.get(i));
        }
        // Every other arm turned and moved, as with the menu.
        for (int i = 1; i < arms.size(); i += 2) {
            BlockPos arm = arms.get(i);
            var state = level.getBlockState(arm).setValue(CantileverBlock.TURN, i == 3 ? 2 : 4).setValue(CantileverBlock.HALF, true);
            level.setBlockAndUpdate(arm, state);
            ((CantileverBlock) state.getBlock()).refreshConnectionEntities(level, arm);
        }
        System.out.println("ARMRELOAD built " + arms);
    }
}
