package com.clau.catenary.test;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.interlocking.CabinetBlock;
import com.clau.catenary.interlocking.CabinetBlockEntity;
import com.clau.catenary.interlocking.Interlocking;
import com.clau.catenary.interlocking.Interlockings;
import com.clau.catenary.interlocking.Junction;
import com.clau.catenary.interlocking.Marks;
import com.clau.catenary.interlocking.PointMachineBlockEntity;
import com.clau.catenary.interlocking.Route;
import com.clau.catenary.interlocking.Survey;
import com.clau.catenary.interlocking.TrackPlan;
import com.clau.catenary.radio.TrackAntennaBlock;
import com.clau.catenary.radio.TrackAntennaBlockEntity;
import com.clau.catenary.signal.Aspect;
import com.clau.catenary.signal.LineSignalBlock;
import com.clau.catenary.signal.LineSignalBlockEntity;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.Create;
import com.simibubi.create.content.trains.entity.Carriage;
import com.simibubi.create.content.trains.entity.CarriageBogey;
import com.simibubi.create.content.trains.entity.Train;
import com.simibubi.create.content.trains.entity.TravellingPoint;
import com.simibubi.create.content.trains.graph.EdgePointType;
import com.simibubi.create.content.trains.graph.TrackGraph;
import com.simibubi.create.content.trains.graph.TrackNode;
import com.simibubi.create.content.trains.station.GlobalStation;
import com.simibubi.create.content.trains.track.TrackShape;
import net.createmod.catnip.data.Couple;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.patryk3211.powergrid.collections.ModdedBlocks;
import org.patryk3211.powergrid.collections.ModdedItems;
import org.patryk3211.powergrid.electricity.creative.CreativeSourceBlockEntity;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;
import org.patryk3211.powergrid.electricity.wire.HangingWireEntity;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * A railway that is run from far away, with nobody at it. A signal manager and its desk stand at a base whose chunks
 * are loaded; a station 100 blocks off, with a signal, a switch and a second signal on the branch, is joined to it by
 * antennas, and then its chunks are put away. A train of Create that is only on the track graph, as a train is where
 * no chunk is loaded, comes to the first signal.
 */
@GameTestHolder(PowerGridCatenary.ID)
@PrefixGameTestTemplate(false)
public class UnloadedTests {
    /** Far from where the tests are laid out, so that nothing of another test is near: the station, and the base north of it. */
    private static final int FAR = -3000, BASE = FAR - 100;

    private static BlockPos station(int x, int y, int z) {
        return new BlockPos(x, y, z + FAR);
    }

    private static BlockPos base(int x, int y, int z) {
        return new BlockPos(x, y, z + BASE);
    }

    private static BlockPos source(GameTestHelper t, BlockPos pos) {
        t.setBlock(pos, ModdedBlocks.CREATIVE_VOLTAGE_SOURCE.get());
        ((CreativeSourceBlockEntity) t.getBlockEntity(pos)).setValue(120);
        return pos;
    }

    private static void power(GameTestHelper t, BlockPos source, BlockPos load) {
        for (int i = 0; i < 2; i++)
            t.getLevel().addFreshEntity(HangingWireEntity.create(t.getLevel(), new BlockWireEndpoint(t.absolutePos(source), i),
                    new BlockWireEndpoint(t.absolutePos(load), i), new ItemStack(ModdedItems.WIRE.get(), 8), null));
    }

    private static void cable(GameTestHelper t, BlockPos a, int ta, BlockPos b, int tb) {
        t.getLevel().addFreshEntity(HangingWireEntity.create(t.getLevel(), new BlockWireEndpoint(t.absolutePos(a), ta),
                new BlockWireEndpoint(t.absolutePos(b), tb), new ItemStack(PowerGridCatenary.CONTROL_CABLE.get(), 8), null));
    }

    /** Points a block at its track. @param onwards whether it is for the trains that run towards greater x or z */
    private static void aim(GameTestHelper t, BlockPos pos, BlockPos track, boolean onwards) {
        BlockEntity be = t.getBlockEntity(pos);
        CompoundTag tag = be.saveWithoutMetadata(t.getLevel().registryAccess());
        tag.put("TargetTrack", NbtUtils.writeBlockPos(track.subtract(pos)));
        tag.putBoolean("TargetDirection", !onwards);
        be.loadWithComponents(tag, t.getLevel().registryAccess());
        be.setChanged();
    }

    /** Keeps the chunks of a piece of ground loaded, or lets them go. */
    private static void keep(ServerLevel level, BlockPos from, BlockPos to, boolean loaded) {
        for (int x = from.getX() >> 4; x <= to.getX() >> 4; x++)
            for (int z = from.getZ() >> 4; z <= to.getZ() >> 4; z++) {
                level.setChunkForced(x, z, loaded);
                if (loaded)
                    level.getChunk(x, z);
            }
    }

