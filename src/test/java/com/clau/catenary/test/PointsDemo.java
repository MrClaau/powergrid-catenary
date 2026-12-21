package com.clau.catenary.test;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.balise.Telegram;
import com.clau.catenary.interlocking.RouteIndicatorBlockEntity;
import com.clau.catenary.onboard.DmiBlockEntity;
import com.clau.catenary.onboard.EvcBlockEntity;
import com.clau.catenary.speed.DynamicSpeedSignBlockEntity;
import com.clau.catenary.speed.SpeedUnit;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.trains.track.TrackShape;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.patryk3211.powergrid.collections.ModdedBlocks;
import org.patryk3211.powergrid.collections.ModdedItems;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.creative.CreativeSourceBlockEntity;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;
import org.patryk3211.powergrid.electricity.wire.HangingWireEntity;

/**
 * Started with -Pdemo=points: a fork with its switch machine, a route indicator, a fixed and a dynamic speed sign on
 * girders, and the cab screen; photographed with the switch set to the branch in km/h, then straight on in mph.
 */
@EventBusSubscriber(modid = PowerGridCatenary.ID, value = Dist.CLIENT)
public class PointsDemo {
    private static final boolean ON = "points".equals(System.getProperty("catenary.demo"));
    private static final int Y = -60;
    private static final BlockPos MACHINE = new BlockPos(-1, Y, 2), INDICATOR = new BlockPos(-3, Y + 2, 2), SIGN = new BlockPos(-8, Y + 2, 2),
            DYNAMIC = new BlockPos(-13, Y + 2, 2), DMI = new BlockPos(0, Y + 1, -8), EVC = new BlockPos(2, Y, -8), ANTENNA = new BlockPos(-2, Y, -8),
            DMI_TOP = new BlockPos(-1, Y + 1, -8), BALISE = new BlockPos(6, Y, -12), LIGHT = new BlockPos(8, Y, -12);
    private static boolean started;
    private static int ticks;

