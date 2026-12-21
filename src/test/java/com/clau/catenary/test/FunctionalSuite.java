package com.clau.catenary.test;

import com.clau.catenary.interlocking.CabinetBlockEntity;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.interlocking.PointMachineBlockEntity;
import com.clau.catenary.interlocking.Route;
import com.clau.catenary.linking.Linkable;
import com.clau.catenary.onboard.EvcBlockEntity;
import com.clau.catenary.speed.DynamicSpeedSignBlockEntity;
import com.lycoris.loconautics.trainphysics.SableTrain;
import com.lycoris.loconautics.trainphysics.spawn.SableTrainSpawner;
import com.simibubi.create.content.trains.track.TrackShape;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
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

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Started with -Pdemo=pruebas (or pruebas-salir, which closes the game at the end): real trains of Loconautics, one
 * test on each of several parallel lines under catenary, each checking one element of the signalling with the motor
 * always on and only the EVC braking. Each line checks itself and the results go to the log and to pruebas.txt.
 */
@EventBusSubscriber(modid = PowerGridCatenary.ID, value = Dist.CLIENT)
public class FunctionalSuite {
    static final String DEMO = System.getProperty("catenary.demo", "");
    static final boolean ON = DEMO.startsWith("pruebas"), EXIT = DEMO.equals("pruebas-salir");
    private static final int Y = -60, END = 380, REPORT = Integer.getInteger("catenary.report", 1500);
    private static final int TRACTION = 0, LIMIT = 40, RED = 80, BLOCK = 120, SWITCH = 160, TRIP = 200, GREEN = 240, OVERRUN = 280, MERGE = 320, BRANCH = MERGE + 8, CONTROLLED = 360, SIDE = CONTROLLED + 8, AUTO = 400, AUTO_SIDE = AUTO + 8;
    private static final int[] LANES = {TRACTION, LIMIT, RED, BLOCK, SWITCH, TRIP, GREEN, OVERRUN, MERGE, CONTROLLED, AUTO};
    /** Every straight that has its own lineside: the lanes, and the second track that joins the merge lane. */
    private static final int[] TRACKS = {TRACTION, LIMIT, RED, BLOCK, SWITCH, TRIP, GREEN, OVERRUN, MERGE, BRANCH, CONTROLLED, SIDE, AUTO, AUTO_SIDE};
    private static boolean created, armed, done;
    private static int clientTicks, t;
    private static final List<Run> runs = new ArrayList<>();
    private static final List<String> report = new ArrayList<>();
    private static final List<BlockPos[]> balises = new ArrayList<>();
    private static final List<BlockPos[]> signals = new ArrayList<>();
    private static List<BlockPos> switchArms, controlledArms, autoArms;
    private static BlockPos machine, sign;
    private static Route before, after;

    /** What one train did, watched every few ticks. */
    private static final class Run {
        final String name;
        final int lane;
        final double startX;
        SableTrain train;
        Vec3 pos, last;
        double kmh, maxKmh, maxX = -1e9, maxBefore60, maxAfter130, minAfter150 = Double.MAX_VALUE, minBetween = Double.MAX_VALUE, maxZ = -1e9;
        boolean fs, tripped, braked, braking, stoppedOnce, movedAfterTrip, sawStop, sawRight, derailed;
        int limitAfter45 = -1, stoppedAt = -1, stillFor;
        double stopX = Double.NaN;
        EvcBlockEntity.Mode mode;

        Run(String name, int lane, double startX) {
            this.name = name;
            this.lane = lane;
            this.startX = startX;
        }

        double x() {
            return pos == null ? Double.NaN : pos.x;
        }
    }

    @SubscribeEvent
    static void client(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (!ON)
            return;
        if (!created && mc.screen instanceof TitleScreen && mc.getOverlay() == null) {
            created = true;
            mc.options.pauseOnLostFocus = false;
            GameRules rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            String name = "Pruebas " + System.currentTimeMillis() / 1000;
            mc.createWorldOpenFlows().createFreshLevel(name,
                    new LevelSettings(name, GameType.CREATIVE, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(1, false, false),
                    reg -> reg.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), mc.screen);
            return;
        }
        if (mc.player == null || mc.level == null)
            return;
        clientTicks++;
        if (clientTicks == 40) {
            mc.player.connection.sendCommand("time set 6000");
            for (int z : LANES)
                mc.player.connection.sendCommand("forceload add -32 " + (z - 14) + " " + (END + 16) + " " + (z + 16));
        }
        if (clientTicks == 100)
            armed = true;
        if (done && EXIT)
            mc.stop();
    }

    @SubscribeEvent
    static void server(ServerTickEvent.Post event) {
        if (!ON || !armed || done || event.getServer().getPlayerList().getPlayers().isEmpty())
            return;
        ServerLevel level = event.getServer().overworld();
        ServerPlayer player = event.getServer().getPlayerList().getPlayers().get(0);
        t++;
        try {
            step(level, player);
        } catch (RuntimeException e) {
            e.printStackTrace();
            report.add("PRUEBA montaje FALLO: " + e);
            finish();
        }
    }