    /** A train of Create with one bogie and no body, at the west end of the line that a signal stands on, looking east. */
    private static Train ghost(Marks.Signal by) {
        TrackGraph graph = by.graph();
        TrackNode a = by.from(), b = by.to();
        for (int i = 0; i < 64; i++) {
            TrackNode before = null;
            for (TrackNode other : graph.getConnectionsFrom(a).keySet())
                if (other != b)
                    before = other;
            if (before == null)
                break;
            b = a;
            a = before;
        }
        var edge = graph.getConnectionsFrom(a).get(b);
        TravellingPoint lead = new TravellingPoint(a, b, edge, 0.25, false), trail = new TravellingPoint(a, b, edge, 0.25, false);
        lead.travel(graph, 6, lead.steer(TravellingPoint.SteerDirection.NONE, new Vec3(0, 1, 0)));
        trail.travel(graph, 4, trail.steer(TravellingPoint.SteerDirection.NONE, new Vec3(0, 1, 0)));
        Carriage carriage = new Carriage(new CarriageBogey(AllBlocks.SMALL_BOGEY.get(), false, null, lead, trail), null, 0);
        // It has a driver, and nothing aboard: no body of it is in the world to be asked.
        carriage.presentConductors = Couple.create(true, true);
        carriage.storage.initialize();
        Train train = new Train(UUID.randomUUID(), null, graph, new ArrayList<>(List.of(carriage)), new ArrayList<>(), false, 0);
        train.name = Component.literal("Lejano");
        Create.RAILWAYS.addTrain(train);
        train.collectInitiallyOccupiedSignalBlocks();
        return train;
    }

    private static GlobalStation stationAt(ServerLevel level, BlockPos block) {
        for (TrackGraph graph : Create.RAILWAYS.trackNetworks.values())
            for (GlobalStation station : graph.getPoints(EdgePointType.STATION))
                if (block.equals(station.getBlockEntityPos()))
                    return station;
        return null;
    }

    /** Whether a train coming from the trunk of a fork can go on to the straight way, or to the branch. */
    private static boolean open(Junction junction, boolean straight) {
        var graph = junction.graph();
        var trunk = graph.getConnectionsFrom(junction.trunk()).get(junction.fork());
        var way = junction.normal().route() == Route.STRAIGHT == straight ? junction.normal() : junction.reverse();
        return trunk.canTravelTo(graph.getConnectionsFrom(junction.fork()).get(way.next()));
    }

    private static CompoundTag entry(CompoundTag plan, String list, String key, BlockPos pos) {
        for (Tag tag : plan.getList(list, Tag.TAG_COMPOUND))
            if (NbtUtils.readBlockPos((CompoundTag) tag, key).filter(pos::equals).isPresent())
                return (CompoundTag) tag;
        return null;
    }

    private static Vec3 front(Train train) {
        return train.carriages.getFirst().getLeadingPoint().getPosition(train.graph);
    }

