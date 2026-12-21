package com.clau.catenary.test;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.light.LightBulb;
import com.clau.catenary.light.LightColor;
import com.clau.catenary.light.TrainLightBlock;
import com.clau.catenary.pantograph.PantographBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;

/** Started with -Pdemo=look: diamond pantographs and lights with and without a bulb, photographed from a few sides. */
@EventBusSubscriber(modid = PowerGridCatenary.ID, value = Dist.CLIENT)
public class LookDemo {
    private static final boolean ON = "look".equals(System.getProperty("catenary.demo"));
    private static final int Y = -60;
    private static boolean started, built;
    private static int ticks;

    @SubscribeEvent
    static void client(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (!ON)
            return;
        if (mc.screen instanceof TitleScreen && mc.getOverlay() == null && !started) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            GameRules rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            String world = "look" + System.currentTimeMillis();
            mc.createWorldOpenFlows().createFreshLevel(world,
                    new LevelSettings(world, GameType.CREATIVE, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(1, false, false),
                    reg -> reg.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), mc.screen);
            return;
        }
        if (mc.player == null || mc.level == null)
            return;
        ticks++;
        if (ticks == 20) {
            mc.player.connection.sendCommand("time set 6000");
            mc.player.connection.sendCommand("gamemode spectator");
        }
        if (ticks == 70) {
            var server = mc.getSingleplayerServer();
            server.execute(() -> aim(server.overworld()));
        }
        if (ticks == 40 && !built) {
            built = true;
            var server = mc.getSingleplayerServer();
            server.execute(() -> build(server.overworld()));
        }
        if (ticks > 40) {
            mc.options.hideGui = true;
            double tzView = 50.5;
            Vec3[][] shots = {
                    {new Vec3(-3, Y + 4, -6), new Vec3(4, Y + 1.5, 0)},
                    {new Vec3(4, Y + 3, 9), new Vec3(4, Y + 1.5, 0)},
                    {new Vec3(12, Y + 2.5, -3), new Vec3(4, Y + 1.5, 0)},
                    {new Vec3(3, Y + 1.4, 3.6), new Vec3(3, Y + 0.9, 7)},
                    {new Vec3(3, Y + 1.4, 10.4), new Vec3(3, Y + 0.9, 7)},
                    {new Vec3(9, Y + 3, 16.5), new Vec3(8, Y + 5.6, 20.5)},
                    {new Vec3(9, Y + 3, 28.5), new Vec3(8, Y + 5.6, 32.5)},
                    {new Vec3(-5.5, Y + 6.2, 21.5), new Vec3(-9, Y + 6.3, 17.6)},
                    {new Vec3(-5.5, Y + 6.2, 33.5), new Vec3(-9, Y + 6.3, 29.6)},
                    {new Vec3(-5.5, Y + 2.6, tzView + 1.6), new Vec3(20, Y + 4.4, tzView)},
                    {new Vec3(2.2, Y + 4, tzView + 1.2), new Vec3(4.5, Y + 5.2, tzView)},
                    {new Vec3(-7, Y + 2.4, 69.2), new Vec3(16, Y + 1.2, 72.5)},
                    {new Vec3(-2.2, Y + 1.8, 71.4), new Vec3(0.5, Y + 1.5, 72.5)},
                    {new Vec3(-6.5, Y + 2.6, 67.5), new Vec3(-3, Y + 0.2, 71.5)},
                    {new Vec3(5.5, Y + 2.2, 67.8), new Vec3(8.5, Y, 70.5)},
                    {new Vec3(36, Y + 2.2, 70.4), new Vec3(32.5, Y + 1.3, 72.5)},
                    // the signals from afar, by day and by night
                    {new Vec3(-45, Y + 2.2, 71.5), new Vec3(16, Y + 1.8, 72.5)},
                    {new Vec3(-45, Y + 2.2, 71.5), new Vec3(16, Y + 1.8, 72.5)},
                    {new Vec3(-7, Y + 2.4, 69.2), new Vec3(16, Y + 1.2, 72.5)},
            };
            if (ticks == 100 + 30 * 17 - 20)
                mc.player.connection.sendCommand("time set 18000");
            int shot = Math.min(shots.length - 1, (ticks - 100) / 30);
            Vec3 eye = ticks < 100 ? shots[0][0] : shots[shot][0], at = ticks < 100 ? shots[0][1] : shots[shot][1];
            mc.player.moveTo(eye.x, eye.y - mc.player.getEyeHeight(), eye.z);
            mc.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, at);
            if (ticks >= 100 && (ticks - 100) % 30 == 25)
                Screenshot.grab(mc.gameDirectory, "look" + shot + ".png", mc.getMainRenderTarget(), m -> {});
            if (ticks == 100 + 30 * shots.length)
                mc.stop();
        }
    }

    private static void build(net.minecraft.server.level.ServerLevel level) {
        // A copper line on bright arms and an iron one on dark arms, side by side.
        var line = new CurveLine(level, level.getServer().getPlayerList().getPlayers().get(0));
        for (int i = 0; i < 2; i++) {
            BlockPos start = new BlockPos(-10, Y, 20 + 12 * i);
            line.track(start, 1, 0, 40, com.simibubi.create.content.trains.track.TrackShape.XO);
            line.wireItem = i == 0 ? PowerGridCatenary.CATENARY_WIRE.get() : PowerGridCatenary.IRON_CATENARY_WIRE.get();
            line.cantilever = i == 0 ? PowerGridCatenary.CANTILEVER.get() : PowerGridCatenary.DARK_CANTILEVER.get();
            line.hang(CurveLine.straight(start.getBottomCenter(), start.getBottomCenter().add(39, 0, 0)), 12, false, 6, null);
        }
        // A tunnel with the rigid catenary, hung from the roof every 10 blocks.
        int tz = 50;
        line.track(new BlockPos(-10, Y, tz), 1, 0, 40, com.simibubi.create.content.trains.track.TrackShape.XO);
        for (int x = -6; x <= 30; x++)
            for (int z = tz - 3; z <= tz + 3; z++)
                for (int y = 0; y <= 6; y++)
                    if (y == 6 || z == tz - 3 || z == tz + 3)
                        level.setBlockAndUpdate(new BlockPos(x, Y + y, z), (y == 3 && x % 4 == 0 ? Blocks.SEA_LANTERN : Blocks.STONE_BRICKS).defaultBlockState());
        BlockPos last = null;
        for (int x = -4; x <= 28; x += 8) {
            BlockPos mount = new BlockPos(x, Y + 5, tz);
            level.setBlockAndUpdate(mount, PowerGridCatenary.RIGID_MOUNT.get().defaultBlockState()
                    .setValue(org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock.HORIZONTAL_FACING, Direction.EAST));
            if (last != null)
                level.addFreshEntity(org.patryk3211.powergrid.electricity.wire.HangingWireEntity.create(level, new org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint(last, 0),
                        new org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint(mount, 0), new net.minecraft.world.item.ItemStack(PowerGridCatenary.RIGID_CATENARY.get(), 10), null));
            last = mount;
        }
        signalling(level, line);
        var diamond = PowerGridCatenary.DIAMOND_PANTOGRAPH.get();
        // Raised: red, white, blue; folded by redstone: green; and a single arm for comparison.
        DyeColor[] colors = {DyeColor.RED, DyeColor.WHITE, DyeColor.BLUE, DyeColor.GREEN};
        for (int i = 0; i < colors.length; i++) {
            BlockPos at = new BlockPos(-4 + i * 5, Y, 0);
            level.setBlockAndUpdate(at, diamond.defaultBlockState().setValue(PantographBlock.COLOR, colors[i]).setValue(HorizontalElectricBlock.HORIZONTAL_FACING, Direction.EAST));
            if (colors[i] == DyeColor.GREEN)
                level.setBlockAndUpdate(at.below(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        }
        level.setBlockAndUpdate(new BlockPos(18, Y, 0), PowerGridCatenary.PANTOGRAPH.get().defaultBlockState().setValue(HorizontalElectricBlock.HORIZONTAL_FACING, Direction.EAST));
        // Lights against a wall, facing north (towards the camera at z < 7): none, good, burnt, for both kinds.
        for (int x = 0; x < 7; x++)
            for (int y = 0; y < 3; y++)
                level.setBlockAndUpdate(new BlockPos(x, Y + y, 8), Blocks.STONE_BRICKS.defaultBlockState());
        LightBulb[] bulbs = LightBulb.values();
        for (int i = 0; i < 3; i++) {
            level.setBlockAndUpdate(new BlockPos(1 + 2 * i, Y, 7), PowerGridCatenary.HEADLIGHT.get().defaultBlockState()
                    .setValue(TrainLightBlock.FACING, Direction.NORTH).setValue(TrainLightBlock.COLOR, LightColor.WHITE).setValue(TrainLightBlock.BULB, bulbs[i]));
            level.setBlockAndUpdate(new BlockPos(1 + 2 * i, Y + 1, 7), PowerGridCatenary.MARKER_LIGHT.get().defaultBlockState()
                    .setValue(TrainLightBlock.FACING, Direction.NORTH).setValue(TrainLightBlock.COLOR, LightColor.RED).setValue(TrainLightBlock.BULB, bulbs[i]));
        }
    }

    private static final int SZ = 70;
    private static final int[] SIGNALS = {0, 16, 32};

    /**
     * Three light signals, the last without power: the middle one warns of it. A LEU with a
     * switchable balise before the first, and a fixed balise for a speed limit.
     */
    private static void signalling(net.minecraft.server.level.ServerLevel level, CurveLine line) {
        line.track(new BlockPos(-10, Y, SZ), 1, 0, 50, com.simibubi.create.content.trains.track.TrackShape.XO);
        var facing = HorizontalElectricBlock.HORIZONTAL_FACING;
        BlockPos previous = null;
        for (int i = SIGNALS.length - 1; i >= 0; i--) {
            BlockPos head = new BlockPos(SIGNALS[i], Y + 1, SZ + 2), supply = new BlockPos(SIGNALS[i] + 2, Y, SZ + 5);
            // on a girder of Create, which it holds on to from the front
            for (int y = Y; y <= Y + 3; y++)
                level.setBlockAndUpdate(new BlockPos(SIGNALS[i] + 1, y, SZ + 2), com.simibubi.create.AllBlocks.METAL_GIRDER.get().defaultBlockState());
            level.setBlockAndUpdate(head, PowerGridCatenary.LINE_SIGNAL.get().defaultBlockState().setValue(facing, Direction.WEST));
            level.setBlockAndUpdate(supply, org.patryk3211.powergrid.collections.ModdedBlocks.CREATIVE_VOLTAGE_SOURCE.get().defaultBlockState());
            ((org.patryk3211.powergrid.electricity.creative.CreativeSourceBlockEntity) level.getBlockEntity(supply)).setValue(i == SIGNALS.length - 1 ? 0 : 120);
            wire(level, supply, 0, head, 0, org.patryk3211.powergrid.collections.ModdedItems.WIRE.get());
            wire(level, supply, 1, head, 1, org.patryk3211.powergrid.collections.ModdedItems.WIRE.get());
            if (previous != null)
                wire(level, previous, 3, head, 2, PowerGridCatenary.CONTROL_CABLE.get());
            previous = head;
        }
        BlockPos leu = new BlockPos(-3, Y, SZ + 3), balise = new BlockPos(-3, Y, SZ + 2), speed = new BlockPos(8, Y, SZ + 2), supply = new BlockPos(-5, Y, SZ + 5);
        level.setBlockAndUpdate(leu, PowerGridCatenary.LEU.get().defaultBlockState().setValue(facing, Direction.NORTH));
        level.setBlockAndUpdate(balise, PowerGridCatenary.SWITCHABLE_BALISE.get().defaultBlockState().setValue(facing, Direction.NORTH));
        level.setBlockAndUpdate(speed, PowerGridCatenary.FIXED_BALISE.get().defaultBlockState().setValue(facing, Direction.NORTH));
        level.setBlockAndUpdate(supply, org.patryk3211.powergrid.collections.ModdedBlocks.CREATIVE_VOLTAGE_SOURCE.get().defaultBlockState());
        ((org.patryk3211.powergrid.electricity.creative.CreativeSourceBlockEntity) level.getBlockEntity(supply)).setValue(120);
        wire(level, supply, 0, leu, 0, org.patryk3211.powergrid.collections.ModdedItems.WIRE.get());
        wire(level, supply, 1, leu, 1, org.patryk3211.powergrid.collections.ModdedItems.WIRE.get());
        wire(level, previous, 3, leu, 2, PowerGridCatenary.CONTROL_CABLE.get());
        wire(level, leu, 2, balise, 0, PowerGridCatenary.CONTROL_CABLE.get());
    }

    /** Once the track graph is there: what Create's items do when they are placed. */
    private static void aim(net.minecraft.server.level.ServerLevel level) {
        java.util.List<BlockPos> aimed = new java.util.ArrayList<>();
        for (int x : SIGNALS)
            aimed.add(new BlockPos(x, Y + 1, SZ + 2));
        aimed.add(new BlockPos(-3, Y, SZ + 2));
        aimed.add(new BlockPos(8, Y, SZ + 2));
        for (BlockPos pos : aimed) {
            var be = level.getBlockEntity(pos);
            var tag = be.saveWithoutMetadata(level.registryAccess());
            tag.put("TargetTrack", net.minecraft.nbt.NbtUtils.writeBlockPos(new BlockPos(0, Y - pos.getY(), SZ - pos.getZ())));
            tag.putBoolean("TargetDirection", true);
            be.loadWithComponents(tag, level.registryAccess());
            ((com.simibubi.create.foundation.blockEntity.SmartBlockEntity) be).notifyUpdate();
        }
    }

    private static void wire(net.minecraft.server.level.ServerLevel level, BlockPos a, int ta, BlockPos b, int tb, net.minecraft.world.item.Item item) {
        level.addFreshEntity(org.patryk3211.powergrid.electricity.wire.HangingWireEntity.create(level, new org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint(a, ta),
                new org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint(b, tb), new net.minecraft.world.item.ItemStack(item, 32), null));
    }
}