    private static void step(ServerLevel level, ServerPlayer player) {
        if (t == 1)
            build(level, player);
        if (t == 30)
            lineside(level);
        if (t == 40)
            aim(level);
        if (t == 60)
            orient(level);
        if (t == 60) {
            link(level);
            before = ((PointMachineBlockEntity) level.getBlockEntity(machine)).route();
        }
        if (t == 70) {
            level.setBlockAndUpdate(machine.south(), Blocks.REDSTONE_BLOCK.defaultBlockState());
            for (int lane : new int[]{RED, BLOCK})
                hold(level, lane == RED ? new BlockPos(120, Y + 1, RED + 3) : new BlockPos(200, Y + 1, BLOCK + 3), true);
        }
        if (t == 200)
            after = ((PointMachineBlockEntity) level.getBlockEntity(machine)).route();
        if (t == 80) {
            runs.add(train(level, "traccion", TRACTION, 0));
            runs.add(train(level, "limite", LIMIT, 0));
            runs.add(train(level, "rojo", RED, 0));
            runs.add(train(level, "canton-delante", BLOCK, 60));
            runs.add(train(level, "canton-detras", BLOCK, 0));
            runs.add(train(level, "aguja", SWITCH, 0));
            runs.add(train(level, "disparo", TRIP, 0));
            runs.add(train(level, "verde", GREEN, 0));
            runs.add(train(level, "rebase", OVERRUN, 0));
            // Two trains side by side that reach the merge at the same time: only one may have the way.
            runs.add(train(level, "fusion-recta", MERGE, 0));
            runs.add(train(level, "fusion-ramal", BRANCH, 0));
            runs.add(train(level, "itinerario", CONTROLLED, 0));
            // The first one waits on the straight way at a red signal, so the one behind has to be sent by the branch.
            runs.add(train(level, "auto-delante", AUTO, 150));
            runs.add(train(level, "auto-detras", AUTO, 0));
        }
        if (t == 100)
            for (Run run : runs) {
                run.train = SableTrainSpawner.assembleAt(level, new BlockPos((int) run.startX, Y + 2, run.lane), new Vec3(1, 0, 0), null, run.name);
                if (run.train == null)
                    report.add("PRUEBA " + run.name + " FALLO: el tren no se montó");
            }
        if (t == 110) {
            for (Run run : runs)
                if (run.train != null)
                    SidingDemo.equip(level, run.train);
            player.teleportTo(level, 60, Y + 30, -30, 160, 35);
        }
        if (t == 60 || t == 130)
            for (BlockPos[] b : balises)
                if (level.getBlockEntity(b[0]) instanceof com.clau.catenary.balise.BaliseBlockEntity balise)
                    System.out.println("PRUEBAS t=" + t + " balise " + b[0] + " spot " + balise.spot() + " facing " + balise.facing() + " says " + balise.telegram());
        if (t > 110 && t % 20 == 0 && !runs.isEmpty() && runs.get(1).train != null) {
            var body = SidingDemo.body(level, runs.get(1).train);
            var antenna = body == null ? null : com.lycoris.loconautics.common.sable.SubLevelBlocks.find(body, com.clau.catenary.onboard.AntennaBlockEntity.class);
            if (antenna != null && t < 400)
                System.out.println("PRUEBAS t=" + t + " antenna of limite at " + antenna.where() + " block " + antenna.getBlockPos() + " level " + antenna.getLevel() + " evc " + antenna.evc());
        }
        if (t == 720)
            hold(level, new BlockPos(120, Y + 1, RED + 3), false);
        controlled(level);
        if (t == 70)
            hold(level, new BlockPos(220, Y + 1, AUTO + 3), true);
        if (t == 90) {
            var box = (CabinetBlockEntity) level.getBlockEntity(autoCabinet);
            adopted = box.signals() + " " + box.machines();
            adoptedRight = box.signals().equals(List.of(new BlockPos(60, Y + 1, AUTO + 3))) && box.machines().equals(List.of(autoMachine));
        }
        if (t == 300) {
            var seen = com.clau.catenary.interlocking.TrackPlan.cabinets(level, desk);
            deskSees = seen.stream().map(c -> c.getBlockPos().toShortString()).toList().toString();
            deskRight = seen.size() == 1 && seen.getFirst().getBlockPos().equals(autoCabinet);
        }
        if (t == 320)
            plan(level);
        if (t >= 120 && t <= 900)
            berths(level);
        if (t == 950)
            hold(level, new BlockPos(200, Y + 1, BLOCK + 3), false);
        if (t > 110 && t % 5 == 0) {
            for (Run run : runs)
                watch(level, run);
            Run a = run("fusion-recta"), b = run("fusion-ramal");
            if (a.pos != null && b.pos != null && Math.max(a.x(), b.x()) > 74 && Math.min(a.x(), b.x()) < 160)
                mergeGap = Math.min(mergeGap, a.pos.distanceTo(b.pos));
        }
        // The signal goes to stop just in front of the train, too late for it to stop: it has to be tripped.
        Vec3 overrun = runs.size() > 8 && run("rebase").train != null ? SidingDemo.at(level, run("rebase").train) : null;
        if (overrunAt < 0 && overrun != null && overrun.x + 2 >= 113) {
            overrunAt = t;
            hold(level, new BlockPos(120, Y + 1, OVERRUN + 3), true);
        }
        if (overrunAt > 0 && t == overrunAt + 200)
            hold(level, new BlockPos(120, Y + 1, OVERRUN + 3), false);
        if (t > 110 && t % 10 == 0 && t < 900 && !runs.isEmpty())
            System.out.printf("PRUEBAS fine t=%d limite %.1f km/h braking %s%n", t, run("limite").kmh, run("limite").braking);
        if (t > 110 && t % 100 == 0)
            for (Run run : runs)
                System.out.printf("PRUEBAS t=%d %s x %.1f z %.1f %.1f km/h EVC %s%n", t, run.name, run.x(), run.pos == null ? Double.NaN : run.pos.z, run.kmh, run.mode);
        if (t == REPORT) {
            judge(level);
            finish();
        }
    }

    // --- Building ---

    private static Vec3 mid(int x, int z) {
        return new Vec3(x + 0.5, Y, z + 0.5);
    }