    @GameTest(template = "line", timeoutTicks = 1300, batch = "unloaded")
    public static void farStation(GameTestHelper t) {
        ServerLevel level = t.getLevel();
        var player = t.makeMockPlayer(GameType.CREATIVE);
        // The base: a supply, an antenna, the signal manager and its desk.
        BlockPos supply = base(16, 1, 8), antennaA = base(20, 1, 10), manager = base(24, 1, 8), desk = base(27, 1, 8), deskSupply = base(29, 1, 10);
        // The station: the line runs east, with a branch to the south.
        BlockPos s1 = station(24, 1, 8), machine = station(26, 1, 8), s2 = station(47, 1, 30), stopEast = station(54, 1, 8), stopSouth = station(47, 1, 44);
        BlockPos supply1 = station(22, 1, 11), antennaB = station(22, 1, 15), supply2 = station(49, 1, 27), antennaC = station(51, 1, 33);
        BlockPos baseFrom = t.absolutePos(base(12, 0, 4)), baseTo = t.absolutePos(base(32, 0, 14));
        BlockPos farFrom = t.absolutePos(station(-2, 0, -2)), farTo = t.absolutePos(station(62, 0, 54));
        BlockPos s1At = t.absolutePos(s1), s2At = t.absolutePos(s2), machineAt = t.absolutePos(machine), managerAt = t.absolutePos(manager), deskAt = t.absolutePos(desk);
        keep(level, baseFrom, baseTo, true);
        keep(level, farFrom, farTo, true);
        for (BlockPos pos : BlockPos.betweenClosed(baseFrom, baseTo))
            level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        for (BlockPos pos : BlockPos.betweenClosed(farFrom, farTo))
            level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        var line = new CurveLine(level, player);
        line.trackId = "create:track";
        Vec3 east = new Vec3(1, 0, 0), south = new Vec3(0, 0, 1);
        BlockPos start = t.absolutePos(station(1, 1, 6)), fork = start.east(29), branchEnd = fork.offset(15, 0, 15);
        line.track(start, 1, 0, 58, TrackShape.XO);
        line.track(branchEnd, 0, 1, 30, TrackShape.ZO);
        line.curve(fork, east, branchEnd, south, false);

        t.setBlock(manager, PowerGridCatenary.CABINET.get());
        t.setBlock(desk, PowerGridCatenary.CONTROL_DESK.get());
        t.setBlock(s1, PowerGridCatenary.LINE_SIGNAL.get());
        t.setBlock(s2, PowerGridCatenary.LINE_SIGNAL.get());
        t.setBlock(machine, PowerGridCatenary.POINT_MACHINE.get());
        t.setBlock(stopEast, AllBlocks.TRACK_STATION.get());
        t.setBlock(stopSouth, AllBlocks.TRACK_STATION.get());
        for (BlockPos antenna : List.of(antennaA, antennaB, antennaC))
            t.setBlock(antenna, PowerGridCatenary.TRACK_ANTENNA.get());
        source(t, supply);
        source(t, deskSupply);
        source(t, supply1);
        source(t, supply2);
        t.runAfterDelay(3, () -> {
            power(t, supply, antennaA);
            power(t, supply, manager);
            power(t, deskSupply, desk);
            power(t, supply1, s1);
            power(t, supply1, machine);
            power(t, supply1, antennaB);
            power(t, supply2, s2);
            power(t, supply2, antennaC);
            cable(t, antennaA, TrackAntennaBlock.MANAGER, manager, CabinetBlock.SIGNALS);
            cable(t, desk, 2, manager, CabinetBlock.DESK);
            cable(t, s1, LineSignalBlock.MANAGER, antennaB, TrackAntennaBlock.MANAGER);
            cable(t, s2, LineSignalBlock.MANAGER, antennaC, TrackAntennaBlock.MANAGER);
            aim(t, s1, station(24, 1, 6), true);
            aim(t, machine, station(26, 1, 6), true);
            aim(t, s2, station(45, 1, 30), true);
            aim(t, stopEast, station(54, 1, 6), true);
            aim(t, stopSouth, station(45, 1, 44), true);
            for (BlockPos antenna : List.of(antennaA, antennaB, antennaC))
                ((TrackAntennaBlockEntity) t.getBlockEntity(antenna)).tune(new ItemStack(Items.IRON_INGOT), new ItemStack(Items.REDSTONE));
        });

        // What goes on being asked of the far station after its chunks are put away.
        class Far {
            Train train;
            GlobalStation east, south;
            String branch, straight;
            int loads, seenLoaded;
            boolean watching;
            /** When the way to the branch was asked for, and when the signal cleared for it; what was so at that moment. */
            long asked = -1, cleared = -1;
            boolean switchFirst, waysRight, wayToBranch, wayStraightOn;
            String deskSignal = "", deskRoute = "", deskSwitch = "";
        }
        Far far = new Far();
        Consumer<ChunkEvent.Load> loads = event -> {
            ChunkPos at = event.getChunk().getPos();
            if (far.watching && event.getLevel() == level && at.x >= farFrom.getX() >> 4 && at.x <= farTo.getX() >> 4 && at.z >= farFrom.getZ() >> 4 && at.z <= farTo.getZ() >> 4)
                far.loads++;
        };
        NeoForge.EVENT_BUS.addListener(ChunkEvent.Load.class, loads);
        t.onEachTick(() -> {
            if (far.watching && (level.isLoaded(s1At) || level.isLoaded(machineAt) || level.isLoaded(s2At)))
                far.seenLoaded++;
        });

        // With everything loaded: the manager has both signals over the antennas, and the routes from them.
        t.runAtTickTime(140, () -> {
            CabinetBlockEntity box = t.getBlockEntity(manager);
            Interlocking working = Interlockings.of(level).at(managerAt);
            t.assertTrue(working != null && working == box.working(), "the manager is not kept with the world");
            t.assertTrue(working.signals().contains(s1At) && working.signals().contains(s2At), "over the antennas the manager has " + working.signals());
            Marks.Signal first = Marks.signal(level, s1At), second = Marks.signal(level, s2At);
            t.assertTrue(first != null && second != null, "the track has the signals " + first + " and " + second);
            t.assertTrue(first.to().getLocation().getLocation().x > first.from().getLocation().getLocation().x, "the first signal does not face the trains that go east");
            t.assertTrue(second.to().getLocation().getLocation().z > second.from().getLocation().getLocation().z, "the second signal does not face the trains that go south");
            PointMachineBlockEntity points = t.getBlockEntity(machine);
            t.assertTrue(points.junction() != null && points.position() == Route.Setting.NORMAL, "the machine has the fork " + points.junction() + ", set " + points.position());
            for (Survey.Plan plan : working.plans())
                if (plan.origin().equals(s1At) && !plan.needs().isEmpty()) {
                    if (plan.needs().getFirst().setting() == Route.Setting.REVERSE)
                        far.branch = plan.key();
                    else
                        far.straight = plan.key();
                }
            t.assertTrue(far.branch != null && far.straight != null, "the routes from the first signal are " + working.plans().stream().map(Survey.Plan::key).toList());
            t.assertTrue(working.plans().stream().anyMatch(p -> p.key().equals(far.branch) && s2At.equals(p.destination())), "the route to the branch does not end at the second signal");
            far.east = stationAt(level, t.absolutePos(stopEast));
            far.south = stationAt(level, t.absolutePos(stopSouth));
            t.assertTrue(far.east != null && far.south != null, "the stations are " + far.east + " and " + far.south);
            // The first signal is worked by hand: it stays at stop until someone gives a way from it.
            working.automatic(s1At, false);
            t.assertTrue(!working.automatic(s1At) && working.automatic(s2At), "by hand: the first " + !working.automatic(s1At) + ", the second " + !working.automatic(s2At));
        });
        // The chunks of the station are put away. The base stays.
        t.runAtTickTime(170, () -> {
            LineSignalBlockEntity signal = t.getBlockEntity(s1);
            t.assertTrue(signal.aspect() == Aspect.STOP, "by hand and with no route the first signal shows " + signal.aspect());
            keep(level, farFrom, farTo, false);
        });
        t.runAtTickTime(200, () -> {
            t.assertTrue(!level.isLoaded(s1At) && !level.isLoaded(machineAt) && !level.isLoaded(s2At) && !level.shouldTickBlocksAt(s1At), "the station is still loaded");
            t.assertTrue(level.isLoaded(managerAt) && level.isLoaded(deskAt), "the base is not loaded");
            far.watching = true;
            Marks.Signal first = Marks.signal(level, s1At);
            t.assertTrue(first != null, "the track lost the signal with its chunk");
            t.assertTrue(Boolean.TRUE.equals(first.boundary().blockEntities.get(first.side()).get(s1At)), "the first signal does not hold the trains");
            // A train comes along the line where no chunk is loaded, bound for the stop straight on.
            far.train = ghost(first);
            var path = far.train.navigation.findPathTo(far.east, Double.MAX_VALUE);
            t.assertTrue(path != null, "the train finds no way straight on");
            t.assertTrue(far.train.navigation.findPathTo(far.south, Double.MAX_VALUE) == null, "with the switch normal the train finds a way to the branch");
            far.train.navigation.startNavigation(path);
        });
        // It stops at the signal. The desk shows all of it: the train, the signal at stop, the switch as it lies.
        t.runAtTickTime(330, () -> {
            Train train = far.train;
            t.assertTrue(Create.RAILWAYS.trains.containsKey(train.id) && !train.derailed, "the train is gone");
            t.assertTrue(train.speed == 0 && train.navigation.waitingForSignal != null && front(train).x < s1At.getX() + 0.75 && front(train).x > s1At.getX() - 6,
                    "the train is at " + front(train) + ", speed " + train.speed + ", waiting for " + train.navigation.waitingForSignal);
            CompoundTag plan = TrackPlan.of(level, deskAt, true);
            CompoundTag signal = entry(plan, "Signals", "Pos", s1At);
            t.assertTrue(plan.getBoolean("Desk") && plan.getBoolean("Powered") && plan.getList("Cabinets", Tag.TAG_COMPOUND).size() == 1, "the desk has no manager: " + plan.getList("Cabinets", Tag.TAG_COMPOUND));
            t.assertTrue(signal != null && signal.getString("Aspect").equals("stop") && signal.getInt("Cabinet") == 0 && !signal.getBoolean("Automatic"), "the desk shows the first signal as " + signal);
            t.assertTrue(plan.getList("Switches", Tag.TAG_COMPOUND).size() == 1 && !plan.getList("Switches", Tag.TAG_COMPOUND).getCompound(0).getBoolean("Reverse"),
                    "the desk shows the switches " + plan.getList("Switches", Tag.TAG_COMPOUND));
            t.assertTrue(plan.getList("Trains", Tag.TAG_COMPOUND).size() == 1 && plan.getList("Trains", Tag.TAG_COMPOUND).getCompound(0).getString("Name").equals("Lejano"),
                    "the desk shows the trains " + plan.getList("Trains", Tag.TAG_COMPOUND));
            t.assertTrue(plan.getIntArray("Taken").length > 0, "the desk shows no block of track as taken");
            // The way to the branch is given from the desk, as a click on it does.
            Interlocking working = TrackPlan.cabinets(level, deskAt).stream().filter(c -> c.pos().equals(managerAt)).findFirst().orElse(null);
            t.assertTrue(working != null, "the desk does not work the manager");
            working.toggle(far.branch);
            far.asked = level.getGameTime();
        });
        // The moment the signal lets the train go: what is so then, where nobody is.
        t.onEachTick(() -> {
            if (far.asked < 0 || far.cleared >= 0)
                return;
            Marks.Signal first = Marks.signal(level, s1At);
            if (first == null || !Boolean.FALSE.equals(first.boundary().blockEntities.get(first.side()).get(s1At)))
                return;
            far.cleared = level.getGameTime();
            Marks.Machine points = Marks.machines(level).get(machineAt);
            far.switchFirst = points != null && points.point().lies == Route.Setting.REVERSE && points.point().moving == 0 && points.point().locked(level.getGameTime());
            far.waysRight = points != null && !open(points.junction(), true) && open(points.junction(), false);
            CompoundTag plan = TrackPlan.of(level, deskAt, true);
            CompoundTag signal = entry(plan, "Signals", "Pos", s1At);
            far.deskSignal = signal == null ? "" : signal.getString("Aspect");
            for (Tag tag : plan.getList("Routes", Tag.TAG_COMPOUND))
                if (((CompoundTag) tag).getString("Key").equals(far.branch))
                    far.deskRoute = ((CompoundTag) tag).getString("State");
            CompoundTag told = plan.getList("Switches", Tag.TAG_COMPOUND).getCompound(0);
            far.deskSwitch = (told.getBoolean("Reverse") ? "reverse" : "normal") + (told.getBoolean("Locked") ? ", locked" : "") + (told.getBoolean("Moving") ? ", moving" : "");
            // The train is sent on to the stop on the branch, as its schedule would on finding its way open.
            Train train = far.train;
            train.navigation.cancelNavigation();
            var path = train.navigation.findPathTo(far.south, Double.MAX_VALUE);
            far.wayToBranch = path != null;
            far.wayStraightOn = train.navigation.findPathTo(far.east, Double.MAX_VALUE) != null;
            if (path != null)
                train.navigation.startNavigation(path);
        });
        // The switch went over first, which takes its time, and then the signal cleared.
        t.runAtTickTime(420, () -> {
            t.assertTrue(far.cleared >= 0, "with its route asked for the first signal still holds the trains");
            t.assertTrue(far.cleared - far.asked >= PointMachineBlockEntity.THROW, "the signal cleared " + (far.cleared - far.asked) + " ticks after the route was asked for: before the switch was over");
            t.assertTrue(far.switchFirst && far.waysRight, "when the signal cleared the switch was not set and locked for the branch: the desk showed it " + far.deskSwitch);
            t.assertTrue(far.deskRoute.equals("SET") && far.deskSwitch.equals("reverse, locked"), "the desk showed the route " + far.deskRoute + " and the switch " + far.deskSwitch);
            t.assertTrue(!far.deskSignal.equals("stop") && !far.deskSignal.equals("off") && !far.deskSignal.isEmpty(), "the desk showed the first signal as " + far.deskSignal);
            t.assertTrue(far.wayToBranch && !far.wayStraightOn, "with the switch over the train finds a way to the branch " + far.wayToBranch + ", straight on " + far.wayStraightOn);
        });
        // It took the branch, passed the second signal, which the manager cleared for it on its own, and stands at its stop.
        t.runAtTickTime(760, () -> {
            Train train = far.train;
            Interlocking working = Interlockings.of(level).at(managerAt);
            t.assertTrue(Create.RAILWAYS.trains.containsKey(train.id) && !train.derailed, "the train is gone");
            t.assertTrue(train.getCurrentStation() == far.south && train.speed == 0 && front(train).z > s2At.getZ() + 8, "the train is at " + front(train) + ", at the station " + train.getCurrentStation());
            // The route is given back behind it, and the switch goes back to its rest.
            int index = -1;
            for (int i = 0; i < working.plans().size(); i++)
                if (working.plans().get(i).key().equals(far.branch))
                    index = i;
            t.assertTrue(index >= 0 && working.state(index) == CabinetBlockEntity.State.IDLE, "behind the train the route is " + (index < 0 ? "gone" : working.state(index)));
            Marks.Machine points = Marks.machines(level).get(machineAt);
            Marks.Signal first = Marks.signal(level, s1At);
            t.assertTrue(points.point().lies == Route.Setting.NORMAL && points.point().moving == 0 && open(points.junction(), true) && !open(points.junction(), false),
                    "behind the train the switch lies " + points.point().lies + ", moving " + points.point().moving);
            t.assertTrue(Boolean.TRUE.equals(first.boundary().blockEntities.get(first.side()).get(s1At)), "behind the train the first signal does not hold the next one");
            t.assertTrue(working.shown(s1At) == Aspect.STOP, "behind the train the first signal shows " + working.shown(s1At));
            // The way to the branch once more, to see it when the chunks come back.
            Create.RAILWAYS.removeTrain(train.id);
            working.toggle(far.branch);
        });
        t.runAtTickTime(840, () -> {
            Marks.Machine points = Marks.machines(level).get(machineAt);
            t.assertTrue(points.point().lies == Route.Setting.REVERSE && points.point().moving == 0, "the second time the switch lies " + points.point().lies);
            t.assertTrue(far.loads == 0 && far.seenLoaded == 0, "the station was loaded meanwhile: " + far.loads + " chunks, seen loaded on " + far.seenLoaded + " ticks");
            t.assertTrue(Interlockings.of(level).at(managerAt).signals().size() == 2, "with its signals away the manager let go of them: " + Interlockings.of(level).at(managerAt).signals());
            far.watching = false;
            keep(level, farFrom, farTo, true);
        });
        // Its chunks loaded again, the blocks are as they were worked meanwhile.
        t.runAtTickTime(900, () -> {
            PointMachineBlockEntity points = t.getBlockEntity(machine);
            LineSignalBlockEntity signal = t.getBlockEntity(s1);
            t.assertTrue(points.position() == Route.Setting.REVERSE && !points.moving() && points.locked(), "loaded again the machine is set " + points.position() + ", moving " + points.moving());
            t.assertTrue(signal.aspect() != Aspect.STOP && signal.aspect() != Aspect.OFF && managerAt.equals(signal.cabinet()), "loaded again the first signal shows " + signal.aspect() + ", of the manager " + signal.cabinet());
            // And the other way round: with the manager away, and its signals with it, it goes on working.
            Interlockings.of(level).at(managerAt).toggle(far.branch);
            keep(level, farFrom, farTo, false);
            keep(level, baseFrom, baseTo, false);
        });
        t.runAtTickTime(960, () -> {
            t.assertTrue(!level.isLoaded(managerAt) && !level.isLoaded(s1At), "the base and the station are still loaded");
            Interlocking working = Interlockings.of(level).at(managerAt);
            Marks.Machine points = Marks.machines(level).get(machineAt);
            Marks.Signal first = Marks.signal(level, s1At);
            t.assertTrue(working != null && points.point().lies == Route.Setting.NORMAL && Boolean.TRUE.equals(first.boundary().blockEntities.get(first.side()).get(s1At)),
                    "with nothing loaded and the route taken back, the switch lies " + points.point().lies);
            working.toggle(far.straight);
        });
        t.runAtTickTime(1030, () -> {
            Interlocking working = Interlockings.of(level).at(managerAt);
            Marks.Signal first = Marks.signal(level, s1At);
            int index = -1;
            for (int i = 0; i < working.plans().size(); i++)
                if (working.plans().get(i).key().equals(far.straight))
                    index = i;
            t.assertTrue(index >= 0 && working.state(index) == CabinetBlockEntity.State.SET && Boolean.FALSE.equals(first.boundary().blockEntities.get(first.side()).get(s1At)),
                    "with nothing loaded the route straight on is " + (index < 0 ? "gone" : working.state(index)));
            t.assertTrue(!level.isLoaded(managerAt) && !level.isLoaded(s1At), "something loaded the base or the station");
            // The route is given back, and the base comes back alone.
            working.toggle(far.straight);
            keep(level, baseFrom, baseTo, true);
        });
        // The manager is taken away while its signals are where nobody is: they are not left holding the trains.
        t.runAtTickTime(1070, () -> {
            Marks.Signal first = Marks.signal(level, s1At), second = Marks.signal(level, s2At);
            t.assertTrue(!level.isLoaded(s1At) && !level.isLoaded(s2At), "the station is loaded");
            t.assertTrue(Boolean.TRUE.equals(first.boundary().blockEntities.get(first.side()).get(s1At)) && Boolean.TRUE.equals(second.boundary().blockEntities.get(second.side()).get(s2At)),
                    "with no route set the signals of the manager do not hold the trains");
            level.removeBlock(managerAt, false);
            t.assertTrue(Interlockings.of(level).at(managerAt) == null, "the manager is taken away and its working stays");
            t.assertTrue(Boolean.FALSE.equals(first.boundary().blockEntities.get(first.side()).get(s1At)) && Boolean.FALSE.equals(second.boundary().blockEntities.get(second.side()).get(s2At)),
                    "their manager taken away, the signals that are not loaded still hold the trains");
            // And a signal with no manager that kept a train waiting for its turn when its chunk was put away.
            second.boundary().blockEntities.get(second.side()).put(s2At, true);
            Interlockings.of(level).waits(s2At, false, level.getGameTime());
        });
        t.runAtTickTime(1076, () -> {
            Marks.Signal second = Marks.signal(level, s2At);
            t.assertTrue(!level.isLoaded(s2At) && Boolean.FALSE.equals(second.boundary().blockEntities.get(second.side()).get(s2At)), "a signal that waited for its turn when its chunk went away keeps its train for good");
            keep(level, farFrom, farTo, true);
        });
        // Loaded again, the signals find their manager gone and work on their own, as signals of the line.
        t.runAtTickTime(1160, () -> {
            t.assertTrue(level.shouldTickBlocksAt(s1At) && level.shouldTickBlocksAt(s2At), "the station is not worked again yet");
            for (BlockPos pos : List.of(s1, s2)) {
                LineSignalBlockEntity signal = t.getBlockEntity(pos);
                t.assertTrue(signal.cabinet() == null && signal.aspect() == Aspect.CLEAR, "its manager gone, a signal shows " + signal.aspect() + " and is of the manager " + signal.cabinet());
            }
            PointMachineBlockEntity points = t.getBlockEntity(machine);
            t.assertTrue(points.position() == Route.Setting.NORMAL && !points.locked(), "with no manager the machine is set " + points.position() + ", locked " + points.locked());
            // Nothing of it is left in the world of the tests.
            clear(level, baseFrom, baseTo);
            clear(level, farFrom, farTo);
        });
        t.runAtTickTime(1180, () -> {
            t.assertTrue(Marks.signal(level, s1At) == null && Marks.machines(level).get(machineAt) == null, "the track is taken up and its signal or its switch stays on it");
            sweep(level, baseFrom, baseTo);
            sweep(level, farFrom, farTo);
            keep(level, farFrom, farTo, false);
            keep(level, baseFrom, baseTo, false);
            NeoForge.EVENT_BUS.unregister(loads);
            t.succeed();
        });
    }

