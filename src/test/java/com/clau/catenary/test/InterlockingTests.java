package com.clau.catenary.test;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.balise.BaliseBlockEntity;
import com.clau.catenary.balise.BaliseMode;
import com.clau.catenary.balise.Telegram;
import com.clau.catenary.interlocking.PointMachineBlockEntity;
import com.clau.catenary.interlocking.Route;
import com.clau.catenary.interlocking.RouteIndicatorBlock;
import com.clau.catenary.onboard.AntennaBlockEntity;
import com.clau.catenary.onboard.EvcBlockEntity;
import com.clau.catenary.signal.Aspect;
import com.clau.catenary.signal.LineSignalBlockEntity;
import com.clau.catenary.speed.DynamicSpeedSignBlockEntity;
import com.clau.catenary.speed.SpeedSignBlockEntity;
import com.clau.catenary.speed.SpeedUnit;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.trains.entity.TravellingPoint;
import com.simibubi.create.content.trains.track.TrackBlock;
import com.simibubi.create.content.trains.track.TrackShape;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.patryk3211.powergrid.collections.ModdedBlocks;
import org.patryk3211.powergrid.collections.ModdedItems;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.creative.CreativeSourceBlockEntity;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;
import org.patryk3211.powergrid.electricity.wire.HangingWireEntity;

import java.util.function.Consumer;

@GameTestHolder(PowerGridCatenary.ID)
@PrefixGameTestTemplate(false)
public class InterlockingTests {
    private static final int TRACK_Z = 4;

    private static BlockPos source(GameTestHelper t, BlockPos pos, float volts) {
        t.setBlock(pos, ModdedBlocks.CREATIVE_VOLTAGE_SOURCE.get());
        ((CreativeSourceBlockEntity) t.getBlockEntity(pos)).setValue(volts);
        return pos;
    }

    private static void volts(GameTestHelper t, BlockPos source, float volts) {
        ((CreativeSourceBlockEntity) t.getBlockEntity(source)).setValue(volts);
    }

    private static void power(GameTestHelper t, BlockPos source, BlockPos load) {
        for (int i = 0; i < 2; i++)
            t.getLevel().addFreshEntity(HangingWireEntity.create(t.getLevel(), new BlockWireEndpoint(t.absolutePos(source), i),
                    new BlockWireEndpoint(t.absolutePos(load), i), new ItemStack(ModdedItems.WIRE.get(), 8), null));
    }

    private static void aim(GameTestHelper t, BlockPos pos, BlockPos track) {
        edit(t, pos, tag -> {
            tag.put("TargetTrack", NbtUtils.writeBlockPos(track.subtract(pos)));
            tag.putBoolean("TargetDirection", true);
        });
    }

    /** Changes what a block keeps, as its menus would. */
    private static void edit(GameTestHelper t, BlockPos pos, Consumer<CompoundTag> change) {
        BlockEntity be = t.getBlockEntity(pos);
        CompoundTag tag = be.saveWithoutMetadata(t.getLevel().registryAccess());
        change.accept(tag);
        be.loadWithComponents(tag, t.getLevel().registryAccess());
        be.setChanged();
    }

