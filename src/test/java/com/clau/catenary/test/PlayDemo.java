package com.clau.catenary.test;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.thirdrail.ShoeBlockEntity;
import com.clau.catenary.thirdrail.ThirdRailEntity;
import com.lycoris.loconautics.common.sable.SubLevelBlocks;
import com.lycoris.loconautics.trainphysics.SableTrain;
import com.lycoris.loconautics.trainphysics.spawn.SableTrainSpawner;
import com.lycoris.loconautics.trainphysics.state.SableTrainRegistry;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.trains.track.TrackShape;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.patryk3211.powergrid.collections.ModdedBlocks;
import org.patryk3211.powergrid.collections.ModdedItems;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.creative.CreativeSourceBlockEntity;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;

import java.util.Comparator;

/** Started with -Pdemo=thirdplay: a loop with four bends and two sections of third rail, left open for the player to look at. */
@EventBusSubscriber(modid = PowerGridCatenary.ID, value = Dist.CLIENT)
public class PlayDemo {
    static final boolean LOOK = "thirdlook".equals(System.getProperty("catenary.demo")), COLOURS = "pantos".equals(System.getProperty("catenary.demo")), ON = LOOK || COLOURS || "thirdplay".equals(System.getProperty("catenary.demo"));
    private static volatile Vec3 shoeAt, ahead = new Vec3(1, 0, 0);
    private static final int Y = -60;
    private static boolean created;
    private static volatile boolean armed;
    private static int clientTicks, t;