    /**
     * The same with a carriage of Loconautics, which is a body in the world while its chunks are loaded and only a place
     * on the track while they are not: the desk goes on showing it, in the block of track it stands in, and the signal
     * behind it stays at stop.
     */
    @GameTest(template = "line", timeoutTicks = 420, batch = "unloadedCarriage")
    public static void farCarriage(GameTestHelper t) {
        ServerLevel level = t.getLevel();
        var player = t.makeMockPlayer(GameType.CREATIVE);
        // Near the middle of the world, as the other tests with carriages are: far out, where the tests are laid, the
        // physics of the bodies is too coarse for a carriage to stay on its track.
        BlockPos laid = t.absolutePos(BlockPos.ZERO);
        BlockPos origin = new BlockPos(512 * level.random.nextIntBetweenInclusive(-200, 200) + 256 - laid.getX(), 0, 512 * level.random.nextIntBetweenInclusive(-200, 200) + 256 - laid.getZ());
        int far = 0, near = far - 100;
        BlockPos supply = origin.offset(16, 1, near + 8), antennaA = origin.offset(20, 1, near + 10), manager = origin.offset(24, 1, near + 8), desk = origin.offset(27, 1, near + 8),
                deskSupply = origin.offset(29, 1, near + 10);
        BlockPos signal = origin.offset(10, 1, far + 8), supply1 = origin.offset(8, 1, far + 11), antennaB = origin.offset(8, 1, far + 15);
        BlockPos baseFrom = t.absolutePos(origin.offset(12, 0, near + 4)), baseTo = t.absolutePos(origin.offset(32, 0, near + 14));
        BlockPos farFrom = t.absolutePos(origin.offset(-2, 0, far - 2)), farTo = t.absolutePos(origin.offset(52, 0, far + 20));
        BlockPos signalAt = t.absolutePos(signal), managerAt = t.absolutePos(manager), deskAt = t.absolutePos(desk);
        keep(level, baseFrom, baseTo, true);
        keep(level, farFrom, farTo, true);
        for (BlockPos pos : BlockPos.betweenClosed(baseFrom, baseTo))
            level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        for (BlockPos pos : BlockPos.betweenClosed(farFrom, farTo))
            level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        var line = new CurveLine(level, player);
        line.trackId = "create:track";
        line.track(t.absolutePos(origin.offset(1, 1, far + 6)), 1, 0, 48, TrackShape.XO);
        t.setBlock(manager, PowerGridCatenary.CABINET.get());
        t.setBlock(desk, PowerGridCatenary.CONTROL_DESK.get());
        t.setBlock(signal, PowerGridCatenary.LINE_SIGNAL.get());
        t.setBlock(antennaA, PowerGridCatenary.TRACK_ANTENNA.get());
        t.setBlock(antennaB, PowerGridCatenary.TRACK_ANTENNA.get());
        source(t, supply);
        source(t, deskSupply);
        source(t, supply1);
        t.runAfterDelay(3, () -> {
            power(t, supply, antennaA);
            power(t, supply, manager);
            power(t, deskSupply, desk);
            power(t, supply1, signal);
            power(t, supply1, antennaB);
            cable(t, antennaA, TrackAntennaBlock.MANAGER, manager, CabinetBlock.SIGNALS);
            cable(t, desk, 2, manager, CabinetBlock.DESK);
            cable(t, signal, LineSignalBlock.MANAGER, antennaB, TrackAntennaBlock.MANAGER);
            aim(t, signal, origin.offset(10, 1, far + 6), true);
            for (BlockPos antenna : List.of(antennaA, antennaB))
                ((TrackAntennaBlockEntity) t.getBlockEntity(antenna)).tune(new ItemStack(Items.GOLD_INGOT), new ItemStack(Items.REDSTONE));
        });
        // The carriage stands past the signal, in the block of track that the signal guards.
        JumperTests.Carriage[] car = new JumperTests.Carriage[1];
        t.runAtTickTime(10, () -> car[0] = new JumperTests.Carriage(level, t.absolutePos(origin.offset(34, 1, far + 6)), Direction.EAST, true, "Lejano L"));
        class Seen {
            int[] at = {}, taken = {};
        }
        Seen seen = new Seen();
        t.runAtTickTime(140, () -> {
            Interlocking working = Interlockings.of(level).at(managerAt);
            t.assertTrue(working != null && working.signals().contains(signalAt), "over the antennas the manager has " + (working == null ? null : working.signals()));
            t.assertTrue(Math.abs(signalAt.getX()) < 110_000 && Math.abs(signalAt.getZ()) < 110_000, "the station is far out, at " + signalAt.toShortString());
            t.assertTrue(!car[0].train.isGhost() && !car[0].train.isDerailed(), "before its chunks are put away the carriage is " + car[0].train.residency() + ", derailed " + car[0].train.isDerailed());
            CompoundTag plan = TrackPlan.of(level, deskAt, true);
            ListTag trains = plan.getList("Trains", Tag.TAG_COMPOUND);
            t.assertTrue(trains.size() == 1 && trains.getCompound(0).getString("Name").equals("Lejano L"), "loaded, the desk shows the trains " + trains);
            seen.at = trains.getCompound(0).getIntArray("At");
            seen.taken = plan.getIntArray("Taken");
            t.assertTrue(seen.taken.length > 0, "loaded, the desk shows no block of track as taken");
            LineSignalBlockEntity lamp = t.getBlockEntity(signal);
            t.assertTrue(lamp.aspect() == Aspect.STOP && managerAt.equals(lamp.cabinet()), "with a carriage in its block the signal shows " + lamp.aspect() + ", of the manager " + lamp.cabinet());
            keep(level, farFrom, farTo, false);
        });
        t.runAtTickTime(260, () -> {
            t.assertTrue(!level.isLoaded(signalAt) && level.isLoaded(deskAt), "the station is still loaded, or the base is not");
            t.assertTrue(car[0].train.isGhost(), "its chunks put away, the carriage is still " + car[0].train.residency());
            CompoundTag plan = TrackPlan.of(level, deskAt, true);
            ListTag trains = plan.getList("Trains", Tag.TAG_COMPOUND);
            t.assertTrue(trains.size() == 1 && trains.getCompound(0).getString("Name").equals("Lejano L"), "its chunks put away, the desk shows the trains " + trains);
            t.assertTrue(Arrays.equals(trains.getCompound(0).getIntArray("At"), seen.at), "the desk shows the carriage at " + Arrays.toString(trains.getCompound(0).getIntArray("At")) + ", and it stood at " + Arrays.toString(seen.at));
            t.assertTrue(Arrays.equals(plan.getIntArray("Taken"), seen.taken), "the desk shows as taken " + Arrays.toString(plan.getIntArray("Taken")) + ", and it was " + Arrays.toString(seen.taken));
            CompoundTag lamp = entry(plan, "Signals", "Pos", signalAt);
            t.assertTrue(lamp != null && lamp.getString("Aspect").equals("stop"), "the desk shows the signal behind the carriage as " + lamp);
            Marks.Signal mark = Marks.signal(level, signalAt);
            t.assertTrue(Interlockings.of(level).at(managerAt).shown(signalAt) == Aspect.STOP && mark != null, "the manager takes the signal behind the carriage to show " + Interlockings.of(level).at(managerAt).shown(signalAt));
            // The base is taken up; the carriage stays where it is, as the trains of the other tests do.
            clear(level, baseFrom, baseTo);
        });
        t.runAtTickTime(270, () -> {
            t.assertTrue(Interlockings.of(level).at(managerAt) == null, "the manager is taken away and its working stays");
            sweep(level, baseFrom, baseTo);
            keep(level, baseFrom, baseTo, false);
            t.succeed();
        });
    }

    /** Takes away what stands on a piece of ground, and the ground: first the cables, so that none falls as wire. */
    private static void clear(ServerLevel level, BlockPos from, BlockPos to) {
        sweep(level, from, to);
        for (int y = 6; y >= 0; y--)
            for (BlockPos pos : BlockPos.betweenClosed(from.above(y), to.above(y)))
                if (!level.getBlockState(pos).isAir())
                    level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
    }

    private static void sweep(ServerLevel level, BlockPos from, BlockPos to) {
        var box = new net.minecraft.world.phys.AABB(Vec3.atLowerCornerOf(from), Vec3.atLowerCornerOf(to.offset(1, 8, 1))).inflate(3);
        for (var entity : level.getEntities((net.minecraft.world.entity.Entity) null, box, e -> !(e instanceof net.minecraft.world.entity.player.Player)))
            entity.discard();
    }
}