    private static void build(ServerLevel level, ServerPlayer player) {
        var line = new CurveLine(level, player);
        line.trackId = CurveLine.RAILWAY;
        Vec3 east = new Vec3(1, 0, 0);
        for (int z : LANES)
            line.track(new BlockPos(-20, Y, z), 1, 0, END + 21, TrackShape.XO);
        line.track(new BlockPos(112, Y, SWITCH + 8), 1, 0, END - 111, TrackShape.XO);
        var branch = new ArrayList<>(line.curve(new BlockPos(80, Y, SWITCH), east, new BlockPos(112, Y, SWITCH + 8), east, false));
        for (int z : LANES) {
            var arms = line.hang(CurveLine.straight(mid(-20, z), mid(END, z)), 20, false, 6, null);
            if (z == SWITCH)
                switchArms = arms;
            if (z == CONTROLLED)
                controlledArms = arms;
            if (z == AUTO)
                autoArms = arms;
            BlockPos source = new BlockPos(-16, Y, z + 6), bond = new BlockPos(-14, Y, z + 2);
            level.setBlockAndUpdate(source, ModdedBlocks.CREATIVE_VOLTAGE_SOURCE.getDefaultState());
            ((CreativeSourceBlockEntity) level.getBlockEntity(source)).setValue(150);
            level.setBlockAndUpdate(bond, PowerGridCatenary.RAIL_BOND.get().defaultBlockState());
            SidingDemo.wire(level, source, 0, arms.getFirst(), 0, ModdedItems.WIRE.get());
            SidingDemo.wire(level, source, 1, bond, 0, ModdedItems.WIRE.get());
        }
        branch.addAll(CurveLine.straight(mid(112, SWITCH + 8), mid(END, SWITCH + 8)));
        line.hang(branch, 14, true, 6, switchArms.get(5));

        // Two forks worked by interlocking cabinets, one by hand and one on its own: the branch leaves at x 80.
        for (int lane : new int[]{CONTROLLED, AUTO}) {
            line.track(new BlockPos(112, Y, lane + 8), 1, 0, END - 111, TrackShape.XO);
            var side = new ArrayList<>(line.curve(new BlockPos(80, Y, lane), east, new BlockPos(112, Y, lane + 8), east, false));
            side.addAll(CurveLine.straight(mid(112, lane + 8), mid(END, lane + 8)));
            line.hang(side, 14, true, 6, (lane == AUTO ? autoArms : controlledArms).get(5));
        }

        // The merge: a second track north of the lane that joins it at x 112, under its own wire from its own supply.
        line.track(new BlockPos(-20, Y, BRANCH), 1, 0, 101, TrackShape.XO);
        var joining = new ArrayList<>(CurveLine.straight(mid(-20, BRANCH), mid(80, BRANCH)));
        joining.addAll(line.curve(new BlockPos(80, Y, BRANCH), east, new BlockPos(112, Y, MERGE), east, false));
        var joiningArms = line.hang(joining, 14, true, 6, null);
        BlockPos source = new BlockPos(-16, Y, BRANCH + 6), bond = new BlockPos(-14, Y, BRANCH + 2);
        level.setBlockAndUpdate(source, ModdedBlocks.CREATIVE_VOLTAGE_SOURCE.getDefaultState());
        ((CreativeSourceBlockEntity) level.getBlockEntity(source)).setValue(150);
        level.setBlockAndUpdate(bond, PowerGridCatenary.RAIL_BOND.get().defaultBlockState());
        SidingDemo.wire(level, source, 0, joiningArms.getFirst(), 0, ModdedItems.WIRE.get());
        SidingDemo.wire(level, source, 1, bond, 0, ModdedItems.WIRE.get());
        System.out.println("PRUEBAS catenary: worst offset " + line.worstOffset);
    }

    private static BlockState facingWest(Block block) {
        return block.defaultBlockState().setValue(HorizontalElectricBlock.HORIZONTAL_FACING, Direction.WEST);
    }

    /** A fixed balise beside the line, for trains going east. */
    private static void fixed(ServerLevel level, int x, int lane, String message, int speed) {
        BlockPos pos = new BlockPos(x, Y, lane + 3);
        level.setBlockAndUpdate(pos, facingWest(PowerGridCatenary.FIXED_BALISE.get()));
        balises.add(new BlockPos[]{pos, new BlockPos(0, Y, lane)});
        pendingEdits.add(() -> {
            SidingDemo.edit(level, pos, tag -> {
                tag.putString("Message", message);
                tag.putInt("Speed", speed);
            });
        });
    }

    private static final List<Runnable> pendingEdits = new ArrayList<>();

    /** A light signal with its LEU and the switchable balise before it, as a player wires them. */
    private static void signal(ServerLevel level, int x, int baliseX, int lane) {
        BlockPos pos = new BlockPos(x, Y + 1, lane + 3), balise = new BlockPos(baliseX, Y, lane + 3), leu = new BlockPos(baliseX, Y, lane + 4);
        SidingDemo.girder(level, pos, 1);
        level.setBlockAndUpdate(pos, facingWest(PowerGridCatenary.LINE_SIGNAL.get()));
        level.setBlockAndUpdate(balise, facingWest(PowerGridCatenary.SWITCHABLE_BALISE.get()));
        level.setBlockAndUpdate(leu, facingWest(PowerGridCatenary.LEU.get()));
        BlockPos supply = SidingDemo.source(level, new BlockPos(x - 3, Y, lane + 6));
        SidingDemo.power(level, supply, pos);
        SidingDemo.power(level, supply, leu);
        SidingDemo.wire(level, pos, 3, leu, 2, PowerGridCatenary.CONTROL_CABLE.get());
        SidingDemo.wire(level, leu, 2, balise, 0, PowerGridCatenary.CONTROL_CABLE.get());
        signals.add(new BlockPos[]{pos, balise});
    }

