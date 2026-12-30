package com.clau.catenary.test;

import com.clau.catenary.light.TrainLightBlockEntity;
import com.clau.catenary.link.LightControl;
import com.clau.catenary.pantograph.PantographBlockEntity;
import com.clau.catenary.rail.Tracks;
import com.lycoris.loconautics.common.sable.SubLevelBlocks;
import com.lycoris.loconautics.trainphysics.SableTrain;
import com.lycoris.loconautics.trainphysics.spawn.SableTrainSpawner;
import com.lycoris.loconautics.trainphysics.teleport.TrainTeleporter;
import com.simibubi.create.content.trains.graph.TrackGraphHelper;
import com.simibubi.create.content.trains.track.TrackShape;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.features.TreeFeatures;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Started with -Pdemo=apartadero-fotos: the line of {@link SidingDemo} dressed for a picture, with hills and trees about
 * it and a platform, and on it a train that a player built in a world of his own, copied from the files named by
 * -Dcatenary.loco and -Dcatenary.cables. It takes its pictures by itself and closes.
 */
final class PhotoShoot {
    private static final int Y = SidingDemo.Y;
    /** A track out of the way to set the trains down on as they were built, lengthwise from north to south. */
    private static final BlockPos STAGE = new BlockPos(112, Y, -24);
    /** Where each one goes then: on the far straight by the platform, and on the main line past the turnout. */
    private static final BlockPos[] BERTH = {new BlockPos(38, Y, 40), new BlockPos(3, Y, 0)};
    private static final Vec3[] LOOKS = {new Vec3(-1, 0, 0), new Vec3(1, 0, 0)};
    private static final String[] NAMES = {"Regional 451", "Regional 452"};
    /** With -Dcatenary.probe: no pictures, only what the lamps of the train get at one voltage of the line after another. */
    private static final boolean PROBE = Boolean.getBoolean("catenary.probe");
    private static final int[] STEPS = {150, 400, 800, 1500, 2500, 3300, 4500, 5500};
    private static final int VOLTS = Integer.getInteger("catenary.volts", 150);
    private static final LocoCopy[] copies = new LocoCopy[2];
    private static final SableTrain[] trains = new SableTrain[2];

    /** Where a train stands: the corner its blocks are counted from, and its three axes, in the world. */
    record Frame(Vec3 corner, Vec3 x, Vec3 y, Vec3 z) {
        Vec3 at(Vec3 local) {
            return corner.add(x.scale(local.x)).add(y.scale(local.y)).add(z.scale(local.z));
        }
    }

    /** Told to the one who takes the pictures. */
    static final Frame[] frames = new Frame[2];

    private PhotoShoot() {
    }