    @SubscribeEvent
    static void client(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (!ON)
            return;
        if (!created && mc.screen instanceof TitleScreen && mc.getOverlay() == null) {
            created = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.hideGui = false;
            GameRules rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            String name = "Prueba tercer rail " + System.currentTimeMillis() / 1000;
            mc.createWorldOpenFlows().createFreshLevel(name,
                    new LevelSettings(name, GameType.CREATIVE, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(1, false, false),
                    reg -> reg.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), mc.screen);
            return;
        }
        if (mc.player == null || mc.level == null)
            return;
        clientTicks++;
        if (clientTicks == 40 && t == 0) {
            mc.player.connection.sendCommand("time set 6000");
            mc.player.connection.sendCommand("forceload add -48 -16 63 63");
        }
        if (clientTicks == 80)
            armed = true;
        if (LOOK && t == 55)
            Screenshot.grab(mc.gameDirectory, "look055.png", mc.getMainRenderTarget(), m -> {});
        if (LOOK && shoeAt != null) {
            mc.options.hideGui = true;
            Vec3 side = new Vec3(-ahead.z, 0, ahead.x);
            double[] from = new double[][]{{0, -0.2, 2.2}, {1.4, 0.1, 1.8}, {-1.1, 0.6, 1.9}, {0.9, -0.4, 1.4}, {2.5, 1.2, 3.5}}[t / 12 % 5];
            Vec3 eye = shoeAt.add(ahead.scale(from[0])).add(side.scale(from[2])).add(0, from[1], 0);
            mc.player.getAbilities().flying = true;
            mc.player.setDeltaMovement(Vec3.ZERO);
            mc.player.moveTo(eye.x, eye.y - mc.player.getEyeHeight(), eye.z);
            mc.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, shoeAt.add(side.scale(0.35)).add(0, -0.5, 0));
            if (t % 12 == 8)
                Screenshot.grab(mc.gameDirectory, "look" + t + ".png", mc.getMainRenderTarget(), m -> {});
            if (t > 380)
                mc.stop();
        }
        if (COLOURS && t > 60) {
            Vec3[][] shots = {{new Vec3(-9, Y + 1.2, 15.8), new Vec3(-12.5, Y + 0.3, 15.2)}, {new Vec3(-12.5, Y + 1.8, 18.5), new Vec3(-12.5, Y + 0.2, 14.8)}, {new Vec3(32.5, Y + 1.2, 15.8), new Vec3(29.5, Y + 0.3, 15.2)},
                    {new Vec3(-9.5, Y + 1, 12), new Vec3(-12.5, Y + 0.3, 14.8)}, {new Vec3(-16, Y + 4, 21), new Vec3(-13, Y + 1.5, 14)}, {new Vec3(6.5, Y + 4, 23), new Vec3(6.5, Y + 2, 14)}};
            var shot = shots[(t / 20) % shots.length];
            mc.options.hideGui = true;
            mc.player.getAbilities().flying = true;
            mc.player.setDeltaMovement(Vec3.ZERO);
            mc.player.moveTo(shot[0].x, shot[0].y - mc.player.getEyeHeight(), shot[0].z);
            mc.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, shot[1]);
            if (t > 160 && t % 20 == 15)
                Screenshot.grab(mc.gameDirectory, "look" + t + ".png", mc.getMainRenderTarget(), m -> {});
            if (t > 300)
                mc.stop();
        }
        if (!LOOK && !COLOURS && t > 60 && t < 900 && t % 30 == 0)
            Screenshot.grab(mc.gameDirectory, "play" + t + ".png", mc.getMainRenderTarget(), m -> {});
    }

    @SubscribeEvent
    static void server(ServerTickEvent.Post event) {
        if (!ON || !armed || event.getServer().getPlayerList().getPlayers().isEmpty())
            return;
        ServerLevel level = event.getServer().overworld();
        ServerPlayer player = event.getServer().getPlayerList().getPlayers().get(0);
        t++;
        if (t == 1)
            tracks(level, player);
        if (t == 20)
            rails(level, player);
        if (t == 40) {
            TrainDemo.buildTrain(level);
            level.setBlockAndUpdate(new BlockPos(13, Y + 3, 0), AllBlocks.SEATS.get(DyeColor.RED).getDefaultState());
            for (int z = -1; z <= 1; z += 2)
                level.setBlockAndUpdate(new BlockPos(11, Y + 3, z), Blocks.LEVER.defaultBlockState()
                        .setValue(BlockStateProperties.ATTACH_FACE, AttachFace.FLOOR).setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
            equip(player);
            for (DyeColor color : DyeColor.values()) {
                BlockPos at = new BlockPos(-16 + color.getId() * 3, Y, 14);
                level.setBlockAndUpdate(at, PowerGridCatenary.PANTOGRAPH.get().defaultBlockState().setValue(com.clau.catenary.pantograph.PantographBlock.COLOR, color)
                        .setValue(HorizontalElectricBlock.HORIZONTAL_FACING, Direction.SOUTH));
                if (color.getId() % 2 == 1)
                    ((com.clau.catenary.pantograph.PantographBlockEntity) level.getBlockEntity(at)).toggle(player);
            }
        }
        if (t == 60)
            System.out.println("PLAY assembled " + SableTrainSpawner.assembleAt(level, new BlockPos(13, Y + 2, 0), new Vec3(1, 0, 0), null, "Electrico"));
        if (LOOK && t == 61)
            player.setGameMode(GameType.SPECTATOR);
        if (LOOK && t > 60)
            for (SableTrain train : SableTrainRegistry.all()) {
                var body = SubLevelContainer.getContainer(level).getSubLevel(train.car().subLevelId());
                if (body != null)
                    for (var shoe : SubLevelBlocks.findAll(body, ShoeBlockEntity.class))
                        if (shoe.getBlockState().getValue(HorizontalElectricBlock.HORIZONTAL_FACING) == Direction.SOUTH) {
                            var c = shoe.getBlockPos().getCenter();
                            var p = body.logicalPose().transformPosition(new org.joml.Vector3d(c.x, c.y, c.z));
                            var to = body.logicalPose().transformNormal(new org.joml.Vector3d(1, 0, 0));
                            shoeAt = new Vec3(p.x, p.y, p.z);
                            ahead = new Vec3(to.x, to.y, to.z);
                            if (t == 300)
                                shoe.toggle(player);
                        }
            }
        if (t > 60 && t % 10 == 0)
            for (SableTrain train : SableTrainRegistry.all()) {
                var body = SubLevelContainer.getContainer(level).getSubLevel(train.car().subLevelId());
                if (body == null)
                    continue;
                var p = body.logicalPose().position();
                for (var shoe : SubLevelBlocks.findAll(body, ShoeBlockEntity.class))
                    if (shoe.getBlockState().getValue(HorizontalElectricBlock.HORIZONTAL_FACING) == Direction.SOUTH)
                        System.out.printf("PLAY t=%d %.1f %.1f speed=%.3f derailed=%s out=%.2f height=%.2f connected=%s %.1f V %.2f A%n", t, p.x(), p.z(), train.speed(), train.isDerailed(), shoe.out(1), shoe.height(1), shoe.isConnected(), shoe.voltage(), shoe.current());
            }
    }

    private static void tracks(ServerLevel level, ServerPlayer player) {
        var line = new CurveLine(level, player);
        Vec3 east = new Vec3(1, 0, 0), south = new Vec3(0, 0, 1);
        line.track(new BlockPos(-20, Y, 0), 1, 0, 51, TrackShape.XO);
        line.track(new BlockPos(45, Y, 15), 0, 1, 11, TrackShape.ZO);
        line.track(new BlockPos(-20, Y, 40), 1, 0, 51, TrackShape.XO);
        line.track(new BlockPos(-35, Y, 15), 0, 1, 11, TrackShape.ZO);
        line.curve(new BlockPos(30, Y, 0), east, new BlockPos(45, Y, 15), south, true);
        line.curve(new BlockPos(45, Y, 25), south, new BlockPos(30, Y, 40), east.reverse(), true);
        line.curve(new BlockPos(-20, Y, 40), east.reverse(), new BlockPos(-35, Y, 25), south.reverse(), true);
        line.curve(new BlockPos(-35, Y, 15), south.reverse(), new BlockPos(-20, Y, 0), east, true);
    }

    private static void rails(ServerLevel level, ServerPlayer player) {
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(PowerGridCatenary.THIRD_RAIL.get()));
        for (Vec3 at : new Vec3[]{new Vec3(-17.5, Y, 2.7), new Vec3(28.5, Y, 38.3), new Vec3(25.5, Y, 38.3), new Vec3(-20.5, Y, 2.7)}) {
            player.setPos(at.add(0, 0.2, 0));
            System.out.println("PLAY click " + at + " " + ThirdRailTests.click(level, player, at));
        }
        for (var rail : ThirdRailEntity.loaded(level))
            System.out.printf("PLAY %.1f blocks, %s%n", rail.length(), rail.runs());
        feed(level, new BlockPos(-18, Y, 2), new BlockPos(-17, Y, 7), new BlockPos(-17, Y, -2), 150);
        feed(level, new BlockPos(25, Y, 38), new BlockPos(24, Y, 33), new BlockPos(24, Y, 42), 120);
    }

    private static void feed(ServerLevel level, BlockPos near, BlockPos source, BlockPos bond, float volts) {
        BlockPos post = ThirdRailEntity.loaded(level).stream().flatMap(rail -> java.util.stream.Stream.of(rail.getEndpoint1(), rail.getEndpoint2()))
                .map(end -> ((BlockWireEndpoint) end).getPos()).min(Comparator.comparingDouble(pos -> pos.distSqr(near))).orElseThrow();
        System.out.println("PLAY feeds " + post + " with " + volts);
        level.setBlockAndUpdate(source, ModdedBlocks.CREATIVE_VOLTAGE_SOURCE.getDefaultState());
        ((CreativeSourceBlockEntity) level.getBlockEntity(source)).setValue(volts);
        level.setBlockAndUpdate(bond, PowerGridCatenary.RAIL_BOND.get().defaultBlockState());
        TrainDemo.wire(level, source, 0, post, 0, ModdedItems.WIRE.get(), 5);
        TrainDemo.wire(level, source, 1, bond, 0, ModdedItems.WIRE.get(), 10);
    }

    private static void equip(ServerPlayer player) {
        var bag = player.getInventory();
        bag.clearContent();
        bag.setItem(0, new ItemStack(PowerGridCatenary.THIRD_RAIL.get(), 64));
        bag.setItem(1, PowerGridCatenary.SHOE.toStack());
        bag.setItem(2, ModdedItems.WIRE_CUTTER.asStack());
        bag.setItem(3, new ItemStack(ModdedItems.WIRE.get(), 64));
        bag.setItem(4, AllItems.WRENCH.asStack());
        bag.setItem(5, PowerGridCatenary.PANTOGRAPH.get().stack(DyeColor.WHITE));
        bag.setItem(6, PowerGridCatenary.PANTOGRAPH.get().stack(DyeColor.RED));
        bag.setItem(7, new ItemStack(net.minecraft.world.item.Items.BLUE_DYE, 16));
        player.setItemSlot(EquipmentSlot.HEAD, AllItems.GOGGLES.asStack());
        // By the first bend, on the inside, looking at the train as it comes.
        player.teleportTo(player.serverLevel(), 36.5, Y, 7.5, -160, 12);
        for (String text : new String[]{"El tren da vueltas solo: 4 curvas y 2 secciones (150 V y 120 V).",
                "Asiento rojo: clic derecho para subir. Palanca: recoge el pat\u00edn de ese lado.",
                "Desde el suelo: clic derecho en el pat\u00edn para recogerlo o sacarlo."})
            player.sendSystemMessage(Component.literal(text).withStyle(ChatFormatting.GOLD));
    }
}