    @SubscribeEvent
    static void client(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (!ON)
            return;
        if (mc.screen instanceof TitleScreen && mc.getOverlay() == null && !started) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            SpeedUnit.choose(SpeedUnit.KMH);
            GameRules rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            String world = "points" + System.currentTimeMillis();
            mc.createWorldOpenFlows().createFreshLevel(world,
                    new LevelSettings(world, GameType.CREATIVE, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(1, false, false),
                    reg -> reg.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), mc.screen);
            return;
        }
        if (mc.player == null || mc.level == null)
            return;
        ticks++;
        var server = mc.getSingleplayerServer();
        if (ticks == 20)
            mc.player.connection.sendCommand("time set 6000");
        // Built in creative, which lays curves without counting track; looked at as a spectator.
        if (ticks == 40)
            server.execute(() -> build(server.overworld()));
        if (ticks == 50)
            mc.player.connection.sendCommand("gamemode spectator");
        if (ticks == 70)
            server.execute(() -> aim(server.overworld()));
        Vec3[][] shots = {
                {new Vec3(-17, Y + 5, -5), new Vec3(2, Y + 1, 5)},
                {new Vec3(-11.5, Y + 2.6, 1.2), new Vec3(-8, Y + 2.5, 2.5)},
                {new Vec3(-16.5, Y + 2.6, 1.2), new Vec3(-13, Y + 2.5, 2.5)},
                {new Vec3(-6.5, Y + 2.6, 1.2), new Vec3(-3, Y + 2.5, 2.5)},
                {new Vec3(0.5, Y + 2.0, -9.8), new Vec3(0.5, Y + 1.2, -8.4)},
                {new Vec3(-17, Y + 5, -5), new Vec3(2, Y + 1, 5)},
                {new Vec3(-6.5, Y + 2.6, 1.2), new Vec3(-3, Y + 2.5, 2.5)},
                {new Vec3(-11.5, Y + 2.6, 1.2), new Vec3(-8, Y + 2.5, 2.5)},
                {new Vec3(-16.5, Y + 2.6, 1.2), new Vec3(-13, Y + 2.5, 2.5)},
                {new Vec3(0.5, Y + 2.0, -9.8), new Vec3(0.5, Y + 1.2, -8.4)},
                {new Vec3(-30, Y + 3, 1.5), new Vec3(0, Y + 2, 2.5)},
                {new Vec3(-3.5, Y + 2.2, -11.5), new Vec3(0, Y + 1.3, -8)},
        };
        if (ticks == 100 + 30 * 4 + 26) {
            SpeedUnit.choose(SpeedUnit.MPH);
            server.execute(() -> server.overworld().setBlockAndUpdate(MACHINE.east(), Blocks.AIR.defaultBlockState()));
        }
        if (ticks > 40) {
            mc.options.hideGui = true;
            int shot = Math.min(shots.length - 1, Math.max(0, (ticks - 100) / 30));
            Vec3 eye = shots[shot][0], at = shots[shot][1];
            mc.player.moveTo(eye.x, eye.y - mc.player.getEyeHeight(), eye.z);
            mc.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, at);
            if (ticks >= 100 && (ticks - 100) % 30 == 25)
                Screenshot.grab(mc.gameDirectory, "points" + shot + ".png", mc.getMainRenderTarget(), m -> {});
            if (ticks == 100 + 30 * shots.length) {
                SpeedUnit.choose(SpeedUnit.KMH);
                mc.stop();
            }
        }
    }

    private static void build(ServerLevel level) {
        var line = new CurveLine(level, level.getServer().getPlayerList().getPlayers().get(0));
        BlockPos start = new BlockPos(-24, Y, 0);
        line.track(start, 1, 0, 50, TrackShape.XO);
        BlockPos fork = new BlockPos(4, Y, 0), branchEnd = fork.offset(15, 0, 15);
        line.track(branchEnd, 0, 1, 10, TrackShape.ZO);
        line.curve(fork, new Vec3(1, 0, 0), branchEnd, new Vec3(0, 0, 1), false);
        var facing = HorizontalElectricBlock.HORIZONTAL_FACING;
        level.setBlockAndUpdate(MACHINE, PowerGridCatenary.POINT_MACHINE.get().defaultBlockState().setValue(facing, Direction.WEST));
        level.setBlockAndUpdate(MACHINE.east(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        for (BlockPos board : new BlockPos[]{INDICATOR, SIGN, DYNAMIC})
            for (int y = Y; y <= Y + 3; y++)
                level.setBlockAndUpdate(new BlockPos(board.getX() + 1, y, board.getZ()), AllBlocks.METAL_GIRDER.get().defaultBlockState());
        level.setBlockAndUpdate(INDICATOR, PowerGridCatenary.ROUTE_INDICATOR.get().defaultBlockState().setValue(facing, Direction.WEST));
        level.setBlockAndUpdate(DYNAMIC, PowerGridCatenary.DYNAMIC_SPEED_SIGN.get().defaultBlockState().setValue(facing, Direction.WEST));
        level.setBlockAndUpdate(SIGN, PowerGridCatenary.SPEED_SIGN.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.WEST));
        BlockPos supply = new BlockPos(-6, Y, 6);
        level.setBlockAndUpdate(supply, ModdedBlocks.CREATIVE_VOLTAGE_SOURCE.get().defaultBlockState());
        ((CreativeSourceBlockEntity) level.getBlockEntity(supply)).setValue(120);
        level.setBlockAndUpdate(BALISE, PowerGridCatenary.FIXED_BALISE.get().defaultBlockState().setValue(facing, Direction.WEST));
        level.setBlockAndUpdate(LIGHT, PowerGridCatenary.LINE_SIGNAL.get().defaultBlockState().setValue(facing, Direction.WEST));
        for (BlockPos load : new BlockPos[]{MACHINE, INDICATOR, DYNAMIC, LIGHT})
            for (int i = 0; i < 2; i++)
                level.addFreshEntity(HangingWireEntity.create(level, new BlockWireEndpoint(supply, i), new BlockWireEndpoint(load, i),
                        new net.minecraft.world.item.ItemStack(ModdedItems.WIRE.get(), 32), null));
        // A piece of a cab: the screen on a wall, with the EVC and the antenna beside it.
        for (int x = -3; x <= 3; x++)
            for (int y = Y; y <= Y + 2; y++)
                level.setBlockAndUpdate(new BlockPos(x, y, -7), Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState());
        level.setBlockAndUpdate(DMI.below(), Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState());
        // A second screen in the upper half of its block, as it hangs under a shelf.
        level.setBlockAndUpdate(DMI_TOP.above(), Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState());
        level.setBlockAndUpdate(DMI_TOP, PowerGridCatenary.DMI.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH)
                .setValue(com.clau.catenary.onboard.DmiBlock.HALF, net.minecraft.world.level.block.state.properties.Half.TOP));
        level.setBlockAndUpdate(DMI, PowerGridCatenary.DMI.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH));
        level.setBlockAndUpdate(EVC, PowerGridCatenary.EVC.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH));
        level.setBlockAndUpdate(ANTENNA, PowerGridCatenary.BALISE_ANTENNA.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH));
    }

    private static void aim(ServerLevel level) {
        var be = level.getBlockEntity(MACHINE);
        var tag = be.saveWithoutMetadata(level.registryAccess());
        tag.put("TargetTrack", net.minecraft.nbt.NbtUtils.writeBlockPos(new BlockPos(0, 0, -2)));
        tag.putBoolean("TargetDirection", true);
        be.loadWithComponents(tag, level.registryAccess());
        ((com.simibubi.create.foundation.blockEntity.SmartBlockEntity) be).notifyUpdate();
        ((RouteIndicatorBlockEntity) level.getBlockEntity(INDICATOR)).link(MACHINE, be);
        ((DynamicSpeedSignBlockEntity) level.getBlockEntity(DYNAMIC)).link(MACHINE, be);
        ((DmiBlockEntity) level.getBlockEntity(DMI)).link(EVC, level.getBlockEntity(EVC));
        ((DmiBlockEntity) level.getBlockEntity(DMI_TOP)).link(EVC, level.getBlockEntity(EVC));
        EvcBlockEntity evc = (EvcBlockEntity) level.getBlockEntity(EVC);
        evc.take(new Telegram(Telegram.Kind.ETCS_START, 0));
        // What a balise would tell of the line ahead: a switch, a limit of 80 and a signal at stop.
        var balise = level.getBlockEntity(BALISE);
        var btag = balise.saveWithoutMetadata(level.registryAccess());
        btag.putInt("Speed", 7);
        balise.loadWithComponents(btag, level.registryAccess());
        evc.take(new Telegram(Telegram.Kind.SPEED, 120), java.util.List.of(
                new com.clau.catenary.onboard.LookAhead.Target(com.clau.catenary.onboard.LookAhead.Kind.SWITCH, 140, MACHINE, false),
                new com.clau.catenary.onboard.LookAhead.Target(com.clau.catenary.onboard.LookAhead.Kind.BALISE, 260, BALISE, true),
                new com.clau.catenary.onboard.LookAhead.Target(com.clau.catenary.onboard.LookAhead.Kind.SIGNAL, 380, LIGHT, true)));
    }
}
