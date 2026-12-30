package com.clau.catenary.test;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.light.LightColor;
import com.clau.catenary.light.TrainLightBlock;
import com.clau.catenary.pantograph.PantographBlockEntity;
import com.clau.catenary.rail.RailContactBlockEntity;
import com.clau.catenary.support.CantileverBlock;
import com.lycoris.loconautics.common.sable.SubLevelBlocks;
import com.lycoris.loconautics.content.bearingaxle.BearingAxleBlockEntity;
import com.lycoris.loconautics.content.controls.ControlBlocks;
import com.lycoris.loconautics.content.controls.panelgauge.GaugeBlockEntity;
import com.lycoris.loconautics.content.controls.panelgauge.GaugeMetric;
import com.lycoris.loconautics.content.quadrant.QuadrantSlot;
import com.lycoris.loconautics.registry.LoconauticsRegistries;
import com.lycoris.loconautics.trainphysics.SableTrain;
import com.lycoris.loconautics.trainphysics.spawn.SableTrainSpawner;
import com.lycoris.loconautics.trainphysics.state.SableTrainRegistry;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.trains.track.TrackBlock;
import com.simibubi.create.content.trains.track.TrackShape;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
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
import org.patryk3211.powergrid.electricity.transformer.TransformerBlockEntity;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;
import org.patryk3211.powergrid.electricity.wire.HangingWireEntity;
import org.patryk3211.powergrid.kinetics.motor.ElectricMotorBlockEntity;

import java.util.List;

/** Started with -Pdemo=train: a Loconautics train with a Power Grid motor runs off the line, before and after a reload. */
@EventBusSubscriber(modid = PowerGridCatenary.ID, value = Dist.CLIENT)
public class TrainDemo {
    /** -Pdemo=jumper and jumpercurve: the train pulls a carriage that gets its power through the cable between them. */
    private static final boolean JUMPER = System.getProperty("catenary.demo", "").startsWith("jumper");
    /** -Pdemo=third: the main line has a third rail instead of the wire, with a change of section before the bend. */
    private static final boolean THIRD = System.getProperty("catenary.demo", "").startsWith("third"), BEND = "thirdbend".equals(System.getProperty("catenary.demo"));
    private static final boolean DIAGONAL = "diagonal".equals(System.getProperty("catenary.demo")), CURVED = DIAGONAL || THIRD || "jumpercurve".equals(System.getProperty("catenary.demo")) || "curve".equals(System.getProperty("catenary.demo"));
    /** -Pdemo=roof: the same line at 3000 V, and a roof transformer that takes it down to 250 V for the motor. */
    private static final boolean LIGHTS = "lights".equals(System.getProperty("catenary.demo")),
            ROOF = LIGHTS || JUMPER || "roof".equals(System.getProperty("catenary.demo"));
    /** -Dcatenary.sparks: the curve demo in the rain, close to the pantograph. */
    private static final boolean SPARKS = Boolean.getBoolean("catenary.sparks");
    private static int sparkShots;

