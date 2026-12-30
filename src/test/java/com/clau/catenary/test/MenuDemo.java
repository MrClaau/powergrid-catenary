package com.clau.catenary.test;

import com.lycoris.loconautics.content.controls.panel.PanelTarget;
import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.light.TrainLightBlock;
import com.clau.catenary.link.LightControl;
import com.clau.catenary.link.PanelLinks;
import com.clau.catenary.support.CantileverBlock;
import com.lycoris.loconautics.common.sable.SubLevelBlocks;
import com.lycoris.loconautics.content.controls.ControlBlocks;
import com.lycoris.loconautics.content.quadrant.QuadrantSlot;
import com.lycoris.loconautics.content.controls.panelgauge.GaugeBlockEntity;
import com.lycoris.loconautics.content.controls.panelgauge.GaugeMetric;
import com.lycoris.loconautics.content.controls.panellever.LeverPart;
import com.lycoris.loconautics.content.controls.panelswitch.SwitchPart;
import com.lycoris.loconautics.trainphysics.SableTrain;
import com.lycoris.loconautics.trainphysics.spawn.SableTrainSpawner;
import com.lycoris.loconautics.trainphysics.state.SableTrainRegistry;
import com.simibubi.create.content.trains.track.TrackBlock;
import com.simibubi.create.content.trains.track.TrackShape;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsScreen;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;

import java.util.ArrayList;
import java.util.List;

/** Started with -Pdemo=menus: holds the right button on everything that has a menu, beside the track and on a train, the way a player does. */
@EventBusSubscriber(modid = PowerGridCatenary.ID, value = Dist.CLIENT)
public class MenuDemo {
    private static final int Y = -60, LENGTH = 70;
    /** @param value the one to pick, or -1 for a short click */
    private record Step(String name, BlockPos pos, Vec3 at, Vec3 from, String item, int value, boolean train) {
    }

    private static final BlockPos HEAD = new BlockPos(0, Y + 2, 20), MARKER = new BlockPos(3, Y + 2, 20), ARM = new BlockPos(6, Y + 3, 20), PANTO = new BlockPos(9, Y + 1, 20),
            PANEL = new BlockPos(12, Y + 2, 20), LAMP = new BlockPos(16, Y + 3, 0), SWITCHES = new BlockPos(9, Y + 3, 1);
    private static final List<Step> STEPS = new ArrayList<>();

    static {
        Vec3 south = new Vec3(0, .3, 2.2);
        add("head_mode", HEAD, new Vec3(.28, .5, .2), south, "air", 2);
        add("head_angle", HEAD, new Vec3(.72, .5, .2), south, "air", 8);
        add("head_lever", HEAD, new Vec3(.5, .5, .2), south, "loconautics:gauge_lever", 1);
        add("marker_mode", MARKER, new Vec3(.5, .5, .2), south, "air", 1);
        add("arm_reach", ARM, new Vec3(.25, .8, .35), new Vec3(-2.5, -.5, .6), "air", 5);
        add("arm_turn", ARM, new Vec3(.25, .3, .35), new Vec3(-2.5, -.5, .6), "air", 5);
        add("panto_mode", PANTO, new Vec3(.5, .12, .5), new Vec3(0.6, 1.2, 2.4), "air", 1);
        add("panto_click", PANTO, new Vec3(.5, .12, .5), new Vec3(0.6, 1.2, 2.4), "air", -1);
        add("gauge_max", PANEL, new Vec3(.25, .75, .1), new Vec3(0, .2, 1.6), "air", 12);
        STEPS.add(new Step("train_head_angle", LAMP, new Vec3(.2, .5, .28), new Vec3(2.2, .3, 0), "air", 5, true));
        STEPS.add(new Step("train_head_lever", LAMP, new Vec3(.2, .5, .5), new Vec3(2.2, .3, 0), "loconautics:gauge_lever", 1, true));
        STEPS.add(new Step("train_panto", TrainDemo.PANTO, new Vec3(.5, .12, .5), new Vec3(0, 1.2, 2.4), "air", 1, true));
        STEPS.add(new Step("train_gauge", TrainDemo.GAUGES, new Vec3(.25, .75, .1), new Vec3(0, .2, 1.6), "air", 3, true));
    }

    private static void add(String name, BlockPos pos, Vec3 at, Vec3 from, String item, int value) {
        STEPS.add(new Step(name, pos, at, from, item, value, false));
    }