    static void server(ServerLevel level, ServerPlayer player, int t) {
        try {
            if (t == 2) {
                var line = new CurveLine(level, player);
                line.trackId = CurveLine.RAILWAY;
                line.track(STAGE, 0, 1, 30, TrackShape.ZO);
            }
            if (t == 20)
                land(level);
            if (t == 45)
                station(level);
            for (int i = 0; i < 2; i++) {
                int from = 80 + 110 * i;
                if (t == from) {
                    // The second one in another paint.
                    Map<String, String> instead = new java.util.HashMap<>(Map.of("createcasing:industrial_iron_gearbox", "create:gearbox", "createcasing:gearbox", "create:gearbox"));
                    if (i == 1)
                        instead.put("minecraft:red_terracotta", "minecraft:blue_concrete");
                    copies[i] = LocoCopy.read(level, Path.of(System.getProperty("catenary.loco")), Integer.getInteger("catenary.loco.index", 0),
                            Path.of(System.getProperty("catenary.cables")), instead);
                    copies[i].place(level, STAGE.offset(-3, 1, 4));
                }
                if (t == from + 20) {
                    trains[i] = SableTrainSpawner.assembleAt(level, STAGE.offset(0, 1, 12), new Vec3(0, 0, 1), null, NAMES[i]);
                    System.out.println("PHOTO assembled " + trains[i]);
                }
                if (t == from + 24 && trains[i] != null)
                    copies[i].hang(level, SidingDemo.body(level, trains[i]));
                if (t == from + 60 && trains[i] != null) {
                    report(level, i, "on the stage");
                    var spot = TrackGraphHelper.getGraphLocationAt(level, BERTH[i], Direction.AxisDirection.POSITIVE, new Vec3(1, 0, 0));
                    var moved = TrainTeleporter.teleportToRail(trains[i], level, spot, new Vec3(0, 1, 0), LOOKS[i], line -> System.out.println("PHOTO " + line));
                    System.out.println("PHOTO moved " + NAMES[i] + ": " + (moved.ok() ? "yes" : moved.failure()));
                }
                if (t == from + 100 && trains[i] != null)
                    report(level, i, "at its berth");
            }
            if (t == 320) {
                for (int k = 0; k < 30; k++)
                    level.setBlock(STAGE.south(k), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                if (!PROBE)
                    SidingDemo.volts(level, VOLTS);
            }
            // Pantographs up and lights on, as from the switches and the lever of the cab.
            if (t > 300)
                for (SableTrain train : trains) {
                    var body = train == null ? null : SidingDemo.body(level, train);
                    if (body == null)
                        continue;
                    for (var panto : SubLevelBlocks.findAll(body, PantographBlockEntity.class))
                        panto.command(15, false);
                    for (var light : SubLevelBlocks.findAll(body, TrainLightBlockEntity.class))
                        light.command(LightControl.BRIGHTNESS, 15);
                }
            if (PROBE && t >= 400 && (t - 400) % 60 == 0 && (t - 400) / 60 < STEPS.length)
                SidingDemo.volts(level, STEPS[(t - 400) / 60]);
            if (t > 320 && (PROBE ? (t - 400) % 60 == 55 : t % 20 == 0))
                for (int i = 0; i < 2; i++)
                    if (trains[i] != null)
                        report(level, i, PROBE && t >= 400 ? STEPS[Math.min(STEPS.length - 1, (t - 400) / 60)] + " V on the line" : t % 200 == 0 ? "t=" + t : null);
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    /** Where the train is, for the one who takes the pictures; and said aloud if there is a when. */
    private static void report(ServerLevel level, int i, String when) {
        var body = SidingDemo.body(level, trains[i]);
        if (body == null) {
            if (when != null)
                System.out.println("PHOTO " + NAMES[i] + " " + when + ": no body");
            return;
        }
        Vec3 corner = LocoCopy.world(body, 0, 0, 0);
        frames[i] = new Frame(corner, LocoCopy.world(body, 1, 0, 0).subtract(corner), LocoCopy.world(body, 0, 1, 0).subtract(corner), LocoCopy.world(body, 0, 0, 1).subtract(corner));
        if (when == null)
            return;
        Vec3 middle = frames[i].at(new Vec3(3.5, 0, 8.5));
        StringBuilder said = new StringBuilder();
        for (var panto : SubLevelBlocks.findAll(body, PantographBlockEntity.class))
            said.append(String.format(" pantograph up %s touching %s %.0f V %.1f A height %.2f;", panto.isUp(), panto.isConnected(), panto.voltage(), panto.current(), panto.height(1)));
        for (var coil : SubLevelBlocks.findAll(body, com.clau.catenary.transformer.RoofTransformerBlockEntity.class))
            said.append(String.format(" transformer %.0f V to %.0f V;", coil.primaryVoltage(), coil.secondaryVoltage()));
        for (var light : SubLevelBlocks.findAll(body, TrainLightBlockEntity.class))
            said.append(String.format(" light %s %.0f V glow %d;", light.bulb(), light.voltage(), light.glow()));
        System.out.printf("PHOTO %s %s: middle of its floor at %.1f %.1f %.1f, its x looks %.0f %.0f %.0f and its z %.0f %.0f %.0f, derailed %s, speed %.2f;%s%n", NAMES[i], when,
                middle.x, middle.y, middle.z, frames[i].x.x, frames[i].x.y, frames[i].x.z, frames[i].z.x, frames[i].z.y, frames[i].z.z, trains[i].isDerailed(), trains[i].speed(), said);
    }

    // ---- The country around the line.

    /** How high the ground stands over the plain: nothing about the line, and hills around it. */
    private static int rise(int x, int z) {
        double out = Math.max(Math.max(-78 - x, x - 124), Math.max(-22 - z, z - 54));
        if (out <= 0)
            return 0;
        double wave = 5 * Math.sin(x * 0.045 + 1.3) * Math.cos(z * 0.06 + 0.4) + 3 * Math.sin(x * 0.11 + z * 0.09) + 2 * Math.cos(x * 0.23 - z * 0.19);
        double height = (out - 4) * 0.42 + wave * Math.min(1, out / 14);
        return (int) Mth.clamp(Math.round(height), 0, 34);
    }

    private static void land(ServerLevel level) {
        RandomSource random = RandomSource.create(451);
        // Ballast under every track, and a bed of it to the sides.
        for (var point : Tracks.pointsIn(level, new AABB(-80, Y - 1, -20, 90, Y + 2, 50))) {
            Vec3 across = new Vec3(-point.along().z, 0, point.along().x);
            for (double side = -2.4; side <= 2.4; side += 0.4) {
                BlockPos bed = BlockPos.containing(point.at().add(across.scale(side))).atY(Y - 1);
                if (level.getBlockState(bed).is(Blocks.GRASS_BLOCK))
                    level.setBlock(bed, (Math.abs(side) > 1.9 && random.nextInt(3) == 0 ? Blocks.COARSE_DIRT : Blocks.GRAVEL).defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        // The hills.
        int set = 0;
        for (int x = -150; x <= 196; x++)
            for (int z = -94; z <= 126; z++) {
                int rise = rise(x, z);
                for (int up = 0; up < rise; up++) {
                    BlockState of = up == rise - 1 ? Blocks.GRASS_BLOCK.defaultBlockState() : up >= rise - 3 ? Blocks.DIRT.defaultBlockState() : Blocks.STONE.defaultBlockState();
                    // Only the skin of them: nobody sees what is inside.
                    if (up >= rise - 3 || rise(x + 1, z) <= up || rise(x - 1, z) <= up || rise(x, z + 1) <= up || rise(x, z - 1) <= up) {
                        level.setBlock(new BlockPos(x, Y + up, z), of, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                        set++;
                    }
                }
            }
        // Trees on them, and a few on the plain where nothing stands; grass and flowers between.
        var features = level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE);
        List<ResourceKey<ConfiguredFeature<?, ?>>> kinds = List.of(TreeFeatures.OAK, TreeFeatures.OAK, TreeFeatures.BIRCH, TreeFeatures.FANCY_OAK, TreeFeatures.SPRUCE, TreeFeatures.PINE);
        int trees = 0;
        for (int tries = 0; tries < 900; tries++) {
            int x = -146 + random.nextInt(338), z = -90 + random.nextInt(212), rise = rise(x, z);
            if (rise == 0 && (!clear(level, x, z, 6) || random.nextInt(4) != 0))
                continue;
            var kind = kinds.get(rise > 14 ? 4 + random.nextInt(2) : random.nextInt(4));
            if (features.getHolderOrThrow(kind).value().place(level, level.getChunkSource().getGenerator(), random, new BlockPos(x, Y + rise, z)))
                trees++;
        }
        Block[] flowers = {Blocks.POPPY, Blocks.DANDELION, Blocks.OXEYE_DAISY, Blocks.CORNFLOWER, Blocks.AZURE_BLUET};
        for (int tries = 0; tries < 9000; tries++) {
            int x = -146 + random.nextInt(338), z = -90 + random.nextInt(212), rise = rise(x, z);
            BlockPos on = new BlockPos(x, Y + rise, z);
            if (!level.getBlockState(on).isAir() || !level.getBlockState(on.below()).is(Blocks.GRASS_BLOCK) || rise == 0 && !clear(level, x, z, 2))
                continue;
            int pick = random.nextInt(14);
            level.setBlock(on, (pick == 0 ? flowers[random.nextInt(flowers.length)] : pick < 4 ? Blocks.FERN : Blocks.SHORT_GRASS).defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        System.out.printf("PHOTO land: %d blocks of hill, %d trees%n", set, trees);
    }

    /** Whether there is nothing but grass this far around, on the plain. */
    private static boolean clear(ServerLevel level, int x, int z, int around) {
        for (int dx = -around; dx <= around; dx++)
            for (int dz = -around; dz <= around; dz++) {
                BlockPos ground = new BlockPos(x + dx, Y - 1, z + dz);
                if (!level.getBlockState(ground).is(Blocks.GRASS_BLOCK))
                    return false;
                for (int up = 1; up <= 10; up++)
                    if (!level.getBlockState(ground.above(up)).isAir())
                        return false;
            }
        return true;
    }

    /** A platform by the far straight, on the inner side, with its lamps and a shelter; and a floor under the desk of the line. */
    private static void station(ServerLevel level) {
        BlockState stone = Blocks.SMOOTH_STONE.defaultBlockState(), edge = Blocks.POLISHED_ANDESITE.defaultBlockState(),
                line = Blocks.YELLOW_CONCRETE.defaultBlockState(), brick = Blocks.BRICKS.defaultBlockState();
        for (int x = 26; x <= 56; x++)
            for (int z = 31; z <= 36; z++)
                level.setBlock(new BlockPos(x, Y, z), z == 36 ? edge : z == 35 ? line : stone, Block.UPDATE_ALL);
        // Lamps along it.
        for (int x = 28; x <= 54; x += 13) {
            for (int up = 1; up <= 4; up++)
                level.setBlock(new BlockPos(x, Y + up, 32), Blocks.SPRUCE_FENCE.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(new BlockPos(x, Y + 5, 32), Blocks.SPRUCE_SLAB.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(new BlockPos(x, Y + 4, 33), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), Block.UPDATE_ALL);
            level.setBlock(new BlockPos(x, Y + 5, 33), Blocks.SPRUCE_SLAB.defaultBlockState(), Block.UPDATE_ALL);
        }
        // The building: brick below, plaster above, a roof of slabs that hangs over the platform.
        for (int x = 34; x <= 48; x++)
            for (int z = 25; z <= 30; z++) {
                boolean wall = x == 34 || x == 48 || z == 25 || z == 30;
                level.setBlock(new BlockPos(x, Y, z), stone, Block.UPDATE_ALL);
                for (int up = 1; up <= 4; up++) {
                    boolean window = up >= 2 && up <= 3 && (z == 30 || z == 25) && (x - 34) % 3 != 0 && x != 41, door = z == 30 && x == 41 && up <= 2;
                    if (wall)
                        level.setBlock(new BlockPos(x, Y + up, z), door ? Blocks.AIR.defaultBlockState() : window ? Blocks.GLASS_PANE.defaultBlockState()
                                : up == 1 ? brick : Blocks.WHITE_TERRACOTTA.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
        for (int x = 33; x <= 49; x++)
            for (int z = 24; z <= 34; z++)
                level.setBlock(new BlockPos(x, Y + 5, z), Blocks.DARK_OAK_SLAB.defaultBlockState(), Block.UPDATE_ALL);
        for (int x = 34; x <= 48; x += 7)
            for (int up = 1; up <= 4; up++)
                level.setBlock(new BlockPos(x, Y + up, 34), Blocks.DARK_OAK_FENCE.defaultBlockState(), Block.UPDATE_ALL);
        for (int x = 36; x <= 46; x += 5)
            level.setBlock(new BlockPos(x, Y + 4, 32), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), Block.UPDATE_ALL);
        // The windows join their neighbours only when they are told.
        for (int x = 34; x <= 48; x++)
            for (int up = 2; up <= 3; up++)
                for (int z : new int[]{25, 30}) {
                    BlockPos pane = new BlockPos(x, Y + up, z);
                    if (level.getBlockState(pane).is(Blocks.GLASS_PANE))
                        level.setBlock(pane, Block.updateFromNeighbourShapes(level.getBlockState(pane), level, pane), Block.UPDATE_ALL);
                }
        // A paved floor under the manager, the desk and the computer of the line.
        for (int x = -32; x <= -24; x++)
            for (int z = 5; z <= 10; z++) {
                BlockPos ground = new BlockPos(x, Y - 1, z);
                level.setBlock(ground, stone, Block.UPDATE_ALL);
            }
    }

    // ---- The pictures.

    /**
     * A picture: its name, the time of day, where the eye is and what it looks at, and how wide. With a train, the two places
     * are counted in its blocks from its lowest corner: 7 wide, 6 high, 17 long.
     */
    private record Shot(String name, int time, int train, Vec3 eye, Vec3 target, int fov) {
    }

    private static final List<Shot> SHOTS = new ArrayList<>();
    private static int shot = -1, wait, time = -1;

    private static void world(String name, int time, double ex, double ey, double ez, double tx, double ty, double tz, int fov) {
        SHOTS.add(new Shot(name, time, -1, new Vec3(ex, Y + ey, ez), new Vec3(tx, Y + ty, tz), fov));
    }

    private static void train(String name, int time, int train, double ex, double ey, double ez, double tx, double ty, double tz, int fov) {
        SHOTS.add(new Shot(name, time, train, new Vec3(ex, ey, ez), new Vec3(tx, ty, tz), fov));
    }

    private static void shots() {
        int morning = 3000, noon = 6000, day = 9000, evening = 11800, sunset = 12300, dusk = 12600, night = 13800;
        // The first train at its platform. Its +x side looks away from the platform, its +z end is its front.
        train("llegada", evening, 0, 7.0, 0.9, 22.5, 3.5, 3.0, 13, 55);
        train("llegada-tele", evening, 0, 6.9, 1.5, 36, 3.5, 3.2, 12, 28);
        train("anden", evening, 0, -3.2, 2.7, 19.5, 1.0, 2.6, 9, 60);
        world("lejos", evening, 2.5, 6.6, 33.5, 32.5, 4.5, 39.3, 60);
        world("via", evening, -2.0, 1.45, 41.7, 10.0, 0.9, 40.6, 50);
        world("anden-frente", sunset, 22.5, 3.9, 36.6, 41.4, 4.9, 43.1, 55);
        train("lateral", day, 0, 21.0, 2.0, 10.5, 3.5, 2.6, 8.5, 55);
        train("techo", day, 0, -2.2, 8.8, 15.0, 3.5, 6.3, 9.0, 55);
        train("pantografo", day, 0, 7.4, 5.3, 16.2, 3.5, 6.9, 12.3, 45);
        train("cabina", day, 0, 3.5, 2.78, 14.05, 3.5, 2.55, 16.5, 90);
        train("cabina-lado", day, 0, 2.2, 2.85, 14.15, 4.3, 2.55, 16.0, 85);
        // The second one past the turnout, with the signals of the station before it.
        world("senales", day, -47.0, 4.2, 6.2, -27.6, 4.0, 1.4, 55);
        world("desvio", day, -32.5, 2.4, 1.9, -17.0, 1.6, -0.6, 55);
        world("desvio-alto", day, -35.0, 8.0, 5.0, -18.0, 0.5, -1.5, 55);
        train("frente-2", day, 1, 5.6, 0.9, 28.0, 3.5, 2.9, 13, 40);
        // The desk of the line, its antenna, and the whole of it from above.
        world("puesto", day, -31.5, 2.9, 11.6, -24.5, 1.5, 5.0, 60);
        world("puesto-cerca", day, -28.5, 2.6, 10.4, -26.5, 1.5, 6.5, 60);
        world("antena", day, -36.5, 2.2, 13.0, -34.0, 4.8, 7.2, 50);
        world("antena-2", day, -38.0, 3.2, 12.0, -34.0, 4.6, 7.3, 45);
        world("vista-oeste", day, -96.0, 23.6, 20.0, -40.0, 3.0, 20.0, 70);
        world("vista", noon, 5.0, 47.6, 84.0, 5.0, 0, 36.0, 70);
        train("tres-cuartos", morning, 0, 17.0, 3.0, -6.0, 3.5, 2.6, 9, 50);
        // At dusk and by night, with the lamps on.
        train("llegada-ocaso", dusk, 0, 7.0, 0.9, 22.5, 3.5, 3.0, 13, 55);
        train("anden-ocaso", dusk, 0, -3.2, 2.7, 19.5, 1.0, 2.6, 9, 60);
        world("senales-ocaso", dusk, -47.0, 4.2, 6.2, -27.6, 4.0, 1.4, 55);
        train("frente-2-ocaso", dusk, 1, 5.6, 0.9, 28.0, 3.5, 2.9, 13, 40);
        train("anden-noche", night, 0, -3.2, 2.7, 19.5, 1.0, 2.6, 9, 60);
        train("llegada-noche", night, 0, 6.5, 0.9, 28.5, 3.5, 2.9, 13, 40);
        String only = System.getProperty("catenary.shots");
        if (only != null)
            SHOTS.removeIf(one -> !List.of(only.split(",")).contains(one.name));
    }

    private static int desk;

    /** Last, the plan of the line on the desk, as the one who works it sees it: whole, with a train chosen, and with a signal. */
    private static void desk(Minecraft mc) {
        var plan = mc.screen instanceof com.clau.catenary.client.PlanScreen open ? open : null;
        switch (++desk) {
            case 1 -> {
                mc.options.fov().set(70);
                mc.player.connection.sendCommand("time set 9000");
                mc.player.connection.sendCommand("gamemode creative");
                SidingDemo.stand(mc, -27.5, 10.2, 180, 25);
            }
            case 40 -> mc.gameMode.useItemOn(mc.player, net.minecraft.world.InteractionHand.MAIN_HAND,
                    new net.minecraft.world.phys.BlockHitResult(SidingDemo.DESK.getCenter(), Direction.SOUTH, SidingDemo.DESK, false));
            case 80 -> picture(mc, plan == null ? null : "plano");
            case 85 -> System.out.println("PHOTO train chosen: " + (plan != null && plan.clickTrain(NAMES[1])));
            case 110 -> picture(mc, plan == null ? null : "plano-tren");
            case 115 -> System.out.println("PHOTO signal chosen: " + (plan != null && plan.clickSignal("S1")));
            case 140 -> picture(mc, plan == null ? null : "plano-senal");
            case 150 -> mc.stop();
            default -> {
            }
        }
    }

    private static void picture(Minecraft mc, String name) {
        if (name == null) {
            System.out.println("PHOTO the plan is not open");
            return;
        }
        Screenshot.grab(mc.gameDirectory, "foto-" + name + ".png", mc.getMainRenderTarget(), m -> {});
        System.out.println("PHOTO picture " + name);
    }

    static void client(Minecraft mc, int t) {
        if (PROBE) {
            if (t > 400 + 60 * STEPS.length + 10)
                mc.stop();
            return;
        }
        if (t < 400)
            return;
        if (shot < 0) {
            shots();
            shot = 0;
            wait = 0;
            mc.options.hideGui = true;
            mc.player.connection.sendCommand("gamemode spectator");
            mc.player.connection.sendCommand("weather clear");
        }
        if (shot >= SHOTS.size()) {
            desk(mc);
            return;
        }
        Shot now = SHOTS.get(shot);
        if (wait == 0) {
            Frame frame = now.train < 0 ? null : frames[now.train];
            if (now.train >= 0 && frame == null) {
                System.out.println("PHOTO no train for " + now.name);
                shot++;
                return;
            }
            Vec3 eye = frame == null ? now.eye : frame.at(now.eye), look = (frame == null ? now.target : frame.at(now.target)).subtract(eye);
            double yaw = Math.toDegrees(Math.atan2(-look.x, look.z)), pitch = -Math.toDegrees(Math.atan2(look.y, look.horizontalDistance()));
            if (time != now.time)
                mc.player.connection.sendCommand("time set " + now.time);
            mc.options.fov().set(now.fov);
            mc.player.connection.sendCommand(String.format(java.util.Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f %.1f", eye.x, eye.y - 1.62, eye.z, yaw, pitch));
        }
        wait++;
        if (wait == (time != now.time ? 110 : 60)) {
            Screenshot.grab(mc.gameDirectory, "foto-" + now.name + ".png", mc.getMainRenderTarget(), m -> {});
            System.out.println("PHOTO picture " + now.name + " at " + mc.getWindow().getWidth() + "x" + mc.getWindow().getHeight());
            time = now.time;
            shot++;
            wait = 0;
        }
    }
}