    /** How many electric sparks are in the air now. */
    private static int sparks(Minecraft mc) {
        try {
            var field = net.minecraft.client.particle.ParticleEngine.class.getDeclaredField("particles");
            field.setAccessible(true);
            int n = 0;
            for (var queue : ((java.util.Map<?, ? extends java.util.Collection<?>>) field.get(mc.particleEngine)).values())
                for (var particle : queue)
                    if (particle instanceof net.minecraft.client.particle.GlowParticle)
                        n++;
            return n;
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
    }
    private static final boolean ON = CURVED || ROOF || "train".equals(System.getProperty("catenary.demo"));
    private static final float VOLTS = Float.parseFloat(System.getProperty("catenary.volts", "150"));
    private static final int HALF = CURVED ? 20 : 300, Y = -60, RUN = JUMPER ? CURVED ? 260 : 220 : THIRD ? BEND ? 330 : 460 : CURVED ? 330 : LIGHTS ? 560 : ROOF ? 270 : 460, START = LIGHTS || THIRD ? 240 : 60, LOWER = THIRD ? 1000 : LIGHTS || JUMPER ? 1000 : CURVED ? 190 : 280, RAISE = LIGHTS || JUMPER ? 1000 : CURVED ? 235 : 340;
    private static final BlockPos SOURCE = new BlockPos(-HALF + 2, Y, 5), BOND = new BlockPos(-HALF + 4, Y, 2);
    static final BlockPos PANTO = new BlockPos(13, Y + 3, 0), MOTOR = new BlockPos(10, Y + 1, 0), RAIL = new BlockPos(12, Y + 1, 0);
    private static final BlockPos TRANSFORMER = new BlockPos(10, Y + 3, 0);
    /** Its two ends: the catenary comes in at the front, the low side goes out at the rear, and through the roof from the middle. */
    private static final BlockPos HIGH = TRANSFORMER.east(), LOW = TRANSFORMER.west();
    static final BlockPos GAUGES = new BlockPos(8, Y + 3, 1);

    private static BlockPos feeder = new BlockPos(-HALF, Y + 6, -2);
    private static String world;
    private static boolean reloaded, armed;
    private static int clientTicks, serverTicks;
    private static volatile Vec3 watch, joint, ahead = new Vec3(1, 0, 0);
    private static JumperTests.Carriage carriage;
    private static volatile boolean leave;

    @SubscribeEvent
    static void client(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (!ON || PlayDemo.ON)
            return;
        if (mc.screen instanceof TitleScreen && mc.getOverlay() == null) {
            mc.options.pauseOnLostFocus = false;
            mc.options.hideGui = true;
            clientTicks = serverTicks = 0;
            if (world == null) {
                world = "train" + System.currentTimeMillis();
                GameRules rules = new GameRules();
                rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
                rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
                mc.createWorldOpenFlows().createFreshLevel(world,
                        new LevelSettings(world, GameType.CREATIVE, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT),
                        new WorldOptions(1, false, false),
                        reg -> reg.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), mc.screen);
            } else {
                reloaded = true;
                System.out.println("TRAIN reopening the world");
                mc.createWorldOpenFlows().openWorld(world, () -> {});
            }
            return;
        }
        if (mc.player == null || mc.level == null)
            return;
        clientTicks++;
        if (clientTicks == 40 && !reloaded) {
            mc.player.connection.sendCommand(LIGHTS ? "time set 18000" : "time set 6000");
            if (SPARKS)
                mc.player.connection.sendCommand("weather rain 100000");
            mc.player.connection.sendCommand("gamemode spectator");
            mc.player.connection.sendCommand(CURVED ? "forceload add -32 -32 110 80" : "forceload add -310 -16 310 16");
        }
        if (clientTicks == 60)
            armed = true;
        Vec3 at = watch;
        if (LIGHTS && !reloaded && serverTicks > 10 && serverTicks < START) {
            int half = serverTicks / 60 % 4;
            Vec3 eye = new Vec3[]{new Vec3(21, Y + 13, 22), new Vec3(21, Y + 9, -10), new Vec3(17.5, Y + 3, 9.5), new Vec3(4, Y + 2.5, 9.5)}[half];
            Vec3 target = new Vec3[]{new Vec3(21, Y + 1, 10), new Vec3(21, Y + 1, 11), new Vec3(22, Y + 1.5, 12), new Vec3(0, Y + 1.5, 12)}[half];
            mc.player.moveTo(eye.x, eye.y - mc.player.getEyeHeight(), eye.z);
            mc.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, target);
            if (serverTicks % 60 == 50)
                Screenshot.grab(mc.gameDirectory, "colours" + serverTicks + ".png", mc.getMainRenderTarget(), m -> {});
            return;
        }
        if (THIRD && !reloaded && serverTicks > 10 && serverTicks < START - 10) {
            boolean preview = serverTicks < 160;
            mc.options.hideGui = !preview;
            Vec3 eye = preview ? new Vec3(38, Y + 3, 6) : serverTicks < 195 ? new Vec3(30, Y + 2.5, 6) : new Vec3(38, Y + 1.3, 4), target = preview ? new Vec3(36.5, Y, 2.7) : serverTicks < 195 ? new Vec3(24, Y, 1) : new Vec3(40, Y + 0.4, 2.2);
            mc.player.moveTo(eye.x, eye.y - mc.player.getEyeHeight(), eye.z);
            mc.player.getAbilities().flying = true;
            mc.player.setDeltaMovement(Vec3.ZERO);
            mc.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, target);
            if (serverTicks % 25 == 15)
                Screenshot.grab(mc.gameDirectory, "curve" + serverTicks + ".png", mc.getMainRenderTarget(), m -> {});
            return;
        }
        if (at != null) {
            // Side, gauges, front and from below, by turns.
            int shot = (clientTicks / 60) % 5;
            Vec3 target = at.add(shot == 1 ? new Vec3(3, 0.5, 1) : shot == 3 ? new Vec3(1, 2.5, 0) : ROOF && shot == 4 ? new Vec3(12, 1, 0) : new Vec3(0, 1, 0));
            Vec3 eye = at.add(switch (shot) {
                case 0 -> new Vec3(5, 2, 7);
                case 1 -> new Vec3(3.3, 0.6, 3.2);
                case 2 -> ROOF ? new Vec3(-5, 3.5, 3) : new Vec3(11, 1, 5);
                case 3 -> new Vec3(3.5, 2.2, 2.2);
                default -> ROOF ? new Vec3(-9, 6.5, 0) : new Vec3(-9, 5, 9);
            });
            if (LIGHTS) {
                target = at.add(switch (shot) {
                    case 0 -> new Vec3(6, 0, 0);
                    case 1 -> new Vec3(-5, 0.5, 0);
                    case 2 -> new Vec3(22, -2, 0);
                    case 3 -> new Vec3(5, 1, 0);
                    default -> new Vec3(10, -2, 0);
                });
                eye = at.add(switch (shot) {
                    case 0 -> new Vec3(13, 1.5, 5);
                    case 1 -> new Vec3(-10, 2, 3);
                    case 2 -> new Vec3(-3, 4.5, 0);
                    case 3 -> new Vec3(24, 1.5, 2);
                    default -> new Vec3(8, 14, 22);
                });
            }
            if (SPARKS) {
                // Close to the pantograph head, in the rain.
                target = at.add(0, 3.2, 0);
                eye = at.add(new Vec3(2.6, 3.6, -2.4));
                int glowing = sparks(mc);
                if (glowing > 0)
                    System.out.println("SPARKS t=" + serverTicks + " " + glowing);
                if (serverTicks > 60 && serverTicks < LOWER - 20 && glowing > 0 && sparkShots++ < 12)
                    Screenshot.grab(mc.gameDirectory, "sparks" + serverTicks + ".png", mc.getMainRenderTarget(), m -> {});
            } else if (CURVED) {
                // Close by while the arm folds, then from above.
                boolean folding = serverTicks > LOWER - 10 && serverTicks < RAISE + 50;
                target = at.add(folding ? 0.8 : 0, folding ? 1.4 : 1, 0);
                eye = at.add(folding ? new Vec3(2.2, 2.6, -2.6) : clientTicks / 40 % 2 == 0 ? new Vec3(-8, 5, 7) : new Vec3(9, 9, -7));
                if (!JUMPER && clientTicks % (folding ? 6 : 20) == 0)
                    Screenshot.grab(mc.gameDirectory, "curve" + (reloaded ? "B" : "") + serverTicks + ".png", mc.getMainRenderTarget(), m -> {});
            }
            if (THIRD) {
                Vec3 side = new Vec3(-ahead.z, 0, ahead.x);
                double[] from = new double[][]{{2.5, 0.2, 4.5}, {-1.5, -0.9, 3.6}, {-7, 6, 6}, {9, 2.5, 4}}[clientTicks / 24 % 4];
                eye = at.add(ahead.scale(from[0])).add(side.scale(from[2])).add(0, from[1], 0);
                target = at.add(0, from[1] > 2 ? 0 : -1, 0).add(side.scale(1));
            }
            if (JUMPER && joint != null) {
                Vec3 side = new Vec3(-ahead.z, 0, ahead.x);
                double[] from = new double[][]{{0, 0.1, 3.2}, {-2.2, 1.4, 3}, {0.3, 2.6, 5.5}, {2, 6, 9}}[clientTicks / 30 % 4];
                eye = joint.add(ahead.scale(from[0])).add(side.scale(from[2])).add(0, from[1], 0);
                target = joint.add(0, from[1] > 2 ? 0.5 : -0.3, 0).add(side.scale(from[1] > 2 ? 0 : 1));
                if (clientTicks % 30 == 22)
                    Screenshot.grab(mc.gameDirectory, System.getProperty("catenary.demo") + serverTicks + ".png", mc.getMainRenderTarget(), m -> {});
            }
            mc.player.moveTo(eye.x, eye.y - mc.player.getEyeHeight(), eye.z);
            mc.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, target);
            if (LIGHTS && clientTicks % 60 == 50)
                System.out.println("TRAIN " + mc.getFps() + " fps");
            if (!JUMPER && !CURVED && clientTicks % 60 == 50)
                Screenshot.grab(mc.gameDirectory, "train" + (reloaded ? "B" : "A") + clientTicks + ".png", mc.getMainRenderTarget(), m -> {});
        }
        if (leave) {
            leave = false;
            armed = false;
            watch = null;
            if (reloaded || CURVED && !THIRD || LIGHTS) {
                mc.stop();
            } else {
                mc.level.disconnect();
                mc.disconnect(new TitleScreen());
            }
        }
    }

    @SubscribeEvent
    static void server(ServerTickEvent.Post event) {
        if (!ON || PlayDemo.ON || !armed)
            return;
        ServerLevel level = event.getServer().overworld();
        int t = ++serverTicks;
        if (!reloaded) {
            if (t == 1 && THIRD)
                buildTracks(level);
            if (t == (THIRD ? 160 : 1))
                buildLine(level);
            if (LIGHTS && t == 2)
                buildColours(level);
            if (t == START - 20)
                buildTrain(level);
            if (t == START) {
                var train = SableTrainSpawner.assembleAt(level, PANTO.below(), new Vec3(1, 0, 0), null, "Electrico");
                System.out.println("TRAIN assembled: " + train);
            }
            if (JUMPER && t == START + 2)
                carriage = new JumperTests.Carriage(level, new BlockPos(5, Y, 0), Direction.EAST, false, "Vagon", true);
            if (t < START)
                return;
        }
        if (SableTrainRegistry.all().isEmpty()) {
            if (t % 40 == 0)
                System.out.println("TRAIN none yet at " + t);
        } else {
            if (reloaded && JUMPER) {
                carriage = null;
                if (t % 20 == 0)
                    for (SableTrain train : SableTrainRegistry.all()) {
                        var body = SubLevelContainer.getContainer(level).getSubLevel(train.car().subLevelId());
                        if (body == null)
                            continue;
                        for (var knuckle : SubLevelBlocks.findAll(body, com.lycoris.loconautics.content.knuckle.KnuckleBlockEntity.class)) {
                            var partner = knuckle.getPartnerSubLevelId();
                            int actors = 0;
                            boolean known = false;
                            for (var actor : body.getPlot().getBlockEntityActors()) {
                                actors++;
                                known |= actor == knuckle;
                            }
                            System.out.printf("JUMPER reloaded knuckle connected=%s partner=%s found=%s of %d actors known=%s body=%s%n", knuckle.isConnected(), partner,
                                    partner == null ? null : SubLevelContainer.getContainer(level).getSubLevel(partner), actors, known, body.getUniqueId());
                        }
                        for (var socket : SubLevelBlocks.findAll(body, com.clau.catenary.jumper.JumperBlockEntity.class))
                            System.out.printf("JUMPER reloaded t=%d %s: plugged=%s %.3f A%n", t, train.name(), socket.partner(), socket.current());
                        for (var light : SubLevelBlocks.findAll(body, com.clau.catenary.light.TrainLightBlockEntity.class))
                            System.out.printf("JUMPER reloaded t=%d %s: light %.2f V%n", t, train.name(), light.voltage());
                    }
            }
            for (SableTrain train : List.copyOf(SableTrainRegistry.all()))
                if (carriage == null || train != carriage.train)
                    follow(level, train, t);
            if (carriage != null && !carriage.body.isRemoved()) {
                var pose = carriage.body.logicalPose();
                var at = pose.transformPosition(new org.joml.Vector3d(carriage.knuckle.getX() + 1, carriage.knuckle.getY() + 0.5, carriage.knuckle.getZ() + 0.5));
                var to = pose.transformNormal(new org.joml.Vector3d(1, 0, 0));
                joint = new Vec3(at.x, at.y, at.z);
                ahead = new Vec3(to.x, to.y, to.z);
                if (t % 20 == 0)
                    System.out.printf("JUMPER t=%d coupled=%s plugged=%s %.2f V %.2f V %.3f A%n", t, carriage.coupled(), carriage.socket(false).partner(), carriage.volts(carriage.device), carriage.volts(carriage.lamp), carriage.socket(false).current());
            }
        }
        if (t == RUN)
            leave = true;
    }

    private static void follow(ServerLevel level, SableTrain train, int t) {
        var sub = SubLevelContainer.getContainer(level).getSubLevel(train.car().subLevelId());
        if (sub == null)
            return;
        var p = sub.logicalPose().position();
        watch = new Vec3(p.x(), p.y() + 1, p.z());
        var ahead = sub.logicalPose().transformNormal(new org.joml.Vector3d(1, 0, 0));
        TrainDemo.ahead = new Vec3(ahead.x, ahead.y, ahead.z);
        var shoes = SubLevelBlocks.findAll(sub, com.clau.catenary.thirdrail.ShoeBlockEntity.class);
        if (THIRD && t % 4 == 0)
            for (var shoe : shoes) {
                if (t % 20 == 0 || shoe.current() != 0 && !shoe.isConnected())
                    System.out.printf("THIRD t=%d x=%.1f speed=%.3f %s out=%.2f height=%.2f connected=%s %.2f V %.3f A%n", t, p.x(), train.speed(), shoe.getBlockState().getValue(HorizontalElectricBlock.HORIZONTAL_FACING), shoe.out(1), shoe.height(1), shoe.isConnected(), shoe.voltage(), shoe.current());
            }
        if (THIRD && reloaded && (t == 120 || t == 200))
            for (var shoe : shoes)
                shoe.toggle(level.players().get(0));
        if (THIRD)
            return;
        var panto = SubLevelBlocks.find(sub, PantographBlockEntity.class);
        var rail = SubLevelBlocks.find(sub, RailContactBlockEntity.class);
        var axle = SubLevelBlocks.find(sub, BearingAxleBlockEntity.class);
        var motor = SubLevelBlocks.find(sub, ElectricMotorBlockEntity.class);
        if (panto == null || rail == null || axle == null || motor == null) {
            if (t % 20 == 0)
                System.out.println("TRAIN missing parts " + panto + " " + rail + " " + axle + " " + motor);
            return;
        }
        if (t == LOWER || t == RAISE)
            panto.toggle(level.players().get(0));
        if (t % 20 == 0) {
            var plus = new BlockWireEndpoint(motor.getBlockPos(), 0).getNode(level);
            var minus = new BlockWireEndpoint(motor.getBlockPos(), 1).getNode(level);
            var gauges = SubLevelBlocks.find(sub, GaugeBlockEntity.class);
            if (gauges == null)
                System.out.println("TRAIN has no gauges");
            else
                for (int i = 0; i < QuadrantSlot.values().length; i++) {
                    var gauge = gauges.getGauge(QuadrantSlot.values()[i]);
                    System.out.print(gauge == null ? "none " : gauge.metric() + "=" + gauge.metric().read(gauges.sourceOf(gauge)) + " ");
                }
            var roof = SubLevelBlocks.find(sub, com.clau.catenary.transformer.RoofTransformerBlockEntity.class);
            if (roof != null)
                System.out.printf("[fans %s%s%s] [roof %.1f V -> %.1f V, %.1f W lost] ", fan(level, roof, 1), fan(level, roof, 0), fan(level, roof, -1), roof.primaryVoltage(), roof.secondaryVoltage(), roof.loss());
            System.out.printf("TRAIN%s t=%d x=%.1f z=%.1f y=%.2f speed=%.3f derailed=%s panto=%s h=%.2f I=%.3fA rail=%s motorV=%.1f rpm=%.0f axle=%s overstress=%s%n",
                    reloaded ? " (reloaded)" : "", t, p.x(), p.z(), p.y(), train.speed(), train.isDerailed(), panto.isConnected(), panto.height(1), panto.current(),
                    rail.isConnected(), plus == null || minus == null ? Double.NaN : plus.getVoltage() - minus.getVoltage(), axle.getSpeed(), axle.getValidity(), axle.isOverStressed());
        }
    }

    private static String fan(ServerLevel level, com.clau.catenary.transformer.RoofTransformerBlockEntity roof, int part) {
        var state = level.getBlockState(roof.getBlockPos().relative(roof.getBlockState().getValue(HorizontalElectricBlock.HORIZONTAL_FACING), part));
        return !state.is(PowerGridCatenary.ROOF_TRANSFORMER.get()) ? "?" : state.getValue(com.clau.catenary.transformer.RoofTransformerBlock.SPINNING) ? "+" : "-";
    }

    private static void buildLine(ServerLevel level) {
        for (int x = -HALF; x <= HALF && !THIRD; x++)
            level.setBlockAndUpdate(new BlockPos(x, Y, 0), BuiltInRegistries.BLOCK.get(ResourceLocation.parse("railways:track_oak")).defaultBlockState().setValue(TrackBlock.SHAPE, TrackShape.XO));
        BlockPos last = null;
        if (THIRD)
            buildThirdRail(level);
        else if (CURVED)
            buildCurves(level);
        else
        for (int x = -HALF; x <= HALF; x += 20) {
            for (int y = Y; y <= Y + 8; y++)
                level.setBlockAndUpdate(new BlockPos(x, y, -3), AllBlocks.METAL_GIRDER.getDefaultState());
            BlockPos support = new BlockPos(x, Y + 6, -2);
            level.setBlockAndUpdate(support, PowerGridCatenary.CANTILEVER.get().defaultBlockState()
                    .setValue(HorizontalElectricBlock.HORIZONTAL_FACING, Direction.SOUTH).setValue(CantileverBlock.REACH, 2)
                    .setValue(CantileverBlock.STAGGER, Math.floorMod(x / 20, 2) == 0 ? com.clau.catenary.support.Stagger.IN : com.clau.catenary.support.Stagger.OUT));
            if (last != null)
                wire(level, last, 0, support, 0, PowerGridCatenary.CATENARY_WIRE.get(), 10);
            last = support;
        }
        if (ROOF) {
            level.setBlockAndUpdate(SOURCE, ModdedBlocks.CREATIVE_VOLTAGE_SOURCE.getDefaultState());
            ((CreativeSourceBlockEntity) level.getBlockEntity(SOURCE)).setValue(3000);
            level.setBlockAndUpdate(BOND, PowerGridCatenary.RAIL_BOND.get().defaultBlockState());
            wire(level, SOURCE, 0, feeder, 0, ModdedItems.WIRE.get(), 5);
            wire(level, SOURCE, 1, BOND, 0, ModdedItems.WIRE.get(), 2);
            return;
        }
        level.setBlockAndUpdate(SOURCE, ModdedBlocks.CREATIVE_VOLTAGE_SOURCE.getDefaultState());
        ((CreativeSourceBlockEntity) level.getBlockEntity(SOURCE)).setValue(VOLTS * 2);
        BlockPos transformer = SOURCE.east(3);
        level.setBlockAndUpdate(transformer, ModdedBlocks.TRANSFORMER_SMALL.getDefaultState());
        var coils = (TransformerBlockEntity) level.getBlockEntity(transformer);
        coils.makePrimary(0, 1, 40, ModdedItems.WIRE.get());
        coils.makeSecondary(2, 3, 20, ModdedItems.WIRE.get());
        level.setBlockAndUpdate(BOND, PowerGridCatenary.RAIL_BOND.get().defaultBlockState());
        wire(level, SOURCE, 0, transformer, 0, ModdedItems.WIRE.get(), 2);
        wire(level, SOURCE, 1, transformer, 1, ModdedItems.WIRE.get(), 2);
        wire(level, transformer, 2, feeder, 0, ModdedItems.WIRE.get(), 5);
        wire(level, transformer, 3, BOND, 0, ModdedItems.WIRE.get(), 2);
    }

    /** A turnout the train passes straight on, then a bend into a diagonal line. */
    private static void buildCurves(ServerLevel level) {
        level.players().get(0).setGameMode(GameType.CREATIVE);
        var line = new CurveLine(level, level.players().get(0));
        Vec3 east = new Vec3(1, 0, 0), diagonal = new Vec3(1, 0, 1).normalize();
        BlockPos start = new BlockPos(-HALF, Y, 0), turnout = new BlockPos(24, Y, 0), branchEnd = turnout.offset(15, 0, 15);
        BlockPos mainEnd = new BlockPos(42, Y, 0), diagonalStart = mainEnd.offset(14, 0, 6);
        line.track(new BlockPos(HALF, Y, 0), 1, 0, 23, TrackShape.XO);
        if (!DIAGONAL)
            line.track(branchEnd, 0, 1, 30, TrackShape.ZO);
        line.track(diagonalStart, 1, 1, 50, Math.abs(TrackShape.PD.getAxes().getFirst().normalize().dot(diagonal)) > 0.9 ? TrackShape.PD : TrackShape.ND);
        var bend = line.curve(mainEnd, east, diagonalStart, diagonal, true);
        var first = line.hang(CurveLine.straight(start.getBottomCenter(), turnout.getBottomCenter()), 15, false, 6, null);
        var main = line.hang(CurveLine.straight(turnout.getBottomCenter(), bend.getFirst()), 10, false, 6, first.getLast());
        main = line.hang(bend, 8, false, 6, main.getLast());
        line.hang(CurveLine.straight(diagonalStart.getBottomCenter(), diagonalStart.getBottomCenter().add(48, 0, 48)), 14, false, 6, main.getLast());
        feeder = first.getFirst();
        level.players().get(0).setGameMode(GameType.SPECTATOR);
        if (DIAGONAL)
            return;
        level.players().get(0).setGameMode(GameType.CREATIVE);
        var branch = line.curve(turnout, east, branchEnd, new Vec3(0, 0, 1), true);
        var turning = line.hang(branch, 8, true, 6, first.getLast());
        line.hang(CurveLine.straight(branchEnd.getBottomCenter(), branchEnd.getBottomCenter().add(0, 0, 28)), 14, true, 6, turning.getLast());
        level.players().get(0).setGameMode(GameType.SPECTATOR);
    }

    private static final BlockPos BRANCH_END = new BlockPos(39, Y, 15), DIAGONAL_START = new BlockPos(56, Y, 6);

    private static void buildTracks(ServerLevel level) {
        var player = level.players().get(0);
        player.setGameMode(GameType.CREATIVE);
        var line = new CurveLine(level, player);
        Vec3 east = new Vec3(1, 0, 0), diagonal = new Vec3(1, 0, 1).normalize();
        BlockPos turnout = new BlockPos(24, Y, 0), branchEnd = BRANCH_END, mainEnd = new BlockPos(42, Y, 0), diagonalStart = DIAGONAL_START;
        for (int x = -HALF; x <= 42; x++)
            level.setBlockAndUpdate(new BlockPos(x, Y, 0), BuiltInRegistries.BLOCK.get(ResourceLocation.parse("railways:track_oak")).defaultBlockState().setValue(TrackBlock.SHAPE, TrackShape.XO));
        if (!BEND)
            line.track(branchEnd, 0, 1, 30, TrackShape.ZO);
        line.track(diagonalStart, 1, 1, 50, Math.abs(TrackShape.PD.getAxes().getFirst().normalize().dot(diagonal)) > 0.9 ? TrackShape.PD : TrackShape.ND);
        line.curve(mainEnd, east, diagonalStart, diagonal, true);
        if (!BEND)
            line.curve(turnout, east, branchEnd, new Vec3(0, 0, 1), true);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(PowerGridCatenary.THIRD_RAIL.get()));
        player.getInventory().setItem(1, PowerGridCatenary.SHOE.toStack());
        Vec3 start = new Vec3(10.5, Y, 2.7);
        player.setPos(start);
        ThirdRailTests.click(level, player, start);
    }

    private static void buildThirdRail(ServerLevel level) {
        var player = level.players().get(0);
        player.getMainHandItem().remove(PowerGridCatenary.RAIL_START);
        Vec3 diagonal = new Vec3(1, 0, 1).normalize();
        BlockPos branchEnd = BRANCH_END, diagonalStart = DIAGONAL_START;
        Vec3 side = new Vec3(-diagonal.z, 0, diagonal.x);
        // The main line on the side of the branch, up to the bend; from there on another section. And the outside of the branch.
        Vec3[][] parts = {{new Vec3(-18.5, Y, 2.7), new Vec3(38.5, Y, 2.7)}, {new Vec3(40.5, Y, 2.7), diagonalStart.getBottomCenter().add(diagonal.scale(40)).add(side.scale(2.2))},
                {branchEnd.getBottomCenter().add(2.2, 0, 25), branchEnd.getBottomCenter().add(2.2, 0, -1)}};
        for (Vec3[] part : BEND ? new Vec3[][]{parts[0], parts[1]} : parts)
            for (Vec3 at : part) {
                player.setPos(at.add(0, 0.2, 0));
                System.out.println("THIRD click " + at + " " + ThirdRailTests.click(level, player, at));
            }
        var rails = com.clau.catenary.thirdrail.ThirdRailEntity.loaded(level);
        System.out.println("THIRD sections " + rails.size());
        for (var rail : rails) {
            System.out.printf("THIRD %.1f blocks, %s at %s%n", rail.length(), rail.runs(), rail.position());
            for (var end : List.of(rail.getEndpoint1(), rail.getEndpoint2())) {
                BlockPos post = ((BlockWireEndpoint) end).getPos();
                if (post.getX() == -19)
                    feeder = post;
                // The second section has a source of its own, with less voltage.
                if (post.getX() == 40) {
                    BlockPos source = new BlockPos(40, Y, 6), bond = new BlockPos(39, Y, -2);
                    level.setBlockAndUpdate(source, ModdedBlocks.CREATIVE_VOLTAGE_SOURCE.getDefaultState());
                    ((CreativeSourceBlockEntity) level.getBlockEntity(source)).setValue(VOLTS * 0.8f);
                    level.setBlockAndUpdate(bond, PowerGridCatenary.RAIL_BOND.get().defaultBlockState());
                    wire(level, source, 0, post, 0, ModdedItems.WIRE.get(), 3);
                    wire(level, source, 1, bond, 0, ModdedItems.WIRE.get(), 9);
                }
            }
        }
        player.setGameMode(GameType.SPECTATOR);
    }

    static void buildTrain(ServerLevel level) {
        BlockState floor = Blocks.IRON_BLOCK.defaultBlockState();
        for (int x = 7; x <= 15; x++)
            for (int z = -1; z <= 1; z++)
                level.setBlockAndUpdate(new BlockPos(x, Y + 2, z), floor);
        BlockState bogey = AllBlocks.SMALL_BOGEY.getDefaultState().setValue(BlockStateProperties.HORIZONTAL_AXIS, Direction.Axis.X);
        level.setBlockAndUpdate(new BlockPos(8, Y + 1, 0), bogey);
        level.setBlockAndUpdate(new BlockPos(14, Y + 1, 0), bogey);
        level.setBlockAndUpdate(new BlockPos(9, Y + 1, 0), LoconauticsRegistries.BEARING_AXLE.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
        level.setBlockAndUpdate(MOTOR, ModdedBlocks.ELECTRIC_MOTOR.getDefaultState().setValue(BlockStateProperties.FACING, Direction.WEST));
        level.setBlockAndUpdate(RAIL, PowerGridCatenary.RAIL_CONTACT.get().defaultBlockState());
        level.setBlockAndUpdate(PANTO, PowerGridCatenary.PANTOGRAPH.get().defaultBlockState()
                .setValue(HorizontalElectricBlock.HORIZONTAL_FACING, Direction.EAST));
        level.setBlockAndUpdate(GAUGES.north(), floor);
        level.setBlockAndUpdate(GAUGES, ControlBlocks.LOCOMOTIVE_GAUGE.get().defaultBlockState()
                .setValue(BlockStateProperties.ATTACH_FACE, AttachFace.WALL).setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
        var gauges = (GaugeBlockEntity) level.getBlockEntity(GAUGES);
        var metrics = GaugeMetric.valuesOf(ROOF ? GaugeMetric.Group.valueOf("POWERGRID_TRANSFORMER") : GaugeMetric.Group.of(level.getBlockEntity(PANTO)));
        for (int i = 0; i < metrics.length; i++)
            gauges.addGauge(QuadrantSlot.values()[i], ROOF ? TRANSFORMER : PANTO, metrics[i]);
        if (ROOF) {
            level.setBlockAndUpdate(TRANSFORMER.below(), Blocks.AIR.defaultBlockState());
            com.clau.catenary.transformer.RoofTransformerBlock.fill(level, TRANSFORMER, PowerGridCatenary.ROOF_TRANSFORMER.get().defaultBlockState()
                    .setValue(com.clau.catenary.transformer.RoofTransformerBlock.PART, com.clau.catenary.transformer.RoofPart.MIDDLE)
                    .setValue(HorizontalElectricBlock.HORIZONTAL_FACING, Direction.EAST));
            var coils = (TransformerBlockEntity) level.getBlockEntity(TRANSFORMER);
            coils.makePrimary(0, 1, 216, ModdedItems.WIRE.get());
            coils.makeSecondary(2, 3, 18, ModdedItems.WIRE.get());
            wire(level, PANTO, 0, HIGH, 0, ModdedItems.WIRE.get(), 2);
            wire(level, HIGH, 1, RAIL, 0, ModdedItems.WIRE.get(), 2);
            wire(level, TRANSFORMER, 2, MOTOR, 0, ModdedItems.WIRE.get(), 2);
            wire(level, TRANSFORMER, 3, MOTOR, 1, ModdedItems.WIRE.get(), 2);
            if (LIGHTS || JUMPER)
                buildLights(level);
            if (JUMPER) {
                level.setBlockAndUpdate(new BlockPos(6, Y + 2, 0), BuiltInRegistries.BLOCK.get(ResourceLocation.parse("loconautics:knuckle")).defaultBlockState()
                        .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST));
                for (int z = -1; z <= 1; z += 2)
                    level.setBlockAndUpdate(new BlockPos(6, Y + 2, z), PowerGridCatenary.JUMPER.get().defaultBlockState()
                            .setValue(HorizontalElectricBlock.HORIZONTAL_FACING, Direction.WEST));
                wire(level, LOW, 2, new BlockPos(6, Y + 2, 1), 0, ModdedItems.WIRE.get(), 4);
                wire(level, LOW, 3, new BlockPos(6, Y + 2, 1), 1, ModdedItems.WIRE.get(), 4);
                wire(level, LOW, 2, new BlockPos(6, Y + 2, -1), 0, ModdedItems.WIRE.get(), 4);
                wire(level, LOW, 3, new BlockPos(6, Y + 2, -1), 1, ModdedItems.WIRE.get(), 4);
            }
            return;
        }
        if (THIRD) {
            level.setBlockAndUpdate(PANTO, Blocks.AIR.defaultBlockState());
            for (int z = -1; z <= 1; z += 2) {
                BlockPos shoe = new BlockPos(11, Y + 1, z);
                level.setBlockAndUpdate(shoe, PowerGridCatenary.SHOE.get().defaultBlockState().setValue(HorizontalElectricBlock.HORIZONTAL_FACING, z > 0 ? Direction.SOUTH : Direction.NORTH));
                wire(level, shoe, 0, MOTOR, 0, ModdedItems.WIRE.get(), 2);
            }
            for (int i = 0; i < metrics.length; i++)
                gauges.addGauge(QuadrantSlot.values()[i], new BlockPos(11, Y + 1, 1), metrics[i]);
        } else
            wire(level, PANTO, 0, MOTOR, 0, ModdedItems.WIRE.get(), 2);
        wire(level, MOTOR, 1, RAIL, 0, ModdedItems.WIRE.get(), 2);
    }

    /** White headlights, red tail lights in series, and one of each colour beside the line. */
    private static void buildLights(ServerLevel level) {
        for (int z = -1; z <= 1; z++)
            for (int y = 3; y <= 4; y++) {
                level.setBlockAndUpdate(new BlockPos(15, Y + y, z), Blocks.RED_CONCRETE.defaultBlockState());
                level.setBlockAndUpdate(new BlockPos(7, Y + y, z), Blocks.RED_CONCRETE.defaultBlockState());
            }
        BlockPos[] tail = new BlockPos[2];
        for (int i = 0; i < 2; i++) {
            BlockPos front = new BlockPos(16, Y + 3, 2 * i - 1);
            light(level, front, PowerGridCatenary.HEADLIGHT.get(), LightColor.WHITE, Direction.EAST);
            ((com.clau.catenary.light.TrainLightBlockEntity) level.getBlockEntity(front)).setAim(4);
            wire(level, LOW, 2, front, 0, ModdedItems.WIRE.get(), 3);
            wire(level, LOW, 3, front, 1, ModdedItems.WIRE.get(), 3);
            tail[i] = new BlockPos(6, Y + 3, 2 * i - 1);
            light(level, tail[i], PowerGridCatenary.MARKER_LIGHT.get(), LightColor.RED, Direction.WEST);
        }
        wire(level, LOW, 2, tail[0], 0, ModdedItems.WIRE.get(), 3);
        wire(level, tail[0], 1, tail[1], 0, ModdedItems.WIRE.get(), 1);
        wire(level, tail[1], 1, LOW, 3, ModdedItems.WIRE.get(), 3);
    }

    private static void buildColours(ServerLevel level) {
        BlockPos source = new BlockPos(20, Y, 20);
        level.setBlockAndUpdate(source, ModdedBlocks.CREATIVE_VOLTAGE_SOURCE.getDefaultState());
        ((CreativeSourceBlockEntity) level.getBlockEntity(source)).setValue(240);
        for (LightColor color : LightColor.values()) {
            int x = color.ordinal() * 7;
            for (int y = 0; y < 3; y++)
                level.setBlockAndUpdate(new BlockPos(x, Y + y, 14), Blocks.SMOOTH_STONE.defaultBlockState());
            for (int dx = -3; dx <= 3; dx++)
                for (int y = 0; y < 4; y++)
                    level.setBlockAndUpdate(new BlockPos(x + dx, Y + y, 7), Blocks.SMOOTH_STONE.defaultBlockState());
            BlockPos high = new BlockPos(x, Y + 2, 13), marker = new BlockPos(x, Y + 3, 14);
            light(level, high, PowerGridCatenary.HEADLIGHT.get(), color, Direction.NORTH);
            ((com.clau.catenary.light.TrainLightBlockEntity) level.getBlockEntity(high)).setAim(color.ordinal() * 2);
            light(level, marker, PowerGridCatenary.MARKER_LIGHT.get(), color, Direction.UP);
            org.patryk3211.powergrid.electricity.GlobalElectricNetworks.makeSimpleConnection(level, new BlockWireEndpoint(source, 0), new BlockWireEndpoint(high, 0), 0.01f);
            org.patryk3211.powergrid.electricity.GlobalElectricNetworks.makeSimpleConnection(level, new BlockWireEndpoint(source, 1), new BlockWireEndpoint(high, 1), 0.01f);
            org.patryk3211.powergrid.electricity.GlobalElectricNetworks.makeSimpleConnection(level, new BlockWireEndpoint(source, 0), new BlockWireEndpoint(marker, 0), 1440f);
            org.patryk3211.powergrid.electricity.GlobalElectricNetworks.makeSimpleConnection(level, new BlockWireEndpoint(source, 1), new BlockWireEndpoint(marker, 1), 0.01f);
        }
    }

    private static void light(ServerLevel level, BlockPos pos, TrainLightBlock block, LightColor color, Direction facing) {
        level.setBlockAndUpdate(pos, block.defaultBlockState().setValue(TrainLightBlock.COLOR, color).setValue(TrainLightBlock.FACING, facing));
    }

    static void wire(ServerLevel level, BlockPos a, int ta, BlockPos b, int tb, Item item, int count) {
        level.addFreshEntity(HangingWireEntity.create(level, new BlockWireEndpoint(a, ta), new BlockWireEndpoint(b, tb), new ItemStack(item, count), null));
    }
}