    private static int ticks = -1;
    private static volatile Vec3 offset;

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (!"menus".equals(System.getProperty("catenary.demo")))
            return;
        if (ticks < 0 && mc.screen instanceof TitleScreen && mc.getOverlay() == null) {
            ticks = 0;
            mc.options.pauseOnLostFocus = false;
            GameRules rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_SENDCOMMANDFEEDBACK).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("menus" + System.currentTimeMillis(),
                    new LevelSettings("menus", GameType.CREATIVE, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT), new WorldOptions(1, false, false),
                    reg -> reg.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.level == null)
            return;
        ticks++;
        var c = mc.player.connection;
        var server = mc.getSingleplayerServer();
        if (ticks == 40) {
            c.sendCommand("time set 6000");
            c.sendCommand("tp @s 5 -55 24");
            c.sendCommand("item replace entity @s armor.head with create:goggles");
        }
        if (ticks == 80)
            server.execute(() -> build(server.overworld()));
        if (ticks == 110)
            server.execute(() -> System.out.println("MENUS train " + SableTrainSpawner.assembleAt(server.overworld(), TrainDemo.PANTO.below(), new Vec3(1, 0, 0), null, "Menus")));
        if (ticks >= 140 && ticks % 10 == 0)
            server.execute(() -> settle(server.overworld(), ticks % 40 == 0));
        int at = ticks - 200, index = Math.floorDiv(at, LENGTH), now = Math.floorMod(at, LENGTH);
        if (at < 0)
            return;
        if (index >= STEPS.size()) {
            if (now == 60)
                mc.stop();
            return;
        }
        Step step = STEPS.get(index);
        Vec3 move = step.train ? offset : Vec3.ZERO;
        if (move == null) {
            System.out.println("MENUS no train");
            mc.stop();
            return;
        }
        Vec3 target = Vec3.atLowerCornerOf(step.pos).add(step.at).add(move), eye = target.add(step.from);
        mc.player.getAbilities().flying = true;
        mc.player.setDeltaMovement(Vec3.ZERO);
        mc.player.moveTo(eye.x, eye.y - mc.player.getEyeHeight(), eye.z);
        mc.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, target);
        KeyMapping use = mc.options.keyUse;
        switch (now) {
            case 1 -> c.sendCommand("item replace entity @s hotbar.0 with " + (step.item.equals("air") ? "minecraft:air" : step.item));
            case 2 -> mc.player.getInventory().selected = 0;
            case 22 -> shot(mc, step.name + "_hover");
            case 24 -> {
                if (mc.hitResult instanceof BlockHitResult hit)
                    System.out.println("MENUS " + step.name + " looks at " + mc.level.getBlockState(hit.getBlockPos()).getBlock() + " at " + hit.getLocation().subtract(Vec3.atLowerCornerOf(hit.getBlockPos())));
                use.setDown(true);
                KeyMapping.click(use.getKey());
            }
            case 26 -> {
                if (step.value < 0 || !step.item.equals("air"))
                    use.setDown(false);
                if (mc.screen instanceof com.clau.catenary.client.LinkScreen screen)
                    screen.mouseReleased(0, 0, 1);
            }
            case 40 -> {
                System.out.println("MENUS " + step.name + " screen " + (mc.screen == null ? "none" : mc.screen.getClass().getSimpleName()));
                shot(mc, step.name + "_menu");
            }
            case 44 -> {
                if (mc.screen instanceof ValueSettingsScreen screen) {
                    var spot = screen.getCoordinateOfValue(0, step.value);
                    screen.mouseReleased(spot.x, spot.y, 1);
                }
                use.setDown(false);
            }
            case 56 -> {
                shot(mc, step.name + "_after");
                server.execute(() -> tell(server.overworld(), step));
            }
            default -> {
            }
        }
    }

    private static void shot(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, "menu3_" + name + ".png", mc.getMainRenderTarget(), m -> {});
    }

    private static void tell(ServerLevel level, Step step) {
        BlockEntity be = level.getBlockEntity(step.pos);
        if (step.train) {
            var sub = SubLevelContainer.getContainer(level).getSubLevel(SableTrainRegistry.all().iterator().next().car().subLevelId());
            be = null;
            for (var light : SubLevelBlocks.findAll(sub, com.clau.catenary.light.TrainLightBlockEntity.class))
                System.out.println("MENUS on the train: " + light.saveWithoutMetadata(level.registryAccess()));
            for (var panto : SubLevelBlocks.findAll(sub, com.clau.catenary.pantograph.PantographBlockEntity.class))
                System.out.println("MENUS on the train: up " + panto.isUp() + " volts max " + panto.readout().scaleOf("catenary_voltage").full());
        }
        var player = level.players().get(0);
        System.out.println("MENUS " + step.name + " -> " + (be == null ? null : be.getBlockState() + " " + be.saveWithoutMetadata(level.registryAccess()) + " hand " + player.getMainHandItem().getComponentsPatch()));
    }

    /** Where the train has come to rest. */
    private static void settle(ServerLevel level, boolean say) {
        for (SableTrain train : SableTrainRegistry.all()) {
            var sub = SubLevelContainer.getContainer(level).getSubLevel(train.car().subLevelId());
            var panto = sub == null ? null : SubLevelBlocks.find(sub, com.clau.catenary.pantograph.PantographBlockEntity.class);
            if (panto == null)
                continue;
            var at = sub.logicalPose().transformPosition(new org.joml.Vector3d(panto.getBlockPos().getX(), panto.getBlockPos().getY(), panto.getBlockPos().getZ()));
            offset = new Vec3(at.x, at.y, at.z).subtract(Vec3.atLowerCornerOf(TrainDemo.PANTO));
            if (say)
                System.out.println("MENUS train moved by " + offset + " up " + panto.isUp());
        }
    }

    private static void build(ServerLevel level) {
        for (int x = -2; x <= 14; x++)
            for (int y = Y; y <= Y + 4; y++)
                level.setBlockAndUpdate(new BlockPos(x, y, 19), Blocks.SMOOTH_STONE.defaultBlockState());
        level.setBlockAndUpdate(HEAD, PowerGridCatenary.HEADLIGHT.get().defaultBlockState().setValue(TrainLightBlock.FACING, Direction.SOUTH));
        level.setBlockAndUpdate(MARKER, PowerGridCatenary.MARKER_LIGHT.get().defaultBlockState().setValue(TrainLightBlock.FACING, Direction.SOUTH));
        level.setBlockAndUpdate(ARM, PowerGridCatenary.CANTILEVER.get().defaultBlockState().setValue(HorizontalElectricBlock.HORIZONTAL_FACING, Direction.SOUTH).setValue(CantileverBlock.REACH, 2));
        level.setBlockAndUpdate(PANTO.below(), Blocks.SMOOTH_STONE.defaultBlockState());
        level.setBlockAndUpdate(PANTO, PowerGridCatenary.PANTOGRAPH.get().defaultBlockState());
        var wall = ControlBlocks.LOCOMOTIVE_GAUGE.get().defaultBlockState().setValue(BlockStateProperties.ATTACH_FACE, AttachFace.WALL).setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH);
        level.setBlockAndUpdate(PANEL, wall);
        var metrics = GaugeMetric.valuesOf(GaugeMetric.Group.of(level.getBlockEntity(PANTO)));
        for (int i = 0; i < metrics.length; i++)
            ((GaugeBlockEntity) level.getBlockEntity(PANEL)).addGauge(QuadrantSlot.values()[i], PANTO, metrics[i]);

        for (int x = -10; x <= 40; x++)
            level.setBlockAndUpdate(new BlockPos(x, Y, 0), BuiltInRegistries.BLOCK.get(ResourceLocation.parse("railways:track_oak")).defaultBlockState().setValue(TrackBlock.SHAPE, TrackShape.XO));
        TrainDemo.buildTrain(level);
        level.setBlockAndUpdate(LAMP.west(), Blocks.RED_CONCRETE.defaultBlockState());
        level.setBlockAndUpdate(LAMP, PowerGridCatenary.HEADLIGHT.get().defaultBlockState().setValue(TrainLightBlock.FACING, Direction.EAST));
        level.setBlockAndUpdate(SWITCHES.north(), Blocks.IRON_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(SWITCHES, wall);
        var panel = (GaugeBlockEntity) level.getBlockEntity(SWITCHES);
        panel.putPart(QuadrantSlot.TOP_LEFT, new SwitchPart(15, List.of(new PanelTarget(TrainDemo.PANTO)), 3, 0, 0, 0));
        panel.putPart(QuadrantSlot.TOP_RIGHT, new LeverPart(9, List.of(new PanelTarget(LAMP)), 3, 0, 0, 0));
        panel.putPart(QuadrantSlot.BOTTOM_LEFT, new LeverPart(6, List.of(new PanelTarget(LAMP)), 3, 0, 0, 0));
        PanelLinks.set(panel, QuadrantSlot.TOP_RIGHT, LightControl.TILT);
        PanelLinks.set(panel, QuadrantSlot.BOTTOM_LEFT, LightControl.BRIGHTNESS);
    }
}