    /** Holds a signal at stop with a redstone block beside it, or lets it go. */
    private static void hold(ServerLevel level, BlockPos signal, boolean held) {
        level.setBlockAndUpdate(signal.west(), held ? Blocks.REDSTONE_BLOCK.defaultBlockState() : Blocks.AIR.defaultBlockState());
        System.out.println("PRUEBAS t=" + t + " signal " + signal + (held ? " held" : " let go"));
    }

    private static void lineside(ServerLevel level) {
        for (int lane : new int[]{LIMIT, RED, BLOCK, SWITCH, TRIP, GREEN, OVERRUN, MERGE, BRANCH})
            fixed(level, 8, lane, "ETCS_START", 0);
        // Both ways into the merge, and one further on that splits the line after it.
        signal(level, 70, 50, MERGE);
        signal(level, 70, 50, BRANCH);
        signal(level, 220, 200, MERGE);

        // The controlled signal before the fork, the switch, the cabinet, and a signal at the end of each way.
        fixed(level, 8, CONTROLLED, "ETCS_START", 0);
        signal(level, 60, 40, CONTROLLED);
        signal(level, 220, 200, CONTROLLED);
        signal(level, 220, 200, SIDE);
        controlledMachine = new BlockPos(76, Y, CONTROLLED + 3);
        level.setBlockAndUpdate(controlledMachine, facingWest(PowerGridCatenary.POINT_MACHINE.get()));
        cabinet = new BlockPos(64, Y, CONTROLLED + 5);
        level.setBlockAndUpdate(cabinet, facingWest(PowerGridCatenary.CABINET.get()));
        BlockPos boxSupply = SidingDemo.source(level, new BlockPos(68, Y, CONTROLLED + 7));
        SidingDemo.power(level, boxSupply, controlledMachine);
        SidingDemo.power(level, boxSupply, cabinet);
        // Its signal is the one joined to it by cable, yellow terminal to yellow terminal.
        SidingDemo.wire(level, new BlockPos(60, Y + 1, CONTROLLED + 3), 4, cabinet, 2, PowerGridCatenary.CONTROL_CABLE.get());
        // The same with a cabinet that finds its signals and its switch, and works on its own, and a control desk.
        fixed(level, 8, AUTO, "ETCS_START", 0);
        fixed(level, 158, AUTO, "ETCS_START", 0);
        signal(level, 60, 40, AUTO);
        // A signal on each way after the fork: without them the two ways are one block, and a train on one closes both.
        signal(level, 130, 116, AUTO);
        signal(level, 130, 116, AUTO_SIDE);
        signal(level, 220, 200, AUTO);
        signal(level, 220, 200, AUTO_SIDE);
        autoMachine = new BlockPos(76, Y, AUTO + 3);
        level.setBlockAndUpdate(autoMachine, facingWest(PowerGridCatenary.POINT_MACHINE.get()));
        autoCabinet = new BlockPos(64, Y, AUTO + 5);
        level.setBlockAndUpdate(autoCabinet, facingWest(PowerGridCatenary.CABINET.get()));
        desk = new BlockPos(72, Y, AUTO + 5);
        level.setBlockAndUpdate(desk, facingWest(PowerGridCatenary.CONTROL_DESK.get()));
        BlockPos autoSupply = SidingDemo.source(level, new BlockPos(68, Y, AUTO + 7));
        for (BlockPos load : new BlockPos[]{autoMachine, autoCabinet, desk})
            SidingDemo.power(level, autoSupply, load);
        SidingDemo.wire(level, new BlockPos(60, Y + 1, AUTO + 3), 4, autoCabinet, 2, PowerGridCatenary.CONTROL_CABLE.get());
        // And the desk shows the managers joined to it, grey terminal to grey terminal.
        SidingDemo.wire(level, desk, 2, autoCabinet, 3, PowerGridCatenary.CONTROL_CABLE.get());
        // And a radio antenna of that manager: it hears the trains of this lane from the start up to x 190 or so.
        BlockPos antenna = new BlockPos(62, Y, AUTO + 7);
        // It is three blocks wide, along the track.
        level.setBlockAndUpdate(antenna, PowerGridCatenary.TRACK_ANTENNA.get().defaultBlockState());
        SidingDemo.power(level, autoSupply, antenna);
        SidingDemo.wire(level, antenna, 2, autoCabinet, 2, PowerGridCatenary.CONTROL_CABLE.get());
        fixed(level, 68, BLOCK, "ETCS_START", 0);
        fixed(level, 70, LIMIT, "SPEED", 1);
        signal(level, 120, 100, RED);
        signal(level, 100, 80, BLOCK);
        signal(level, 200, 180, BLOCK);
        signal(level, 120, 100, GREEN);
        signal(level, 120, 100, OVERRUN);
        // A switchable balise with nothing wired to it says what it says without a LEU: stop.
        BlockPos lone = new BlockPos(60, Y, TRIP + 3);
        level.setBlockAndUpdate(lone, facingWest(PowerGridCatenary.SWITCHABLE_BALISE.get()));
        balises.add(new BlockPos[]{lone, null});

        machine = new BlockPos(76, Y, SWITCH + 3);
        level.setBlockAndUpdate(machine, facingWest(PowerGridCatenary.POINT_MACHINE.get()));
        BlockPos route = new BlockPos(72, Y + 2, SWITCH + 3);
        SidingDemo.girder(level, route, 1);
        level.setBlockAndUpdate(route, facingWest(PowerGridCatenary.ROUTE_INDICATOR.get()));
        sign = new BlockPos(40, Y + 2, SWITCH + 3);
        SidingDemo.girder(level, sign, 1);
        level.setBlockAndUpdate(sign, facingWest(PowerGridCatenary.DYNAMIC_SPEED_SIGN.get()));
        BlockPos signBalise = new BlockPos(40, Y, SWITCH + 3);
        level.setBlockAndUpdate(signBalise, facingWest(PowerGridCatenary.FIXED_BALISE.get()));
        balises.add(new BlockPos[]{signBalise, null});
        BlockPos supply = SidingDemo.source(level, new BlockPos(60, Y, SWITCH + 6));
        for (BlockPos load : new BlockPos[]{machine, route, sign})
            SidingDemo.power(level, supply, load);
        linkLater = () -> {
            var points = level.getBlockEntity(machine);
            ((Linkable) level.getBlockEntity(route)).link(machine, points);
            ((Linkable) level.getBlockEntity(sign)).link(machine, points);
            ((Linkable) level.getBlockEntity(signBalise)).link(sign, level.getBlockEntity(sign));
        };
    }