    /** Clicks one block and then the other with the linker, as a player does. */
    private static void link(GameTestHelper t, Player player, BlockPos a, BlockPos b) {
        ItemStack linker = new ItemStack(PowerGridCatenary.LINKER.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, linker);
        for (BlockPos pos : new BlockPos[]{a, b})
            linker.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(t.absolutePos(pos)), Direction.UP, t.absolutePos(pos), false)));
    }

    private static void straightTrack(GameTestHelper t) {
        for (int x = 0; x < 46; x++) {
            t.setBlock(x, 0, TRACK_Z, Blocks.STONE);
            t.setBlock(new BlockPos(x, 1, TRACK_Z), AllBlocks.TRACK.get().defaultBlockState().setValue(TrackBlock.SHAPE, TrackShape.XO));
        }
    }

    private static Telegram telegram(GameTestHelper t, BlockPos pos) {
        var point = ((BaliseBlockEntity) t.getBlockEntity(pos)).edgePoint.getEdgePoint();
        return point == null ? null : point.telegram;
    }

    /**
     * A fixed sign and a dynamic one, each linked to a balise; the dynamic one watches a light signal, and goes down to
     * its lower speed when that one is dark. Speeds come in the units of the player.
     */
    @GameTest(template = "line", timeoutTicks = 200, batch = "speedsigns")
    public static void speedSigns(GameTestHelper t) {
        t.assertTrue(SpeedUnit.MPH.of(120) == 75 && SpeedUnit.BLOCKS_PER_SECOND.of(36) == 10 && SpeedUnit.KMH.format(80).equals("80 km/h"),
                "units: " + SpeedUnit.MPH.of(120) + " mph, " + SpeedUnit.BLOCKS_PER_SECOND.of(36) + " b/s");
        straightTrack(t);
        var player = t.makeMockPlayer(GameType.CREATIVE);
        var facing = HorizontalElectricBlock.HORIZONTAL_FACING;
        BlockPos sign = new BlockPos(8, 2, 6), fixedBalise = new BlockPos(8, 1, 6);
        BlockPos dynamic = new BlockPos(24, 2, 6), dynamicBalise = new BlockPos(24, 1, 6), signal = new BlockPos(34, 1, 6);
        t.setBlock(sign, PowerGridCatenary.SPEED_SIGN.get().defaultBlockState().setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, Direction.WEST));
        t.setBlock(dynamic, PowerGridCatenary.DYNAMIC_SPEED_SIGN.get().defaultBlockState().setValue(facing, Direction.WEST));
        t.setBlock(fixedBalise, PowerGridCatenary.FIXED_BALISE.get().defaultBlockState().setValue(facing, Direction.WEST));
        t.setBlock(dynamicBalise, PowerGridCatenary.FIXED_BALISE.get().defaultBlockState().setValue(facing, Direction.WEST));
        t.setBlock(signal, PowerGridCatenary.LINE_SIGNAL.get().defaultBlockState().setValue(facing, Direction.WEST));
        BlockPos supplySign = source(t, new BlockPos(24, 1, 9), 120), supplySignal = source(t, new BlockPos(36, 1, 9), 120);
        power(t, supplySign, dynamic);
        power(t, supplySignal, signal);
        t.runAfterDelay(2, () -> {
            for (BlockPos pos : new BlockPos[]{fixedBalise, dynamicBalise, signal})
                aim(t, pos, new BlockPos(pos.getX(), 1, TRACK_Z));
            link(t, player, fixedBalise, sign);
            link(t, player, dynamic, dynamicBalise);
            link(t, player, signal, dynamic);
            edit(t, sign, tag -> tag.putInt("Step", 23));
        });
        t.runAtTickTime(60, () -> {
            DynamicSpeedSignBlockEntity screen = t.getBlockEntity(dynamic);
            System.out.printf("SPEED SIGNS powered: fixed %s, dynamic shows %s (%s), balises %s / %s%n",
                    ((SpeedSignBlockEntity) t.getBlockEntity(sign)).shown(), screen.shown(), screen.reduced(), telegram(t, fixedBalise), telegram(t, dynamicBalise));
            t.assertTrue(telegram(t, fixedBalise).equals(new Telegram(Telegram.Kind.SPEED, 120)), "the balise of the fixed sign gives " + telegram(t, fixedBalise));
            t.assertTrue(((LineSignalBlockEntity) t.getBlockEntity(signal)).aspect() == Aspect.CLEAR, "the signal is not clear");
            t.assertTrue(screen.shown() == 120 && telegram(t, dynamicBalise).speed() == 120, "the dynamic sign shows " + screen.shown());
            edit(t, fixedBalise, tag -> tag.putString("Mode", BaliseMode.INFORM.name()));
            volts(t, supplySignal, 0);
        });
        t.runAtTickTime(110, () -> {
            DynamicSpeedSignBlockEntity screen = t.getBlockEntity(dynamic);
            System.out.printf("SPEED SIGNS signal dark: dynamic shows %s (%s), balises %s / %s%n", screen.shown(), screen.reduced(),
                    telegram(t, fixedBalise), telegram(t, dynamicBalise));
            t.assertTrue(!telegram(t, fixedBalise).acts(), "an informing balise acts");
            t.assertTrue(screen.reduced() && screen.shown() == 60 && telegram(t, dynamicBalise).speed() == 60, "the dynamic sign shows " + screen.shown());
            volts(t, supplySign, 0);
        });
        t.runAtTickTime(160, () -> {
            DynamicSpeedSignBlockEntity screen = t.getBlockEntity(dynamic);
            System.out.printf("SPEED SIGNS sign dark: dynamic shows %s, balise %s%n", screen.shown(), telegram(t, dynamicBalise));
            t.assertTrue(screen.shown() == 0 && telegram(t, dynamicBalise).speed() == 60, "a dark sign gives " + telegram(t, dynamicBalise));
            t.succeed();
        });
    }

    /**
     * A fork of Create track, with a switch machine before it and a route indicator linked to it. Set to its normal way
     * the branch is closed for every train, and the other way round when a redstone signal sets it the other way.
     */
    @GameTest(template = "curve", timeoutTicks = 260, batch = "points")
    public static void switchPoints(GameTestHelper t) {
        var level = t.getLevel();
        for (int x = 0; x < 48; x++)
            for (int z = 0; z < 48; z++)
                t.setBlock(x, 0, z, Blocks.STONE);
        var player = t.makeMockPlayer(GameType.CREATIVE);
        var line = new CurveLine(level, player);
        Vec3 east = new Vec3(1, 0, 0), south = new Vec3(0, 0, 1);
        BlockPos start = t.absolutePos(new BlockPos(1, 1, 6));
        line.track(start, 1, 0, 30, TrackShape.XO);
        BlockPos fork = start.east(12), branchEnd = fork.offset(15, 0, 15);
        line.track(branchEnd, 0, 1, 10, TrackShape.ZO);
        line.curve(fork, east, branchEnd, south, false);
        var facing = HorizontalElectricBlock.HORIZONTAL_FACING;
        BlockPos machine = new BlockPos(6, 1, 8), indicator = new BlockPos(8, 2, 8), dynamic = new BlockPos(9, 2, 8);
        t.setBlock(machine, PowerGridCatenary.POINT_MACHINE.get().defaultBlockState().setValue(facing, Direction.NORTH));
        t.setBlock(indicator, PowerGridCatenary.ROUTE_INDICATOR.get().defaultBlockState().setValue(facing, Direction.WEST));
        t.setBlock(dynamic, PowerGridCatenary.DYNAMIC_SPEED_SIGN.get().defaultBlockState().setValue(facing, Direction.WEST));
        BlockPos supply = source(t, new BlockPos(3, 1, 10), 120);
        power(t, supply, machine);
        power(t, supply, indicator);
        power(t, supply, dynamic);
        t.runAfterDelay(4, () -> {
            aim(t, machine, new BlockPos(6, 1, 6));
            link(t, player, indicator, machine);
            link(t, player, machine, dynamic);
        });
        t.runAtTickTime(70, () -> {
            PointMachineBlockEntity points = t.getBlockEntity(machine);
            var junction = points.junction();
            if (junction == null) {
                var target = points.edgePoint;
                var location = target.hasValidTrack() ? target.determineGraphLocation() : null;
                String nodes = "";
                if (location != null) {
                    var first = location.graph.locateNode(location.edge.getFirst());
                    var second = location.graph.locateNode(location.edge.getSecond());
                    nodes = location.edge.getFirst() + " (" + (first == null ? "-" : location.graph.getConnectionsFrom(first).size()) + ") "
                            + location.edge.getSecond() + " (" + (second == null ? "-" : location.graph.getConnectionsFrom(second).size()) + ")";
                    for (var node : location.graph.getNodes()) {
                        var n = location.graph.locateNode(node);
                        if (n != null && location.graph.getConnectionsFrom(n).size() > 2)
                            nodes += " fork at " + node;
                    }
                }
                System.out.println("POINTS debug: valid " + target.hasValidTrack() + ", track " + target.getGlobalPosition() + ", location " + location + ", " + nodes);
            }
            t.assertTrue(junction != null, "the machine finds no fork");
            System.out.printf("POINTS normal: %s, normal way %s, other way %s, indicator %s%n", points.route(), junction.normal().route(),
                    junction.reverse().route(), t.getBlockState(indicator).getValue(RouteIndicatorBlock.ROUTE));
            t.assertTrue(junction.normal().route() == Route.STRAIGHT && junction.reverse().route() == Route.RIGHT,
                    "the ways are " + junction.normal().route() + " and " + junction.reverse().route());
            t.assertTrue(open(junction, true) && !open(junction, false), "set normal, the ways open are straight " + open(junction, true) + ", branch " + open(junction, false));
            t.assertTrue(t.getBlockState(indicator).getValue(RouteIndicatorBlock.ROUTE) == Route.STRAIGHT, "the indicator does not show straight on");
            // A driver who steers to the right goes straight on all the same, and a scheduled train finds no route there.
            t.assertTrue(goes(junction, TravellingPoint.SteerDirection.RIGHT) == Route.STRAIGHT, "steering right it goes " + goes(junction, TravellingPoint.SteerDirection.RIGHT));
            t.assertTrue(!((DynamicSpeedSignBlockEntity) t.getBlockEntity(dynamic)).reduced(), "the dynamic sign is reduced");
            t.setBlock(machine.east(), Blocks.REDSTONE_BLOCK);
        });
        t.runAtTickTime(80, () -> {
            PointMachineBlockEntity points = t.getBlockEntity(machine);
            var junction = points.junction();
            // Throwing: the old way is still the open one, and the screen is dark.
            t.assertTrue(points.moving() && open(junction, true) && !open(junction, false), "while it throws the ways are wrong");
            t.assertTrue(t.getBlockState(indicator).getValue(RouteIndicatorBlock.ROUTE) == Route.OFF, "the indicator is not dark while it throws");
        });
        t.runAtTickTime(140, () -> {
            PointMachineBlockEntity points = t.getBlockEntity(machine);
            var junction = points.junction();
            System.out.printf("POINTS reverse: %s, straight open %s, branch open %s, indicator %s, dynamic %s%n", points.route(), open(junction, true),
                    open(junction, false), t.getBlockState(indicator).getValue(RouteIndicatorBlock.ROUTE), ((DynamicSpeedSignBlockEntity) t.getBlockEntity(dynamic)).shown());
            t.assertTrue(points.position() == Route.Setting.REVERSE && !points.moving(), "the machine did not go over");
            t.assertTrue(!open(junction, true) && open(junction, false), "set reverse, the ways open are straight " + open(junction, true) + ", branch " + open(junction, false));
            t.assertTrue(t.getBlockState(indicator).getValue(RouteIndicatorBlock.ROUTE) == Route.RIGHT, "the indicator does not show the right");
            t.assertTrue(goes(junction, TravellingPoint.SteerDirection.NONE) == Route.RIGHT && goes(junction, TravellingPoint.SteerDirection.LEFT) == Route.RIGHT,
                    "not steering it goes " + goes(junction, TravellingPoint.SteerDirection.NONE));
            t.assertTrue(((DynamicSpeedSignBlockEntity) t.getBlockEntity(dynamic)).reduced(), "the dynamic sign is not reduced");
            // Without power it stays where it is, whatever it is asked.
            volts(t, supply, 0);
            t.setBlock(machine.east(), Blocks.AIR);
        });
        t.runAtTickTime(220, () -> {
            PointMachineBlockEntity points = t.getBlockEntity(machine);
            t.assertTrue(points.position() == Route.Setting.REVERSE && !open(points.junction(), true), "without power it moved");
            t.assertTrue(t.getBlockState(indicator).getValue(RouteIndicatorBlock.ROUTE) == Route.OFF, "the dark indicator shows something");
            t.succeed();
        });
    }

    /** Where a bogey of Create that comes from the trunk goes on, steered by hand as a driver does. */
    private static Route goes(com.clau.catenary.interlocking.Junction junction, TravellingPoint.SteerDirection steer) {
        var graph = junction.graph();
        var trunk = graph.getConnectionsFrom(junction.trunk()).get(junction.fork());
        var point = new TravellingPoint(junction.trunk(), junction.fork(), trunk, Math.max(0, trunk.getLength() - 2), false);
        point.travel(graph, 5, point.steer(steer, new Vec3(0, 1, 0)));
        if (point.node1 != junction.fork())
            return Route.OFF;
        return point.node2 == junction.normal().next() ? junction.normal().route() : point.node2 == junction.reverse().next() ? junction.reverse().route() : Route.OFF;
    }

    /** Whether a train coming from the trunk can go on to the straight way, or to the branch. */
    private static boolean open(com.clau.catenary.interlocking.Junction junction, boolean straight) {
        var graph = junction.graph();
        var trunk = graph.getConnectionsFrom(junction.trunk()).get(junction.fork());
        var way = junction.normal().route() == Route.STRAIGHT == straight ? junction.normal() : junction.reverse();
        return trunk.canTravelTo(graph.getConnectionsFrom(junction.fork()).get(way.next()));
    }

    /**
     * The antenna goes over a balise linked to a speed sign, the way it looks and the other way; the EVC takes the limit
     * from the first, warns and brakes over it, trips at a balise of stop, and does nothing when isolated.
     */
    @GameTest(template = "line", timeoutTicks = 240, batch = "evc")
    public static void onboard(GameTestHelper t) {
        straightTrack(t);
        var player = t.makeMockPlayer(GameType.CREATIVE);
        var facing = HorizontalElectricBlock.HORIZONTAL_FACING;
        BlockPos sign = new BlockPos(10, 2, 6), balise = new BlockPos(10, 1, 6), other = new BlockPos(20, 1, 6);
        BlockPos evc = new BlockPos(30, 1, 8), dmi = new BlockPos(31, 1, 8), antenna = new BlockPos(29, 1, 8);
        t.setBlock(sign, PowerGridCatenary.SPEED_SIGN.get().defaultBlockState().setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, Direction.WEST));
        t.setBlock(balise, PowerGridCatenary.FIXED_BALISE.get().defaultBlockState().setValue(facing, Direction.WEST));
        t.setBlock(other, PowerGridCatenary.FIXED_BALISE.get().defaultBlockState().setValue(facing, Direction.WEST));
        t.setBlock(evc, PowerGridCatenary.EVC.get());
        t.setBlock(dmi, PowerGridCatenary.DMI.get());
        t.setBlock(antenna, PowerGridCatenary.BALISE_ANTENNA.get());
        t.runAfterDelay(2, () -> {
            aim(t, balise, new BlockPos(balise.getX(), 1, TRACK_Z));
            aim(t, other, new BlockPos(other.getX(), 1, TRACK_Z));
            link(t, player, balise, sign);
            link(t, player, antenna, evc);
            link(t, player, dmi, evc);
            edit(t, other, tag -> tag.putInt("Speed", 2));
        });
        t.runAtTickTime(40, () -> {
            AntennaBlockEntity reader = t.getBlockEntity(antenna);
            EvcBlockEntity unit = t.getBlockEntity(evc);
            BaliseBlockEntity first = t.getBlockEntity(balise), second = t.getBlockEntity(other);
            t.assertTrue(first.spot() != null && second.spot() != null, "the balises are on no track");
            t.assertTrue(((com.clau.catenary.onboard.DmiBlockEntity) t.getBlockEntity(dmi)).evc() == unit, "the screen is not linked");
            Vec3 way = first.facing().normalize();
            // Over the second one the wrong way: nothing; over the first one its way: 80 km/h, enforced.
            reader.sweep(second.spot().add(way.scale(1.5)).add(0, 1, 0), second.spot().subtract(way.scale(1.5)).add(0, 1, 0));
            t.assertTrue(unit.permitted() == 0, "read the wrong way, the limit is " + unit.permitted());
            reader.sweep(first.spot().subtract(way.scale(1.5)).add(0, 1, 0), first.spot().add(way.scale(1.5)).add(0, 1, 0));
            System.out.printf("EVC after the balise: %s, permitted %s, enforced %s; facing %s; ahead %s; shown %s%n", unit.mode(), unit.permitted(), unit.enforced(),
                    first.facing(), com.clau.catenary.onboard.LookAhead.from(first), unit.shown());
            t.assertTrue(unit.permitted() == 80 && unit.enforced() == 80, "the limit is " + unit.permitted() + ", enforced " + unit.enforced());
            unit.supervise(84);
            t.assertTrue(unit.warning() && !unit.braking(), "at 84 km/h: warning " + unit.warning() + ", braking " + unit.braking());
            unit.supervise(90);
            t.assertTrue(unit.braking() && t.getLevel().getBestNeighborSignal(t.absolutePos(evc.north())) > 0, "at 90 km/h it does not brake");
            unit.supervise(79);
            t.assertTrue(!unit.braking(), "under the limit it still brakes");
            unit.take(new Telegram(Telegram.Kind.SPEED, 40, false));
            unit.supervise(90);
            t.assertTrue(unit.permitted() == 40 && unit.enforced() < 0 && !unit.braking(), "an informing balise is enforced");
            unit.take(new Telegram(Telegram.Kind.STOP, 0));
            unit.supervise(20);
            t.assertTrue(unit.mode() == EvcBlockEntity.Mode.TR && unit.braking(), "past a stop it does not trip");
            for (int i = 0; i < EvcBlockEntity.STANDSTILL; i++)
                unit.supervise(0);
            t.assertTrue(unit.mode() == EvcBlockEntity.Mode.UN && !unit.braking() && unit.permitted() == EvcBlockEntity.RELEASE,
                    "after standing still: " + unit.mode() + ", " + unit.permitted());
            edit(t, evc, tag -> tag.putString("Switch", "ISOLATED"));
        });
        t.runAtTickTime(50, () -> {
            EvcBlockEntity unit = t.getBlockEntity(evc);
            unit.take(new Telegram(Telegram.Kind.STOP, 0));
            unit.supervise(100);
            t.assertTrue(unit.mode() == EvcBlockEntity.Mode.IS && !unit.braking(), "isolated it still acts: " + unit.mode());
            edit(t, evc, tag -> tag.putString("Switch", "IN_SERVICE"));
            // Further on: a balise of 30 km/h, and a light signal with no power, so at stop.
            t.setBlock(new BlockPos(4, 1, 6), PowerGridCatenary.FIXED_BALISE.get().defaultBlockState().setValue(facing, Direction.WEST));
            t.setBlock(new BlockPos(1, 1, 6), PowerGridCatenary.LINE_SIGNAL.get().defaultBlockState().setValue(facing, Direction.WEST));
        });
        t.runAtTickTime(54, () -> {
            aim(t, new BlockPos(4, 1, 6), new BlockPos(4, 1, TRACK_Z));
            edit(t, new BlockPos(4, 1, 6), tag -> tag.putInt("Speed", 5));
            aim(t, new BlockPos(1, 1, 6), new BlockPos(1, 1, TRACK_Z));
        });
        t.runAtTickTime(80, () -> {
            EvcBlockEntity unit = t.getBlockEntity(evc);
            BaliseBlockEntity first = t.getBlockEntity(balise);
            var ahead = com.clau.catenary.onboard.LookAhead.from(first);
            System.out.println("LOOK AHEAD from the first balise: " + ahead);
            var slow = ahead.stream().filter(x -> x.kind() == com.clau.catenary.onboard.LookAhead.Kind.BALISE).findFirst();
            t.assertTrue(slow.isPresent() && Math.abs(slow.get().distance() - 6) < 1, "the balise ahead is not seen: " + ahead);
            t.assertTrue(ahead.stream().anyMatch(x -> x.kind() == com.clau.catenary.onboard.LookAhead.Kind.SIGNAL), "the signal ahead is not seen: " + ahead);
            unit.take(new Telegram(Telegram.Kind.CLEAR, 0));
            unit.take(new Telegram(Telegram.Kind.SPEED, 80), ahead);
            unit.supervise(50);
            var shown = unit.shown();
            int next = ((BaliseBlockEntity) t.getBlockEntity(new BlockPos(4, 1, 6))).telegram().speed();
            System.out.printf("CURVE: permitted %s, enforced %s (curve to %s at %.1f: %.1f), shown %s%n", unit.permitted(), unit.enforced(),
                    next, slow.get().distance(), EvcBlockEntity.curve(next, slow.get().distance()), shown);
            t.assertTrue(shown.nextLimit() == next && shown.signal() == Aspect.OFF.ordinal() && shown.target() == 0, "the screen shows " + shown);
            // The signal at stop 9 blocks on rules: the curve to it is lower than the one to the limit, down to the creep speed.
            t.assertTrue(unit.lineLimit() == 80 && unit.permitted() == EvcBlockEntity.CREEP && unit.enforced() == EvcBlockEntity.CREEP,
                    "permitted " + unit.permitted() + ", enforced " + unit.enforced());
            t.assertTrue(unit.braking(), "at 50 km/h, so near a signal at stop, it does not brake");
            t.assertTrue(Math.abs(EvcBlockEntity.curve(0, 100) - 42.6) < 0.5 && EvcBlockEntity.curve(80, 0) == 80, "curve " + EvcBlockEntity.curve(0, 100));
            t.succeed();
        });
    }
}