    private static Runnable linkLater;
    private static int overrunAt = -1;

    private static int laneOf(BlockPos pos) {
        int best = 0;
        for (int lane : TRACKS)
            if (Math.abs(pos.getZ() - lane) < Math.abs(pos.getZ() - best))
                best = lane;
        return best;
    }

    private static void aim(ServerLevel level) {
        for (BlockPos[] b : balises)
            SidingDemo.aim(level, b[0], laneOf(b[0]), true);
        for (BlockPos[] s : signals) {
            SidingDemo.aim(level, s[0], laneOf(s[0]), true);
            SidingDemo.aim(level, s[1], laneOf(s[1]), true);
        }
        SidingDemo.aim(level, machine, SWITCH, true);
        SidingDemo.aim(level, controlledMachine, CONTROLLED, true);
        SidingDemo.aim(level, autoMachine, AUTO, true);
        pendingEdits.forEach(Runnable::run);
        SidingDemo.edit(level, sign, tag -> {
            tag.putInt("High", 7);
            tag.putInt("Low", 3);
        });
    }

    /**
     * Turns round every balise that looks against the trains going east, by what it says it looks at, and the signal it
     * tells of with it: both are aimed at the same piece of track.
     */
    private static void orient(ServerLevel level) {
        for (BlockPos[] b : balises)
            if (SidingDemo.lookingWrong(level, b[0], true))
                SidingDemo.turn(level, b[0]);
        for (BlockPos[] s : signals)
            if (SidingDemo.lookingWrong(level, s[1], true)) {
                SidingDemo.turn(level, s[1]);
                SidingDemo.turn(level, s[0]);
            }
    }

    private static void link(ServerLevel level) {
        linkLater.run();
    }

    private static Run train(ServerLevel level, String name, int lane, int x) {
        Block paint = switch (lane) {
            case TRACTION -> Blocks.WHITE_CONCRETE;
            case LIMIT -> Blocks.YELLOW_CONCRETE;
            case RED -> Blocks.RED_CONCRETE;
            case BLOCK -> x > 0 ? Blocks.BLUE_CONCRETE : Blocks.LIGHT_BLUE_CONCRETE;
            case SWITCH -> Blocks.LIME_CONCRETE;
            case TRIP -> Blocks.ORANGE_CONCRETE;
            case MERGE -> Blocks.PURPLE_CONCRETE;
            case BRANCH -> Blocks.MAGENTA_CONCRETE;
            case CONTROLLED -> Blocks.CYAN_CONCRETE;
            default -> Blocks.GREEN_CONCRETE;
        };
        SidingDemo.build(level, new BlockPos(x, Y, lane), paint.defaultBlockState());
        return new Run(name, lane, x);
    }

    // --- Watching ---

    private static void watch(ServerLevel level, Run run) {
        if (run.train == null)
            return;
        Vec3 now = SidingDemo.at(level, run.train);
        if (now == null)
            return;
        run.last = run.pos;
        run.pos = now;
        if (run.last != null)
            run.kmh = now.subtract(run.last).horizontalDistance() * 4 * 3.6;
        if (now.x < END - 10)
            run.derailed |= run.train.isDerailed();
        run.maxKmh = Math.max(run.maxKmh, run.kmh);
        run.maxZ = Math.max(run.maxZ, now.z);
        run.maxX = Math.max(run.maxX, now.x);
        if (now.x < 60)
            run.maxBefore60 = Math.max(run.maxBefore60, run.kmh);
        if (now.x > 130 && now.x < END - 10)
            run.maxAfter130 = Math.max(run.maxAfter130, run.kmh);
        if (now.x > 150 && now.x < END - 10)
            run.minAfter150 = Math.min(run.minAfter150, run.kmh);
        if (now.x > 60 && now.x < 200)
            run.minBetween = Math.min(run.minBetween, run.kmh);
        var evc = SidingDemo.evc(level, run.train);
        if (evc == null)
            return;
        run.mode = evc.mode();
        run.fs |= run.mode == EvcBlockEntity.Mode.FS;
        boolean wasTripped = run.tripped;
        run.tripped |= evc.tripped();
        if (wasTripped && !evc.tripped() && run.kmh > 3)
            run.movedAfterTrip = true;
        if (run.tripped && run.kmh > 3 && run.stoppedOnce)
            run.movedAfterTrip = true;
        run.braked |= evc.braking();
        run.braking = evc.braking();
        // A stop is two seconds standing still; the first one counts.
        run.stillFor = run.kmh < 0.5 && t > 200 ? run.stillFor + 5 : 0;
        if (run.stillFor == 40 && !run.stoppedOnce) {
            run.stoppedOnce = true;
            run.stoppedAt = t;
            run.stopX = now.x;
        }
        var shown = evc.shown();
        run.sawStop |= shown.signal() == com.clau.catenary.signal.Aspect.STOP.ordinal();
        run.sawRight |= shown.route() == Route.RIGHT.ordinal();
        if (now.x > 45 && run.lane == SWITCH)
            run.limitAfter45 = evc.lineLimit();
    }

    private static Run run(String name) {
        return runs.stream().filter(r -> r.name.equals(name)).findFirst().orElseThrow();
    }

    private static boolean planRight;
    private static String planSays = "no se miró";

    /** The diagram of the desk: it has tracks, signals and trains, every line of it is whole, and each train is on a track. */
    private static void plan(ServerLevel level) {
        var plan = com.clau.catenary.interlocking.TrackPlan.of(level, desk, true);
        var tracks = plan.getList("Tracks", net.minecraft.nbt.Tag.TAG_COMPOUND);
        var trains = plan.getList("Trains", net.minecraft.nbt.Tag.TAG_COMPOUND);
        int broken = 0, off = 0;
        for (var track : tracks) {
            int[] path = ((net.minecraft.nbt.CompoundTag) track).getIntArray("Path");
            if (path.length < 4 || path.length % 2 != 0)
                broken++;
        }
        for (var train : trains) {
            int[] at = ((net.minecraft.nbt.CompoundTag) train).getIntArray("At");
            double least = Double.MAX_VALUE;
            for (var track : tracks) {
                int[] path = ((net.minecraft.nbt.CompoundTag) track).getIntArray("Path");
                for (int i = 0; i + 3 < path.length; i += 2) {
                    if (path[i] == com.clau.catenary.interlocking.TrackPlan.BREAK || path[i + 2] == com.clau.catenary.interlocking.TrackPlan.BREAK)
                        continue;
                    double dx = path[i + 2] - path[i], dy = path[i + 3] - path[i + 1], length = dx * dx + dy * dy;
                    double along = length < 1e-9 ? 0 : Math.clamp(((at[0] - path[i]) * dx + (at[1] - path[i + 1]) * dy) / length, 0, 1);
                    least = Math.min(least, Math.hypot(at[0] - path[i] - dx * along, at[1] - path[i + 1] - dy * along));
                }
            }
            // A cell is told in 64 parts.
            if (least > 4)
                off++;
        }
        int signals = plan.getList("Signals", net.minecraft.nbt.Tag.TAG_COMPOUND).size();
        planRight = !tracks.isEmpty() && signals > 0 && !trains.isEmpty() && broken == 0 && off == 0;
        planSays = tracks.size() + " tramos, " + signals + " señales, " + trains.size() + " trenes, " + broken + " tramos rotos, " + off + " trenes fuera de la vía";
    }

    /** Of each train on the diagram of the desk: where it was last shown, how often that changed, and how long and how far it ran. */
    private static final java.util.Map<Integer, double[]> SHOWN = new java.util.HashMap<>();

    /**
     * Of the radio, in ticks: a train was heard and the diagram had its speed; it was heard and the diagram had none; it
     * was out of reach and the diagram had none; it was long out of reach and the diagram still had one; and the speed
     * on the diagram was not the one of the train.
     */
    private static int radioSeen, radioMissing, radioSilent, radioGhost, radioWrong;
    private static final java.util.Map<Integer, Integer> unheardFor = new java.util.HashMap<>();
    private static String radioSays = "";

    /**
     * The panel shows which section a train is in: it stands still while the train runs along it, and steps on with it.
     * How fast the train goes it shows only while an antenna of its manager hears the radio of the train.
     */
    private static void berths(ServerLevel level) {
        var plan = com.clau.catenary.interlocking.TrackPlan.of(level, desk, false);
        java.util.Map<Integer, Run> byId = new java.util.HashMap<>();
        for (Run run : runs) {
            var evc = run.train == null ? null : SidingDemo.evc(level, run.train);
            var id = evc == null ? null : com.clau.catenary.interlocking.TrackPlan.trainAt(level, evc.getBlockPos());
            if (id != null)
                byId.put(id.hashCode(), run);
        }
        for (var each : plan.getList("Trains", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
            var train = (net.minecraft.nbt.CompoundTag) each;
            int[] at = train.getIntArray("At");
            Run run = byId.get(train.getInt("Id"));
            if (run == null)
                continue;
            var evc = SidingDemo.evc(level, run.train);
            double speed = Math.abs(run.train.speed());
            boolean heard = evc.heardBy() > 0, told = train.contains("Radio");
            int unheard = heard ? 0 : unheardFor.merge(train.getInt("Id"), 1, Integer::sum);
            if (heard)
                unheardFor.remove(train.getInt("Id"));
            if (heard && told)
                radioSeen++;
            else if (heard)
                radioMissing++;
            else if (!told)
                radioSilent++;
            else if (unheard > 2 * com.clau.catenary.radio.Radio.FRESH)
                radioGhost++;
            if (told && Math.abs(train.getCompound("Radio").getDouble("Speed") - evc.speed()) > 8) {
                radioWrong++;
                radioSays = run.name + ": el plano dice " + fmt(train.getCompound("Radio").getDouble("Speed")) + " km/h y el EVC " + fmt(evc.speed());
            }
            if (train.contains("Speed") || !told && train.contains("Distance"))
                radioWrong += 1000;
            double[] was = SHOWN.computeIfAbsent(train.getInt("Id"), id -> new double[]{at[0], at[1], 0, 0, 0});
            if (was[0] != at[0] || was[1] != at[1])
                was[2]++;
            was[0] = at[0];
            was[1] = at[1];
            if (speed > 0.01)
                was[3]++;
            was[4] += speed;
        }
    }

    private static void check(String test, boolean ok, String detail) {
        report.add("PRUEBA " + test + (ok ? " OK" : " FALLO") + ": " + detail);
    }

    private static String fmt(double v) {
        return String.format("%.1f", v);
    }

    private static void judge(ServerLevel level) {
        Run r = run("traccion");
        check("traccion (motor, pantógrafo y catenaria)", r.maxKmh > 15 && r.x() > 60 && !r.derailed,
                "máx " + fmt(r.maxKmh) + " km/h, llegó a x " + fmt(r.x()) + (r.derailed ? ", descarriló" : ""));

        r = run("limite");
        check("limite (inicio de ETCS y baliza de 20 km/h)", r.fs && r.maxBefore60 > 25 && r.maxAfter130 <= 22 && r.maxX > 200,
                "modo FS " + r.fs + ", máx antes " + fmt(r.maxBefore60) + " km/h, máx después " + fmt(r.maxAfter130) + " km/h");
        check("límite sin tirones (va a velocidad constante, sin frenazos)", r.minAfter150 > 18 && !r.braked,
                "entre " + fmt(r.minAfter150) + " y " + fmt(r.maxAfter130) + " km/h, usó el freno de mano " + r.braked);

        r = run("rojo");
        check("rojo (para ante el semáforo en rojo con el motor en marcha)", r.fs && r.stoppedOnce && r.stopX < 117 && r.stopX > 90 && r.sawStop,
                "paró en x " + fmt(r.stopX) + " (semáforo en x 120), vio el rojo " + r.sawStop);
        check("rojo liberado (sigue y no se dispara al ponerse rojo tras él)", r.x() > 140 && !r.tripped,
                "llegó a x " + fmt(r.x()) + ", disparado " + r.tripped + ", modo " + r.mode);

        Run lead = run("canton-delante"), follow = run("canton-detras");
        check("canton (el de detrás para ante el cantón ocupado)", follow.stopX < 97 && follow.stopX > 70 && lead.stopX < 197 && lead.stopX > 170 && !follow.tripped && !lead.tripped,
                "delante paró en x " + fmt(lead.stopX) + " (semáforo en 200), detrás en x " + fmt(follow.stopX) + " (semáforo en 100)");
        check("canton liberado (los dos siguen)", follow.x() > 120 && lead.x() > 220,
                "delante en x " + fmt(lead.x()) + ", detrás en x " + fmt(follow.x()));

        r = run("aguja");
        var sign = (DynamicSpeedSignBlockEntity) level.getBlockEntity(FunctionalSuite.sign);
        check("aguja (la redstone la cambia y el tren va por el desvío)", before != after && after == Route.RIGHT && r.maxZ > SWITCH + 5,
                "ruta sin redstone " + before + ", con redstone " + after + ", el tren llegó a z " + fmt(r.maxZ - SWITCH) + " del eje");
        check("señal dinámica (20 km/h hacia el desvío, y el tren lo toma)", sign.forTrains() == 20 && r.limitAfter45 == 20,
                "la señal da " + sign.forTrains() + " km/h, el EVC lleva " + r.limitAfter45);
        check("aguja en la DMI (el EVC ve la ruta antes de llegar)", r.sawRight, "vio RIGHT " + r.sawRight);

        r = run("disparo");
        check("baliza de parada (sin LEU dice parada: el tren para antes de ella)", r.stoppedOnce && r.stopX < 58 && r.stopX > 40 && r.x() < 60 && !r.tripped,
                "paró en x " + fmt(r.stopX) + " (baliza en x 60), disparado " + r.tripped);

        r = run("rebase");
        check("rojo tardío (rojo de golpe con el tren a 7 m: o para antes o se dispara)", r.tripped || r.stoppedOnce && r.stopX + 4.5 < 122,
                "disparado " + r.tripped + ", paró en x " + fmt(r.stopX) + " (morro en x " + fmt(r.stopX + 4.5) + ", semáforo en x 120)");
        check("rojo tardío liberado (sigue)", r.x() > 140, "llegó a x " + fmt(r.x()));

        Run straight = run("fusion-recta"), joining = run("fusion-ramal");
        Run first = straight.maxX >= joining.maxX ? straight : joining, second = first == straight ? joining : straight;
        boolean kept = !Double.isNaN(second.stopX) && second.stopX < 67 && second.stopX > 40;
        check("fusión (dos trenes a la vez: uno pasa y el otro espera ante su semáforo)", kept && !straight.derailed && !joining.derailed && mergeGap > 9,
                "pasó " + first.name + ", " + second.name + " paró en x " + fmt(second.stopX) + " (semáforo en 70), menor distancia entre ellos en la fusión "
                        + fmt(mergeGap) + (straight.derailed || joining.derailed ? ", descarrilaron" : ""));
        check("fusión liberada (el que esperó sigue cuando el otro deja el cantón)", second.maxX > 130 && !straight.tripped && !joining.tripped,
                second.name + " llegó a x " + fmt(second.maxX) + ", disparados " + straight.tripped + " " + joining.tripped);

        r = run("itinerario");
        var points = (PointMachineBlockEntity) level.getBlockEntity(controlledMachine);
        check("armario (encuentra los dos itinerarios de la señal: recto y desviado)", routesFound == 2, "encontró " + routesFound);
        check("señal manejada (en rojo sin itinerario: el tren espera)", beforeRoute == com.clau.catenary.signal.Aspect.STOP
                        && r.stoppedOnce && r.stopX < 57 && r.stopX > 35 && !r.tripped,
                "aspecto " + beforeRoute + ", paró en x " + fmt(r.stopX) + " (señal en 60)");
        check("itinerario (la aguja obedece al armario contra la redstone, y el tren va recto)", heldAt == Route.Setting.NORMAL && r.maxZ < CONTROLLED + 2 && r.maxX > 230,
                "aguja " + heldAt + ", el tren llegó a x " + fmt(r.maxX) + ", z " + fmt(r.maxZ - CONTROLLED) + " del eje");
        check("itinerario liberado (pasado el tren, la aguja vuelve a lo que pide la redstone)", routeAtEnd == CabinetBlockEntity.State.IDLE && points.position() == Route.Setting.REVERSE,
                "itinerario " + routeAtEnd + ", aguja " + points.position());

        r = run("auto-detras");
        check("gestor de señales (tiene la señal unida por cable y la aguja de su camino, y no las del vecino)", adoptedRight, "tiene " + adopted);
        check("automático (la vía recta está ocupada: manda al tren por el desvío, sin que nadie se lo pida)", r.maxZ > AUTO + 6 && r.maxX > 130 && !r.tripped && !r.derailed,
                "llegó a x " + fmt(r.maxX) + ", z " + fmt(r.maxZ - AUTO) + " del eje, el de delante parado en x " + fmt(run("auto-delante").x()));
        check("puesto de mando (ve el gestor unido a él por cable y no los otros)", deskRight, "ve " + deskSees);
        check("plano (el puesto de mando dibuja sus vías, señales y trenes, y cada tren está sobre una vía)", planRight, planSays);
        // A train that ran all the while would have been shown at another place every tick, were it drawn where it is.
        double[] most = SHOWN.values().stream().max(java.util.Comparator.comparingDouble(was -> was[4])).orElse(new double[5]);
        boolean still = SHOWN.values().stream().allMatch(was -> was[2] <= Math.max(3, was[3] / 8));
        check("plano por cantones (el tren se queda quieto en su cantón y salta al siguiente, no se desliza)", !SHOWN.isEmpty() && most[4] > 30 && most[2] >= 1 && still,
                SHOWN.size() + " trenes; el que más anduvo hizo " + fmt(most[4]) + " bloques en " + (int) most[3] + " ticks y cambió de sitio " + (int) most[2] + " veces");
        check("radio (el plano solo sabe la velocidad de un tren mientras una antena de vía de su gestor lo oye)",
                radioSeen > 40 && radioSilent > 40 && radioMissing < 30 && radioGhost == 0 && radioWrong == 0,
                "con radio y velocidad " + radioSeen + " ticks, sin cobertura y sin velocidad " + radioSilent + ", oído sin velocidad " + radioMissing
                        + ", velocidad sin cobertura " + radioGhost + ", velocidad equivocada " + radioWrong + (radioSays.isEmpty() ? "" : " (" + radioSays + ")"));

        r = run("verde");
        check("verde (pasa el semáforo en verde sin pararse)", r.fs && !r.tripped && r.minBetween > 15 && r.x() > 200,
                "velocidad mínima entre x 60 y 200: " + fmt(r.minBetween) + " km/h, disparado " + r.tripped + ", llegó a x " + fmt(r.x()));
    }

    private static double mergeGap = Double.MAX_VALUE;
    private static BlockPos cabinet, controlledMachine, autoCabinet, autoMachine, desk;
    private static String adopted, deskSees;
    private static boolean adoptedRight, deskRight;
    private static int routesFound = -1, straightRoute = -1;
    private static com.clau.catenary.signal.Aspect beforeRoute;
    private static Route.Setting heldAt;
    private static CabinetBlockEntity.State routeAtEnd;

    /**
     * The controlled signal: redstone asks the switch for the branch from the start, the cabinet is asked for the
     * straight route once the train waits, and has to set the switch against the redstone, and give it back after.
     */
    private static void controlled(ServerLevel level) {
        if (cabinet == null)
            return;
        var box = (CabinetBlockEntity) level.getBlockEntity(cabinet);
        var points = (PointMachineBlockEntity) level.getBlockEntity(controlledMachine);
        if (box == null || points == null)
            return;
        if (t == 70)
            level.setBlockAndUpdate(controlledMachine.south(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        // By hand, once it has taken its signal.
        if (t >= 60 && t <= 200)
            box.automatic(false);
        if (t == 200) {
            routesFound = box.plans().size();
            for (int i = 0; i < box.plans().size(); i++)
                if (box.plans().get(i).needs().stream().anyMatch(n -> n.setting() == Route.Setting.NORMAL))
                    straightRoute = i;
            box.plans().forEach(p -> System.out.println("PRUEBAS route " + p));
        }
        if (t == 480)
            beforeRoute = ((com.clau.catenary.signal.LineSignalBlockEntity) level.getBlockEntity(new BlockPos(60, Y + 1, CONTROLLED + 3))).aspect();
        if (t == 500 && straightRoute >= 0)
            box.toggle(straightRoute);
        if (t == 620)
            heldAt = points.position();
        if (t % 50 == 0 && t > 450 && t < 1000)
            System.out.println("PRUEBAS t=" + t + " route " + box.state(straightRoute) + " switch " + points.position() + " locked " + points.locked());
        if (t == REPORT - 1)
            routeAtEnd = box.state(straightRoute);
    }

    private static void finish() {
        done = true;
        long ok = report.stream().filter(s -> s.contains(" OK:")).count();
        report.add(ok + " de " + report.size() + " pruebas bien");
        report.forEach(System.out::println);
        try {
            Files.write(Path.of("pruebas.txt"), report);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
