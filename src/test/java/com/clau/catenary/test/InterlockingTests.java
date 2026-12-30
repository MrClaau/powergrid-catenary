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
            // Blades are only drawn where their rails can be left out: not on the track of another mod.
            t.assertTrue(points.blades().none(), "it has blades on a track that is not ours");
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

    /**
     * The same fork laid with the track of this mod. To Create it is a track like its own, so the machine finds the
     * fork; and here it has blades: it tells which rails of the track they stand for, on the pieces of the straight
     * way and on the curve. Then the sleepers: a block gives one piece its look, a second click carries it along the
     * track and over the curve, and it is forgotten with the piece.
     */
    @GameTest(template = "curve", timeoutTicks = 200, batch = "railway")
    public static void railwayTrack(GameTestHelper t) {
        var level = t.getLevel();
        for (int x = 0; x < 48; x++)
            for (int z = 0; z < 48; z++)
                t.setBlock(x, 0, z, Blocks.STONE);
        var player = t.makeMockPlayer(GameType.CREATIVE);
        var line = new CurveLine(level, player);
        line.trackId = "powergrid_catenary:railway_track";
        Vec3 east = new Vec3(1, 0, 0), south = new Vec3(0, 0, 1);
        BlockPos start = t.absolutePos(new BlockPos(1, 1, 6));
        line.track(start, 1, 0, 30, TrackShape.XO);
        BlockPos fork = start.east(12), branchEnd = fork.offset(15, 0, 15);
        line.track(branchEnd, 0, 1, 10, TrackShape.ZO);
        line.curve(fork, east, branchEnd, south, false);
        var facing = HorizontalElectricBlock.HORIZONTAL_FACING;
        BlockPos machine = new BlockPos(6, 1, 8);
        t.setBlock(machine, PowerGridCatenary.POINT_MACHINE.get().defaultBlockState().setValue(facing, Direction.NORTH));
        power(t, source(t, new BlockPos(3, 1, 10), 120), machine);
        t.runAfterDelay(4, () -> aim(t, machine, new BlockPos(6, 1, 6)));
        var ours = PowerGridCatenary.RAILWAY_TRACK.get();
        t.assertTrue(ours.defaultBlockState().is(net.minecraft.tags.BlockTags.create(net.minecraft.resources.ResourceLocation.parse("create:tracks"))), "it is not in the tag of tracks");
        t.assertTrue(com.simibubi.create.content.trains.track.TrackMaterial.fromItem(ours.asItem()) == com.clau.catenary.track.Railway.TRACK, "its item is not of its kind of track");
        t.assertTrue(com.simibubi.create.AllBlockEntityTypes.TRACK.get().isValid(ours.defaultBlockState()), "the block entity of tracks does not take it");
        t.runAtTickTime(70, () -> {
            PointMachineBlockEntity points = t.getBlockEntity(machine);
            t.assertTrue(points.junction() != null, "the machine finds no fork on our track");
            var blades = points.blades();
            System.out.printf("RAILWAY blades: heel %.2f side %d normal %.2f reverse %.2f pieces %s turns %s%n", blades.heel(), blades.side(), blades.normal(), blades.reverse(),
                    blades.pieces(), blades.turns());
            t.assertTrue(!blades.none() && blades.side() == 1, "no blades, or to the wrong side: " + blades.side());
            t.assertTrue(blades.heel() >= 3 && blades.normal() >= blades.heel() && blades.reverse() >= blades.heel(), "the blades are too short");
            // Going east the branch leaves to the south, the higher z: the straight way gives up its rail on that side.
            t.assertTrue(blades.pieces().size() >= 3 && blades.pieces().stream().allMatch(piece -> piece.rails() == 2 && level.getBlockState(piece.pos()).is(ours)),
                    "the pieces of the straight way are " + blades.pieces());
            t.assertTrue(blades.turns().size() == 1 && blades.turns().getFirst().pieces() >= 6 && !blades.turns().getFirst().right(), "the curve is " + blades.turns());
            var turn = blades.turns().getFirst();
            // Past the blades the two inner rails cross: both are left out there for the frog, and the curve has no
            // sleepers of its own while they would lie over those of the straight way.
            var shape = points.turnout();
            System.out.printf("RAILWAY frog: main %.2f..%.2f branch %.2f..%.2f, long sleepers to %.2f, the curve %s without %d sleepers; %s%n", blades.mainFrom(), blades.mainTo(),
                    blades.branchFrom(), blades.branchTo(), blades.bearers(), turn.spans(), turn.ties(), shape == null ? null : shape.frog);
            t.assertTrue(blades.frog() && shape != null && shape.frog != null && shape.mainIsNormal && shape.side == 1, "no frog");
            t.assertTrue(blades.mainFrom() >= blades.normal() - 0.01 && blades.mainTo() > shape.frog.endMain() - 0.01 && blades.branchTo() > shape.frog.end() - 0.01, "the frog is not covered");
            t.assertTrue(shape.frog.throat() < shape.frog.nose() && shape.frog.nose() < shape.frog.end() && shape.frog.end() - shape.frog.throat() < 4, "the frog is " + shape.frog);
            t.assertTrue(turn.spans().size() == 4 && turn.spans().get(2) >= turn.spans().get(1) && turn.ties() >= 6, "the curve is " + turn);
            t.assertTrue(blades.bearers() > 3 && blades.bearers() < 9, "the long sleepers reach " + blades.bearers());
            var curve = com.clau.catenary.track.Sleepers.Curve.of(turn.forkEnd(), turn.farEnd());
            t.assertTrue(level.getBlockEntity(turn.forkEnd()) instanceof com.simibubi.create.content.trains.track.TrackBlockEntity track && track.getConnections().containsKey(turn.farEnd()),
                    "no curve between " + turn.forkEnd() + " and " + turn.farEnd());

            var planks = Blocks.OAK_PLANKS.defaultBlockState();
            BlockPos piece = start.east(3);
            t.assertTrue(com.clau.catenary.track.Sleepers.fits(Blocks.OAK_PLANKS) && !com.clau.catenary.track.Sleepers.fits(Blocks.OAK_SLAB)
                    && !com.clau.catenary.track.Sleepers.fits(Blocks.CHEST) && !com.clau.catenary.track.Sleepers.fits(ours), "the wrong blocks fit");
            int one = com.clau.catenary.track.Sleepers.paint(level, piece, planks);
            t.assertTrue(one == 1 && com.clau.catenary.track.Sleepers.at(level, piece) == planks && com.clau.catenary.track.Sleepers.at(level, piece.east()) == null,
                    "one click changed " + one);
            int many = com.clau.catenary.track.Sleepers.paint(level, piece, planks);
            System.out.printf("RAILWAY sleepers: the second click changed %d, the curve is %s%n", many, com.clau.catenary.track.Sleepers.of(level, curve));
            t.assertTrue(many >= 29 && com.clau.catenary.track.Sleepers.at(level, start.east(29)) == planks && com.clau.catenary.track.Sleepers.at(level, start) == planks,
                    "the second click changed " + many);
            t.assertTrue(com.clau.catenary.track.Sleepers.of(level, curve) == planks && com.clau.catenary.track.Sleepers.at(level, branchEnd.south(3)) == planks,
                    "it did not go over the curve");
            // With nothing in hand to give, an axe takes one back.
            t.assertTrue(com.clau.catenary.track.Sleepers.paint(level, piece.east(2), null) == 1 && com.clau.catenary.track.Sleepers.at(level, piece.east(2)) == null, "it was not taken back");
            // The click itself, as a player gives it: a whole block dresses the piece, a slab is none of ours, an axe takes it back.
            var clicker = t.makeMockPlayer(net.minecraft.world.level.GameType.CREATIVE);
            BlockPos clicked = piece.east(2);
            var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(clicked), net.minecraft.core.Direction.UP, clicked, false);
            var bricks = Blocks.STONE_BRICKS.defaultBlockState();
            clicker.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(Blocks.STONE_BRICKS));
            var answer = level.getBlockState(clicked).useItemOn(clicker.getMainHandItem(), level, clicker, net.minecraft.world.InteractionHand.MAIN_HAND, hit);
            t.assertTrue(answer.consumesAction() && com.clau.catenary.track.Sleepers.at(level, clicked) == bricks, "a click with a block: " + answer);
            clicker.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, new net.minecraft.world.item.ItemStack(Blocks.OAK_PLANKS));
            level.getBlockState(clicked).useItemOn(clicker.getOffhandItem(), level, clicker, net.minecraft.world.InteractionHand.OFF_HAND, hit);
            clicker.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(Blocks.OAK_SLAB));
            level.getBlockState(clicked).useItemOn(clicker.getMainHandItem(), level, clicker, net.minecraft.world.InteractionHand.MAIN_HAND, hit);
            t.assertTrue(com.clau.catenary.track.Sleepers.at(level, clicked) == bricks, "the other hand or a slab changed it");
            clicker.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_AXE));
            answer = level.getBlockState(clicked).useItemOn(clicker.getMainHandItem(), level, clicker, net.minecraft.world.InteractionHand.MAIN_HAND, hit);
            t.assertTrue(answer.consumesAction() && com.clau.catenary.track.Sleepers.at(level, clicked) == null, "a click with an axe: " + answer);
            System.out.println("RAILWAY clicks: block, other hand, slab and axe as they should");
            level.removeBlock(start.east(29), false);
            t.assertTrue(com.clau.catenary.track.Sleepers.at(level, start.east(29)) == null, "it was kept after the piece was gone");
            t.succeed();
        });
    }

    /**
     * A stretch laid in one go, far longer than Create lays its own, that climbs all the way: with our track the two
     * clicks may be 128 blocks apart and the whole of it is the slope, so it is a gentle one. With the key held it is
     * the short steep one of Create, and the track of Create does not reach at all.
     */
    /**
     * A switch stand of Steam 'n' Rails by a fork of our track, if that mod is there. It is aimed at the last piece of
     * the trunk, looking at the fork, which is where that mod wants it. We find the fork it works and the shape of its
     * switch, with blades as a point machine of ours has, and which way it is set to follows the stand.
     */
    @GameTest(template = "curve", timeoutTicks = 200, batch = "otherswitch")
    public static void otherSwitch(GameTestHelper t) {
        var stands = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getOptional(net.minecraft.resources.ResourceLocation.parse("railways:track_switch_andesite"));
        if (stands.isEmpty()) {
            System.out.println("OTHER switch: Steam 'n' Rails is not here, nothing to try");
            t.succeed();
            return;
        }
        var level = t.getLevel();
        for (int x = 0; x < 48; x++)
            for (int z = 0; z < 48; z++)
                t.setBlock(x, 0, z, Blocks.STONE);
        var player = t.makeMockPlayer(GameType.CREATIVE);
        var line = new CurveLine(level, player);
        line.trackId = "powergrid_catenary:railway_track";
        Vec3 east = new Vec3(1, 0, 0), south = new Vec3(0, 0, 1);
        BlockPos start = t.absolutePos(new BlockPos(1, 1, 6));
        line.track(start, 1, 0, 30, TrackShape.XO);
        BlockPos fork = start.east(12), branchEnd = fork.offset(15, 0, 15);
        line.track(branchEnd, 0, 1, 10, TrackShape.ZO);
        line.curve(fork, east, branchEnd, south, false);
        // Create begins the curve eight pieces after the one it was laid from, to make it wider: the fork is there.
        // Two stands: one where it works the fork, and one some pieces back along the trunk, where it works nothing.
        BlockPos stand = new BlockPos(OTHER_AIM, 1, 8), far = new BlockPos(12, 1, 8);
        t.setBlock(stand, stands.get());
        t.setBlock(far, stands.get());
        t.runAfterDelay(4, () -> {
            for (BlockPos each : java.util.List.of(stand, far))
                edit(t, each, tag -> {
                    tag.put("TargetTrack", NbtUtils.writeBlockPos(new BlockPos(0, 0, -2)));
                    tag.putBoolean("TargetDirection", OTHER_POSITIVE);
                });
        });
        t.runAtTickTime(60, () -> {
            com.simibubi.create.foundation.blockEntity.SmartBlockEntity block = t.getBlockEntity(stand), other = t.getBlockEntity(far);
            com.clau.catenary.interlocking.Junction junction = com.clau.catenary.interlocking.OtherSwitches.junction(block);
            t.assertTrue(junction != null, "no fork is found for the stand");
            t.assertTrue(junction.normal().route() == Route.STRAIGHT && junction.reverse().route() == Route.RIGHT, "its ways are " + junction.normal().route() + " and " + junction.reverse().route());
            var shape = com.clau.catenary.interlocking.TurnoutLines.of(level, junction, block.getBlockPos());
            var blades = shape.blades();
            t.assertTrue(!blades.none() && blades.side() == 1 && blades.frog() && blades.pieces().size() >= 3 && blades.turns().size() == 1,
                    "the switch of the stand is " + blades);
            // The same switch as a point machine of ours would have there, wherever the two are measured from.
            var ours = com.clau.catenary.interlocking.TurnoutLines.of(level, junction, t.absolutePos(new BlockPos(6, 1, 8))).blades();
            t.assertTrue(ours.pieces().equals(blades.pieces()) && ours.turns().equals(blades.turns()) && ours.side() == blades.side()
                    && Math.abs(ours.heel() - blades.heel()) < 1e-3 && Math.abs(ours.mainTo() - blades.mainTo()) < 1e-3, "measured from elsewhere it is " + ours + ", not " + blades);
            t.assertTrue(com.clau.catenary.interlocking.OtherSwitches.setting(block, junction) == Route.Setting.NORMAL,
                    "at first the stand is set to " + com.clau.catenary.interlocking.OtherSwitches.setting(block, junction));
            t.assertTrue(otherThrow(block, "REVERSE_RIGHT"), "the stand does not take the way to the right");
            t.assertTrue(com.clau.catenary.interlocking.OtherSwitches.setting(block, junction) == Route.Setting.REVERSE,
                    "thrown to the right the stand is set to " + com.clau.catenary.interlocking.OtherSwitches.setting(block, junction));
            t.assertTrue(otherThrow(block, "NORMAL") && com.clau.catenary.interlocking.OtherSwitches.setting(block, junction) == Route.Setting.NORMAL, "it does not go back");
            // The one aimed back along the trunk has the same fork ahead, or a place of Create's own before it: either
            // way that mod does not work the fork from there, and neither is it found for it.
            com.clau.catenary.interlocking.Junction none = com.clau.catenary.interlocking.OtherSwitches.junction(other);
            t.assertTrue(none == null, "a stand eight pieces from the fork works it: " + none);
            System.out.printf("OTHER switch: the stand works the fork at %s, the one farther back works none; blades %s%n", junction.position(), blades);
            t.succeed();
        });
    }

    /**
     * The piece of the trunk a stand of that mod is aimed at to work the fork of the test: the last one before it. And
     * which way along it: as a signal of Create, a stand for the trains that go towards the higher x looks the other way.
     */
    private static final int OTHER_AIM = 20;
    private static final boolean OTHER_POSITIVE = false;

    /** Sets a stand of Steam 'n' Rails as its lever would, asking by name: none of its classes is known here. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    static boolean otherThrow(com.simibubi.create.foundation.blockEntity.SmartBlockEntity stand, String to) {
        try {
            Object point = stand.getBehaviour(com.simibubi.create.content.trains.track.TrackTargetingBehaviour.TYPE).getEdgePoint();
            Class<?> states = Class.forName("com.railwayteam.railways.content.switches.TrackSwitchBlock$SwitchState", true, stand.getClass().getClassLoader());
            return (Boolean) point.getClass().getMethod("setSwitchState", states).invoke(point, Enum.valueOf((Class) states, to));
        } catch (ReflectiveOperationException | RuntimeException e) {
            System.out.println("OTHER switch: cannot throw it: " + e);
            return false;
        }
    }

    @GameTest(template = "curve", timeoutTicks = 100, batch = "railwaylong")
    public static void railwayLong(GameTestHelper t) {
        var level = t.getLevel();
        var player = t.makeMockPlayer(GameType.CREATIVE);
        Vec3 east = new Vec3(1, 0, 0);
        BlockPos low = t.absolutePos(new BlockPos(1, 30, 6)), high = low.offset(110, 10, 0);
        java.util.function.BiFunction<String, Boolean, Object[]> lay = (id, key) -> {
            var block = net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.parse(id));
            for (BlockPos end : java.util.List.of(low, high)) {
                level.setBlockAndUpdate(end.below(), Blocks.STONE.defaultBlockState());
                level.setBlockAndUpdate(end, block.defaultBlockState().setValue(com.simibubi.create.content.trains.track.TrackBlock.SHAPE, TrackShape.XO));
            }
            var stack = new net.minecraft.world.item.ItemStack(block, 64);
            t.assertTrue(com.simibubi.create.content.trains.track.TrackBlockItem.select(level, low, east, stack), "cannot start at " + low);
            player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, player.getEyePosition().add(east));
            var info = com.simibubi.create.content.trains.track.TrackPlacement.tryConnect(level, player, high, level.getBlockState(high), stack, false, key);
            try {
                var curve = info.getClass().getDeclaredField("curve");
                curve.setAccessible(true);
                var message = info.getClass().getDeclaredField("message");
                message.setAccessible(true);
                return new Object[]{curve.get(info), message.get(info)};
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            } finally {
                for (int x = -2; x <= 113; x++)
                    for (int y = -1; y <= 11; y++)
                        level.setBlock(low.offset(x, y, 0), Blocks.AIR.defaultBlockState(), 2 | 16);
            }
        };
        // With Create set as it comes: these runs have it set to reach farther, for the tracks of the other tests.
        var reach = com.simibubi.create.infrastructure.config.AllConfigs.server().trains.maxTrackPlacementLength;
        int set = reach.get();
        Object[] create, steep, gentle;
        try {
            reach.set(32);
            create = lay.apply("create:track", false);
            steep = lay.apply("powergrid_catenary:railway_track", true);
            gentle = lay.apply("powergrid_catenary:railway_track", false);
        } finally {
            reach.set(set);
        }
        t.assertTrue(create[0] == null && String.valueOf(create[1]).endsWith("too_far"), "the track of Create reached: " + create[1]);
        t.assertTrue(steep[0] instanceof com.simibubi.create.content.trains.track.BezierConnection && gentle[0] instanceof com.simibubi.create.content.trains.track.BezierConnection,
                "ours did not reach: " + steep[1] + ", " + gentle[1]);
        double[] slopes = new double[2];
        double[] lengths = new double[2];
        for (int k = 0; k < 2; k++) {
            var curve = (com.simibubi.create.content.trains.track.BezierConnection) (k == 0 ? steep : gentle)[0];
            lengths[k] = curve.getLength();
            for (int i = 0; i < 200; i++) {
                Vec3 a = curve.getPosition(i / 200.0), b = curve.getPosition((i + 1) / 200.0);
                slopes[k] = Math.max(slopes[k], Math.abs(b.y - a.y) / Math.max(1e-6, Math.hypot(b.x - a.x, b.z - a.z)));
            }
        }
        System.out.printf("RAILWAY long: 10 up in 110, with the key a curve of %.1f at most 1 in %.1f; without it %.1f, at most 1 in %.1f%n", lengths[0], 1 / slopes[0], lengths[1], 1 / slopes[1]);
        t.assertTrue(lengths[0] < 40 && slopes[0] > 0.4, "with the key it is not the short one: " + lengths[0]);
        t.assertTrue(lengths[1] > 100 && slopes[1] < 0.16, "without it, it is not the long one: " + lengths[1] + " at " + slopes[1]);
        t.succeed();
    }

    /**
     * A curve between two parallel tracks, laid with all the room between the two clicks. Create has a short one cross
     * over at half a right angle with a tight bend at each end; the railway track gives the same two ends the roundest
     * shape that fits. And the track of Create comes out as ever.
     */
    @GameTest(template = "curve", timeoutTicks = 100, batch = "railwaybend")
    public static void railwayBend(GameTestHelper t) {
        var level = t.getLevel();
        var player = t.makeMockPlayer(GameType.CREATIVE);
        BlockPos from = t.absolutePos(new BlockPos(1, 30, 6));
        // How far along, how far across, and whether it runs along z instead of x.
        int[][] cases = {{13, 5, 0}, {14, 5, 0}, {26, 5, 0}, {17, 5, 1}, {9, 2, 0}};
        for (int[] one : cases) {
            boolean z = one[2] == 1;
            Vec3 axis = z ? new Vec3(0, 0, 1) : new Vec3(1, 0, 0);
            BlockPos to = z ? from.offset(one[1], 0, one[0]) : from.offset(one[0], 0, one[1]);
            double[][] bends = new double[2][];
            Vec3[][] ends = new Vec3[2][];
            for (int k = 0; k < 2; k++) {
                var block = net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.parse(k == 0 ? "create:track" : "powergrid_catenary:railway_track"));
                for (BlockPos end : java.util.List.of(from, to)) {
                    level.setBlockAndUpdate(end.below(), Blocks.STONE.defaultBlockState());
                    level.setBlockAndUpdate(end, block.defaultBlockState().setValue(com.simibubi.create.content.trains.track.TrackBlock.SHAPE, z ? TrackShape.ZO : TrackShape.XO));
                }
                var stack = new net.minecraft.world.item.ItemStack(block, 64);
                t.assertTrue(com.simibubi.create.content.trains.track.TrackBlockItem.select(level, from, axis, stack), "cannot start at " + from);
                player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, player.getEyePosition().add(axis));
                // The track of Create uses all the room with the key, and ours without it.
                var info = com.simibubi.create.content.trains.track.TrackPlacement.tryConnect(level, player, to, level.getBlockState(to), stack, false, k == 0);
                com.simibubi.create.content.trains.track.BezierConnection curve;
                Object message;
                try {
                    var field = info.getClass().getDeclaredField("curve");
                    field.setAccessible(true);
                    curve = (com.simibubi.create.content.trains.track.BezierConnection) field.get(info);
                    field = info.getClass().getDeclaredField("message");
                    field.setAccessible(true);
                    message = field.get(info);
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
                t.assertTrue(curve != null && message == null, "no S of " + one[0] + " by " + one[1] + (k == 0 ? " with the track of Create: " : " with ours: ") + message);
                Vec3 first = curve.getPosition(0), last = curve.getPosition(1);
                double along = Math.abs(last.subtract(first).dot(axis)), across = Math.sqrt(Math.max(0, last.subtract(first).lengthSqr() - along * along));
                // The steepest it crosses over, in degrees, and the tightest it bends, as the circle through three points in a row.
                double steep = 0, tight = Double.MAX_VALUE;
                Vec3 before = null, here = first;
                for (int i = 1; i <= 400; i++) {
                    Vec3 next = curve.getPosition(i / 400.0), step = next.subtract(here);
                    double forth = Math.abs(step.dot(axis));
                    steep = Math.max(steep, Math.toDegrees(Math.atan2(Math.sqrt(Math.max(0, step.lengthSqr() - forth * forth)), forth)));
                    if (before != null) {
                        double area = Math.abs((here.x - before.x) * (next.z - before.z) - (here.z - before.z) * (next.x - before.x)) / 2;
                        if (area > 1e-12)
                            tight = Math.min(tight, here.distanceTo(before) * next.distanceTo(here) * next.distanceTo(before) / (4 * area));
                    }
                    before = here;
                    here = next;
                }
                // And how it leaves each end: along the track.
                Vec3 leaves = curve.getPosition(0.002).subtract(first).normalize(), arrives = last.subtract(curve.getPosition(0.998)).normalize();
                t.assertTrue(Math.abs(leaves.dot(axis)) > 0.9999 && Math.abs(arrives.dot(axis)) > 0.9999, "it does not leave its ends along the track");
                double create = across > 1.2 && along / across < 3 ? along - across : Math.hypot(along, across) / 3;
                double ours = com.clau.catenary.track.Shaping.ALONG * along + com.clau.catenary.track.Shaping.ACROSS * across;
                t.assertTrue(Math.abs(curve.getHandleLength() - (k == 0 ? create : ours)) < 1e-6,
                        "the handles of " + (k == 0 ? "the track of Create" : "ours") + " reach " + curve.getHandleLength() + " and not " + (k == 0 ? create : ours));
                if (k == 1) {
                    // When its track is changed for another, as the roller of Steam 'n' Rails does, its shape changes with it.
                    curve.setMaterial(com.simibubi.create.content.trains.track.TrackMaterial.ANDESITE);
                    t.assertTrue(Math.abs(curve.getHandleLength() - create) < 1e-6, "changed for the track of Create it keeps our shape: " + curve.getHandleLength());
                    curve.setMaterial(com.clau.catenary.track.Railway.TRACK);
                    t.assertTrue(Math.abs(curve.getHandleLength() - ours) < 1e-6, "changed back it keeps the shape of Create: " + curve.getHandleLength());
                }
                bends[k] = new double[]{along, across, steep, tight, curve.getLength()};
                ends[k] = new Vec3[]{first, last};
                int reach = Math.max(one[0], one[1]) + 2;
                for (int x = -2; x <= reach; x++)
                    for (int w = -2; w <= reach; w++)
                        for (int y = -1; y <= 1; y++)
                            level.setBlock(from.offset(x, y, w), Blocks.AIR.defaultBlockState(), 2 | 16);
            }
            System.out.printf("RAILWAY bend: %.0f long for %.0f across (%.1f to 1): Create crosses at %.1f degrees and bends to a radius of %.1f; ours at %.1f and %.1f (%.0f%% wider)%n",
                    bends[0][0], bends[0][1], bends[0][0] / bends[0][1], bends[0][2], bends[0][3], bends[1][2], bends[1][3], 100 * (bends[1][3] / bends[0][3] - 1));
            t.assertTrue(ends[0][0].distanceTo(ends[1][0]) < 1e-6 && ends[0][1].distanceTo(ends[1][1]) < 1e-6, "the two do not have the same ends");
            t.assertTrue(bends[1][3] > 1.2 * bends[0][3], "ours is not wider: " + bends[1][3] + " to " + bends[0][3]);
            if (bends[0][0] < 3 * bends[0][1])
                t.assertTrue(bends[0][2] > 44 && bends[1][2] < 40, "a short one: Create at " + bends[0][2] + " degrees, ours at " + bends[1][2]);
        }
        t.succeed();
    }

    /** Where a bogey of Create that comes from the trunk goes on, steered by hand as a driver does. */
    private static Route goes(com.clau.catenary.interlocking.Junction junction, TravellingPoint.SteerDirection steer) {
        var graph = junction.graph();
        var trunk = graph.getConnectionsFrom(junction.trunk()).get(junction.fork());
        // Only just past the fork: Create puts a node on plain track wherever it crosses into another chunk, and the test is
        // built at another place every time, so the next node may be one block on.
        double before = Math.min(2, trunk.getLength());
        var point = new TravellingPoint(junction.trunk(), junction.fork(), trunk, trunk.getLength() - before, false);
        point.travel(graph, before + 0.5, point.steer(steer, new Vec3(0, 1, 0)));
        Route route = point.node1 != junction.fork() ? Route.OFF
                : point.node2 == junction.normal().next() ? junction.normal().route() : point.node2 == junction.reverse().next() ? junction.reverse().route() : Route.OFF;
        if (route == Route.OFF) {
            // Why: what the track is like there, since this has failed now and then.
            StringBuilder ways = new StringBuilder();
            for (var way : graph.getConnectionsFrom(junction.fork()).entrySet())
                ways.append(String.format(" [to %s, %.2f long, turn %s, open %s%s]", way.getKey().getLocation().getLocation(), way.getValue().getLength(), way.getValue().isTurn(),
                        trunk.canTravelTo(way.getValue()), way.getKey() == junction.trunk() ? ", trunk" : way.getKey() == junction.normal().next() ? ", normal" : way.getKey() == junction.reverse().next() ? ", reverse" : ""));
            System.out.printf("POINTS off steering %s: trunk %s to fork %s, %.2f long; the point is from %s to %s at %.2f, blocked %s; ways from the fork:%s%n", steer,
                    junction.trunk().getLocation().getLocation(), junction.fork().getLocation().getLocation(), trunk.getLength(), point.node1.getLocation().getLocation(),
                    point.node2.getLocation().getLocation(), point.position, point.blocked, ways);
        }
        return route;
    }

    /** Whether a train coming from the trunk can go on to the straight way, or to the branch. */
    private static boolean open(com.clau.catenary.interlocking.Junction junction, boolean straight) {
        var graph = junction.graph();
        var trunk = graph.getConnectionsFrom(junction.trunk()).get(junction.fork());
        var way = junction.normal().route() == Route.STRAIGHT == straight ? junction.normal() : junction.reverse();
        return trunk.canTravelTo(graph.getConnectionsFrom(junction.fork()).get(way.next()));
    }

    /** Puts a player somewhere, looking some way: a living thing looks where its head does. */
    private static void stand(net.minecraft.world.entity.player.Player player, double x, double y, double z, float yaw, float pitch) {
        player.moveTo(x, y, z, yaw, pitch);
        player.setYHeadRot(yaw);
        player.yHeadRotO = yaw;
    }

    private static String meterKey(net.minecraft.network.chat.Component said) {
        return said.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents words ? words.getKey() : said.getString();
    }

    /** Which place a reading of the coverage meter is about: its first argument. */
    private static String meterPlace(net.minecraft.network.chat.Component said) {
        return said.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents words && words.getArgs().length > 0
                && words.getArgs()[0] instanceof net.minecraft.network.chat.Component place ? meterKey(place) : "";
    }

    /**
     * The radio and the two switches of the EVC. A radio antenna on the train, joined to the EVC, is heard by the antenna
     * by the track while that one is in reach and has power, and the signal manager the antenna is cabled to has what it
     * heard. With the speed control switched off the EVC enforces no limit and its radio is silent, but it still trips at
     * a stop; with the protection at signals off it is the other way round; with both off it is isolated.
     */
    @GameTest(template = "line", timeoutTicks = 200, batch = "radio")
    public static void radio(GameTestHelper t) {
        var player = t.makeMockPlayer(GameType.CREATIVE);
        BlockPos source = new BlockPos(2, 1, 1), mast = new BlockPos(4, 1, 1), manager = new BlockPos(8, 1, 1);
        BlockPos evc = new BlockPos(12, 1, 8), radio = new BlockPos(13, 1, 8);
        source(t, source, 120);
        t.setBlock(mast, PowerGridCatenary.TRACK_ANTENNA.get());
        t.setBlock(manager, PowerGridCatenary.CABINET.get());
        t.setBlock(evc, PowerGridCatenary.EVC.get());
        t.setBlock(radio, PowerGridCatenary.TRAIN_RADIO.get());
        t.runAfterDelay(2, () -> {
            power(t, source, mast);
            power(t, source, manager);
            t.getLevel().addFreshEntity(HangingWireEntity.create(t.getLevel(), new BlockWireEndpoint(t.absolutePos(mast), com.clau.catenary.radio.TrackAntennaBlock.MANAGER),
                    new BlockWireEndpoint(t.absolutePos(manager), com.clau.catenary.interlocking.CabinetBlock.SIGNALS), new ItemStack(PowerGridCatenary.CONTROL_CABLE.get(), 8), null));
            link(t, player, radio, evc);
        });
        t.runAtTickTime(50, () -> {
            com.clau.catenary.onboard.RadioBlockEntity sender = t.getBlockEntity(radio);
            com.clau.catenary.radio.TrackAntennaBlockEntity antenna = t.getBlockEntity(mast);
            com.clau.catenary.interlocking.CabinetBlockEntity box = t.getBlockEntity(manager);
            EvcBlockEntity unit = t.getBlockEntity(evc);
            var in = com.clau.catenary.onboard.EvcSwitch.IN_SERVICE;
            var out = com.clau.catenary.onboard.EvcSwitch.ISOLATED;
            t.assertTrue(sender.evc() == unit, "the radio is not linked to the EVC");
            t.assertTrue(antenna.powered() && box.antennas().contains(antenna), "the antenna has power " + antenna.powered() + ", the manager has " + box.antennas());
            // It is three blocks wide and two high: the five others are there, and each knows where the foot is.
            Direction looks = antenna.getBlockState().getValue(org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock.HORIZONTAL_FACING);
            for (var part : com.clau.catenary.radio.TrackAntennaPartBlock.Part.values()) {
                BlockPos at = part.from(antenna.getBlockPos(), looks);
                var there = t.getLevel().getBlockState(at);
                t.assertTrue(there.getBlock() instanceof com.clau.catenary.radio.TrackAntennaPartBlock
                        && com.clau.catenary.radio.TrackAntennaPartBlock.foot(at, there).equals(antenna.getBlockPos()), "no " + part + " of the antenna at " + at + ": " + there);
            }
            Vec3 here = Vec3.atCenterOf(t.absolutePos(mast));
            t.assertTrue(com.clau.catenary.radio.Radio.hearing(t.getLevel(), here.add(com.clau.catenary.radio.Radio.RANGE - 2, 0, 0)).contains(antenna)
                    && !com.clau.catenary.radio.Radio.hearing(t.getLevel(), here.add(com.clau.catenary.radio.Radio.RANGE + 2, 0, 0)).contains(antenna), "its reach is not " + com.clau.catenary.radio.Radio.RANGE);
            t.assertTrue(com.clau.catenary.radio.Radio.RANGE == 128, "the reach is " + com.clau.catenary.radio.Radio.RANGE);
            // The coverage meter. In reach it names this antenna and how far it is; out of reach, the nearest one.
            var near = com.clau.catenary.radio.Radio.coverage(t.getLevel(), here.add(20, 0, 0));
            t.assertTrue(near.best() == antenna && Math.abs(near.distanceTo(antenna) - 20) < 0.01 && near.nearest() == null, "20 blocks away the meter has " + near);
            t.assertTrue(meterKey(com.clau.catenary.radio.CoverageMeterItem.coverage(near, "powergrid_catenary.meter.here")).equals("powergrid_catenary.meter.covered"),
                    "20 blocks away the meter says " + com.clau.catenary.radio.CoverageMeterItem.coverage(near, "powergrid_catenary.meter.here"));
            var far = com.clau.catenary.radio.Radio.coverage(t.getLevel(), here.add(com.clau.catenary.radio.Radio.RANGE + 30, 0, 0));
            t.assertTrue(far.best() == null && antenna.getBlockPos().equals(far.nearest()) && Math.abs(far.distance() - com.clau.catenary.radio.Radio.RANGE - 30) < 0.01,
                    "30 blocks out of reach the meter has " + far);
            t.assertTrue(meterKey(com.clau.catenary.radio.CoverageMeterItem.coverage(far, "powergrid_catenary.meter.here")).equals("powergrid_catenary.meter.far"),
                    "out of reach the meter says " + com.clau.catenary.radio.CoverageMeterItem.coverage(far, "powergrid_catenary.meter.here"));
            // Pointed at the antenna by the track it tells how that one is, from any of its six blocks.
            t.assertTrue(antenna.wired() && meterKey(com.clau.catenary.radio.CoverageMeterItem.antenna(antenna)).equals("powergrid_catenary.meter.antenna.ok"),
                    "the meter says of the antenna: " + com.clau.catenary.radio.CoverageMeterItem.antenna(antenna));
            for (BlockPos aim : java.util.List.of(antenna.getBlockPos(), com.clau.catenary.radio.TrackAntennaPartBlock.Part.RIGHT_TOP.from(antenna.getBlockPos(), looks))) {
                Vec3 target = Vec3.atCenterOf(aim);
                for (int side = -1; side <= 1; side += 2) {
                    // From close by: the antenna stands at the edge of the test, and farther out there is another one.
                    stand(player, target.x + side * 1.2 * looks.getStepX(), target.y - player.getEyeHeight(), target.z + side * 1.2 * looks.getStepZ(),
                            looks.toYRot() + (side > 0 ? 180 : 0), 0);
                    var read = com.clau.catenary.radio.CoverageMeterItem.reading(player);
                    t.assertTrue(meterKey(read).equals("powergrid_catenary.meter.antenna.ok"), "looking at " + aim + " from side " + side + " the meter says " + read);
                }
            }
            // Pointed at the antenna of a train: whether that place is heard. Pointed at nothing: where its bearer stands.
            Vec3 onTrain = Vec3.atCenterOf(t.absolutePos(radio));
            stand(player, onTrain.x, onTrain.y + 2 - player.getEyeHeight(), onTrain.z, 0, 90);
            var ofTrain = com.clau.catenary.radio.CoverageMeterItem.reading(player);
            t.assertTrue(meterKey(ofTrain).equals("powergrid_catenary.meter.covered") && meterPlace(ofTrain).equals("powergrid_catenary.meter.train"), "looking at the antenna of the train: " + ofTrain);
            stand(player, onTrain.x, onTrain.y + 6, onTrain.z, 0, -90);
            var ofHere = com.clau.catenary.radio.CoverageMeterItem.reading(player);
            t.assertTrue(meterKey(ofHere).equals("powergrid_catenary.meter.covered") && meterPlace(ofHere).equals("powergrid_catenary.meter.here"), "looking at the sky: " + ofHere);
            System.out.println("RADIO meter: " + ofTrain.getString() + " | " + ofHere.getString());
            unit.take(new Telegram(Telegram.Kind.SPEED, 40));
            unit.supervise(37);
            t.assertTrue(sender.tell() >= 1 && unit.heardBy() >= 1, "in reach it is not heard");
            var heard = antenna.heard();
            System.out.println("RADIO heard " + heard);
            t.assertTrue(heard.size() == 1 && Math.abs(heard.getFirst().speed() - 37) < 0.01 && heard.getFirst().permitted() == 40 && heard.getFirst().enforced() == 40
                    && heard.getFirst().mode().equals("UN") && !heard.getFirst().braking(), "it heard " + heard);
            unit.supervise(60);
            t.assertTrue(unit.braking(), "over the limit it does not brake");
            // Without the speed control: no limit, a silent radio, and still a trip at a stop.
            unit.set(in, out);
            unit.take(new Telegram(Telegram.Kind.SPEED, 40));
            unit.supervise(100);
            t.assertTrue(!unit.braking() && unit.enforced() < 0 && unit.permitted() == 0 && unit.mode() == EvcBlockEntity.Mode.UN,
                    "without speed control: braking " + unit.braking() + ", enforced " + unit.enforced() + ", permitted " + unit.permitted() + ", " + unit.mode());
            t.assertTrue(sender.tell() == -1, "without speed control its radio still tells");
            unit.take(new Telegram(Telegram.Kind.STOP, 0));
            unit.supervise(20);
            t.assertTrue(unit.mode() == EvcBlockEntity.Mode.TR && unit.braking(), "without speed control it does not trip at a stop: " + unit.mode());
            // Without the protection at signals: the trip is gone and a stop does nothing, but the limit is enforced.
            unit.set(out, in);
            t.assertTrue(unit.mode() == EvcBlockEntity.Mode.UN, "switching the signals off leaves it " + unit.mode());
            unit.take(new Telegram(Telegram.Kind.STOP, 0));
            unit.take(new Telegram(Telegram.Kind.CAUTION, 0));
            unit.take(new Telegram(Telegram.Kind.SPEED, 40));
            unit.supervise(30);
            t.assertTrue(unit.mode() == EvcBlockEntity.Mode.UN && !unit.braking() && unit.permitted() == 40 && unit.enforced() == 40,
                    "without signals: " + unit.mode() + ", braking " + unit.braking() + ", permitted " + unit.permitted() + ", enforced " + unit.enforced());
            unit.supervise(60);
            t.assertTrue(unit.braking() && sender.tell() >= 1, "without signals it does not keep the limit, or is silent");
            unit.set(out, out);
            unit.supervise(100);
            t.assertTrue(unit.mode() == EvcBlockEntity.Mode.IS && !unit.braking() && sender.tell() == -1, "with both off it is " + unit.mode());
            unit.set(in, in);
            // What it has is kept over a save: one switch off and the other on.
            unit.set(in, out);
            edit(t, evc, tag -> {
            });
            t.assertTrue(unit.signalling() && !unit.speedControl(), "the switches are not kept");
            unit.set(in, in);
            t.assertTrue(sender.tell() >= 1, "back in service it is not heard");
            volts(t, source, 0);
        });
        t.runAtTickTime(80, () -> {
            com.clau.catenary.onboard.RadioBlockEntity sender = t.getBlockEntity(radio);
            com.clau.catenary.radio.TrackAntennaBlockEntity antenna = t.getBlockEntity(mast);
            t.assertTrue(!antenna.powered() && sender.tell() == 0 && antenna.heard().isEmpty(), "an antenna without power hears: " + antenna.heard());
            var dead = com.clau.catenary.radio.Radio.coverage(t.getLevel(), Vec3.atCenterOf(antenna.getBlockPos()).add(10, 0, 0));
            t.assertTrue(dead.best() == null && antenna.getBlockPos().equals(dead.nearest())
                            && meterKey(com.clau.catenary.radio.CoverageMeterItem.coverage(dead, "powergrid_catenary.meter.here")).equals("powergrid_catenary.meter.dead")
                            && meterKey(com.clau.catenary.radio.CoverageMeterItem.antenna(antenna)).equals("powergrid_catenary.meter.antenna.no_power"),
                    "by an antenna without power the meter has " + dead + " and says " + com.clau.catenary.radio.CoverageMeterItem.antenna(antenna));
            // Breaking one of its panels takes the whole antenna.
            Direction looks = antenna.getBlockState().getValue(org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock.HORIZONTAL_FACING);
            BlockPos foot = antenna.getBlockPos();
            t.getLevel().destroyBlock(com.clau.catenary.radio.TrackAntennaPartBlock.Part.RIGHT_TOP.from(foot, looks), false);
            t.assertTrue(t.getLevel().getBlockState(foot).isAir(), "breaking a panel leaves the foot: " + t.getLevel().getBlockState(foot));
            for (var part : com.clau.catenary.radio.TrackAntennaPartBlock.Part.values())
                t.assertTrue(t.getLevel().getBlockState(part.from(foot, looks)).isAir(), "breaking a panel leaves its " + part);
            t.assertTrue(com.clau.catenary.radio.Radio.hearing(t.getLevel(), Vec3.atCenterOf(foot)).isEmpty(), "a broken antenna still hears");
            t.succeed();
        });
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
            // As a box that was isolated before it had two switches is read: both are off.
            edit(t, evc, tag -> tag.putString("Switch", "ISOLATED"));
        });
        t.runAtTickTime(50, () -> {
            EvcBlockEntity unit = t.getBlockEntity(evc);
            unit.take(new Telegram(Telegram.Kind.STOP, 0));
            unit.supervise(100);
            t.assertTrue(unit.mode() == EvcBlockEntity.Mode.IS && !unit.braking(), "isolated it still acts: " + unit.mode());
            unit.set(com.clau.catenary.onboard.EvcSwitch.IN_SERVICE, com.clau.catenary.onboard.EvcSwitch.IN_SERVICE);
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

    private static void cable(GameTestHelper t, BlockPos a, int ta, BlockPos b, int tb) {
        t.getLevel().addFreshEntity(HangingWireEntity.create(t.getLevel(), new BlockWireEndpoint(t.absolutePos(a), ta),
                new BlockWireEndpoint(t.absolutePos(b), tb), new ItemStack(PowerGridCatenary.CONTROL_CABLE.get(), 8), null));
    }

    /** Whether the yellow terminal of a signal is on the cable of a signal manager, however that cable gets there. */
    private static boolean reaches(GameTestHelper t, BlockPos manager, BlockPos signal) {
        for (var joined : com.clau.catenary.control.ControlNetworks.joined(t.getLevel(), t.absolutePos(manager), com.clau.catenary.interlocking.CabinetBlock.SIGNALS))
            if (joined.block().getBlockPos().equals(t.absolutePos(signal)) && joined.terminal() == com.clau.catenary.signal.LineSignalBlock.MANAGER)
                return true;
        return false;
    }

    /**
     * The radio link between antennas by the track. Two of them on the same frequency, both with power, carry the
     * control cable of one on from the other: a signal cabled through a concentrator to the first belongs to the signal
     * manager that the second is cabled to. With no frequency, on different ones, or with one of them dead, they do not.
     */
    @GameTest(template = "line", timeoutTicks = 300, batch = "radiolink")
    public static void radioLink(GameTestHelper t) {
        BlockPos source = new BlockPos(1, 1, 1), spare = new BlockPos(1, 1, 8), near = new BlockPos(4, 1, 8), far = new BlockPos(10, 1, 1);
        BlockPos manager = new BlockPos(13, 1, 1), signal = new BlockPos(9, 1, 8), box = new BlockPos(7, 1, 7);
        var iron = new ItemStack(net.minecraft.world.item.Items.IRON_INGOT);
        var redstone = new ItemStack(net.minecraft.world.item.Items.REDSTONE);
        source(t, source, 120);
        source(t, spare, 120);
        t.setBlock(near, PowerGridCatenary.TRACK_ANTENNA.get());
        t.setBlock(far, PowerGridCatenary.TRACK_ANTENNA.get());
        t.setBlock(manager, PowerGridCatenary.CABINET.get());
        t.setBlock(signal, PowerGridCatenary.LINE_SIGNAL.get());
        t.setBlock(box, PowerGridCatenary.CONCENTRATOR.get());
        t.runAfterDelay(2, () -> {
            power(t, spare, near);
            power(t, source, far);
            power(t, source, manager);
            power(t, source, signal);
            cable(t, signal, com.clau.catenary.signal.LineSignalBlock.MANAGER, box, 3);
            cable(t, box, com.clau.catenary.control.ConcentratorBlock.TRUNK, near, com.clau.catenary.radio.TrackAntennaBlock.MANAGER);
            cable(t, far, com.clau.catenary.radio.TrackAntennaBlock.MANAGER, manager, com.clau.catenary.interlocking.CabinetBlock.SIGNALS);
        });
        // With no frequency they do not talk: the signal hangs from its concentrator and its antenna, and from nothing else.
        t.runAtTickTime(40, () -> {
            com.clau.catenary.radio.TrackAntennaBlockEntity a = t.getBlockEntity(near), b = t.getBlockEntity(far);
            com.clau.catenary.interlocking.CabinetBlockEntity cabinet = t.getBlockEntity(manager);
            com.clau.catenary.control.ConcentratorBlockEntity hub = t.getBlockEntity(box);
            t.assertTrue(a.powered() && b.powered(), "the antennas have power: " + a.powered() + ", " + b.powered());
            t.assertTrue(!a.tuned() && com.clau.catenary.radio.Radio.peers(a).isEmpty() && a.linked() == 0, "with no frequency it talks to " + com.clau.catenary.radio.Radio.peers(a));
            t.assertTrue(meterKey(a.linkLine()).equals("powergrid_catenary.radio.link.untuned"), "with no frequency it says " + a.linkLine());
            t.assertTrue(!reaches(t, manager, signal) && !cabinet.signals().contains(t.absolutePos(signal)), "with no frequency the manager has " + cabinet.signals());
            t.assertTrue(hub.signals() == 1 && !hub.managed(), "the concentrator has " + hub.signals() + " signals, a manager " + hub.managed());
            t.assertTrue(!a.wired() && b.wired(), "a manager: the near one " + a.wired() + ", the far one " + b.wired());
            a.tune(iron, redstone);
            b.tune(iron, redstone);
        });
        // On the same two items they do, and the manager has the signal, the two antennas and what they hear.
        t.runAtTickTime(80, () -> {
            com.clau.catenary.radio.TrackAntennaBlockEntity a = t.getBlockEntity(near), b = t.getBlockEntity(far);
            com.clau.catenary.interlocking.CabinetBlockEntity cabinet = t.getBlockEntity(manager);
            com.clau.catenary.control.ConcentratorBlockEntity hub = t.getBlockEntity(box);
            t.assertTrue(a.tuned() && a.sameFrequency(b) && com.clau.catenary.radio.Radio.peers(a).equals(java.util.List.of(b)) && a.linked() == 1 && b.linked() == 1,
                    "on the same frequency it talks to " + com.clau.catenary.radio.Radio.peers(a) + ", linked " + a.linked() + " and " + b.linked());
            t.assertTrue(meterKey(a.linkLine()).equals("powergrid_catenary.radio.link.one"), "linked it says " + a.linkLine());
            t.assertTrue(reaches(t, manager, signal) && cabinet.signals().contains(t.absolutePos(signal)), "linked, the manager has " + cabinet.signals());
            t.assertTrue(cabinet.antennas().contains(a) && cabinet.antennas().contains(b), "linked, the manager has the antennas " + cabinet.antennas());
            t.assertTrue(hub.managed() && a.wired() && !a.awaiting(), "linked: the concentrator has a manager " + hub.managed() + ", the near antenna " + a.wired());
            // The same two items the other way round are another frequency, as on a redstone link.
            b.tune(redstone, iron);
        });
        t.runAtTickTime(120, () -> {
            com.clau.catenary.radio.TrackAntennaBlockEntity a = t.getBlockEntity(near), b = t.getBlockEntity(far);
            t.assertTrue(!a.sameFrequency(b) && com.clau.catenary.radio.Radio.peers(a).isEmpty() && a.linked() == 0 && !reaches(t, manager, signal) && !a.wired(),
                    "on another frequency it talks to " + com.clau.catenary.radio.Radio.peers(a) + ", and the signal is on the cable " + reaches(t, manager, signal));
            t.assertTrue(meterKey(a.linkLine()).equals("powergrid_catenary.radio.link.alone"), "alone it says " + a.linkLine());
            b.tune(iron, redstone);
        });
        // An antenna without power neither talks nor is talked to.
        t.runAtTickTime(160, () -> {
            t.assertTrue(reaches(t, manager, signal), "back on its frequency the signal is not on the cable");
            volts(t, spare, 0);
        });
        t.runAtTickTime(200, () -> {
            com.clau.catenary.radio.TrackAntennaBlockEntity a = t.getBlockEntity(near), b = t.getBlockEntity(far);
            t.assertTrue(!a.powered() && b.powered() && com.clau.catenary.radio.Radio.peers(b).isEmpty() && com.clau.catenary.radio.Radio.peers(a).isEmpty() && !reaches(t, manager, signal),
                    "without power: " + a.powered() + ", the other talks to " + com.clau.catenary.radio.Radio.peers(b));
            volts(t, spare, 120);
        });
        t.runAtTickTime(240, () -> {
            t.assertTrue(reaches(t, manager, signal), "with power again the signal is not on the cable");
            // 128 blocks, foot to foot.
            BlockPos here = t.absolutePos(near);
            t.assertTrue(com.clau.catenary.radio.Radio.LINK == 128 && com.clau.catenary.radio.Radio.inLink(here, here.east(128)) && !com.clau.catenary.radio.Radio.inLink(here, here.east(129))
                    && com.clau.catenary.radio.Radio.inLink(here, here.offset(90, 0, 90)) && !com.clau.catenary.radio.Radio.inLink(here, here.offset(91, 0, 91)), "the antennas talk at " + com.clau.catenary.radio.Radio.LINK);
            t.succeed();
        });
    }

    /**
     * Antennas by the track as repeaters. Three of them on one frequency, each within reach of the next but the first
     * and the last 240 blocks apart: a signal cabled to the first belongs to the signal manager that the last is cabled
     * to, as long as the one in the middle is on their frequency and has power. They stand one above the other, which
     * counts as far as along the ground does.
     */
    @GameTest(template = "line", timeoutTicks = 300, batch = "radiolink")
    public static void radioRelay(GameTestHelper t) {
        int up = 120;
        BlockPos low = new BlockPos(1, 1, 8), near = new BlockPos(4, 1, 8), signal = new BlockPos(9, 1, 8), box = new BlockPos(7, 1, 7);
        BlockPos half = new BlockPos(1, 1 + up, 8), mid = new BlockPos(4, 1 + up, 8);
        BlockPos high = new BlockPos(1, 1 + 2 * up, 1), far = new BlockPos(10, 1 + 2 * up, 1), manager = new BlockPos(13, 1 + 2 * up, 1);
        var gold = new ItemStack(net.minecraft.world.item.Items.GOLD_INGOT);
        var diamond = new ItemStack(net.minecraft.world.item.Items.DIAMOND);
        for (BlockPos source : new BlockPos[]{low, half, high})
            source(t, source, 120);
        for (BlockPos antenna : new BlockPos[]{near, mid, far})
            t.setBlock(antenna, PowerGridCatenary.TRACK_ANTENNA.get());
        t.setBlock(manager, PowerGridCatenary.CABINET.get());
        t.setBlock(signal, PowerGridCatenary.LINE_SIGNAL.get());
        t.setBlock(box, PowerGridCatenary.CONCENTRATOR.get());
        t.runAfterDelay(2, () -> {
            power(t, low, near);
            power(t, low, signal);
            power(t, half, mid);
            power(t, high, far);
            power(t, high, manager);
            cable(t, signal, com.clau.catenary.signal.LineSignalBlock.MANAGER, box, 3);
            cable(t, box, com.clau.catenary.control.ConcentratorBlock.TRUNK, near, com.clau.catenary.radio.TrackAntennaBlock.MANAGER);
            cable(t, far, com.clau.catenary.radio.TrackAntennaBlock.MANAGER, manager, com.clau.catenary.interlocking.CabinetBlock.SIGNALS);
        });
        // The two at the ends are on one frequency, but too far from each other to talk.
        t.runAtTickTime(40, () -> {
            com.clau.catenary.radio.TrackAntennaBlockEntity a = t.getBlockEntity(near), b = t.getBlockEntity(mid), c = t.getBlockEntity(far);
            t.assertTrue(a.powered() && b.powered() && c.powered(), "the antennas have power: " + a.powered() + ", " + b.powered() + ", " + c.powered());
            t.assertTrue(!com.clau.catenary.radio.Radio.inLink(a.getBlockPos(), c.getBlockPos()) && com.clau.catenary.radio.Radio.inLink(a.getBlockPos(), b.getBlockPos())
                    && com.clau.catenary.radio.Radio.inLink(b.getBlockPos(), c.getBlockPos()), "the antennas do not stand as they should");
            a.tune(gold, diamond);
            c.tune(gold, diamond);
        });
        t.runAtTickTime(80, () -> {
            com.clau.catenary.radio.TrackAntennaBlockEntity a = t.getBlockEntity(near), b = t.getBlockEntity(mid), c = t.getBlockEntity(far);
            com.clau.catenary.interlocking.CabinetBlockEntity cabinet = t.getBlockEntity(manager);
            t.assertTrue(a.sameFrequency(c) && com.clau.catenary.radio.Radio.peers(a).isEmpty() && com.clau.catenary.radio.Radio.peers(c).isEmpty(),
                    "240 blocks apart they talk: " + com.clau.catenary.radio.Radio.peers(a));
            t.assertTrue(!reaches(t, manager, signal) && !cabinet.signals().contains(t.absolutePos(signal)), "with no antenna between them the manager has " + cabinet.signals());
            b.tune(gold, diamond);
        });
        // With the one in the middle on their frequency the link goes from one to the next, and the manager has the signal.
        t.runAtTickTime(120, () -> {
            com.clau.catenary.radio.TrackAntennaBlockEntity a = t.getBlockEntity(near), b = t.getBlockEntity(mid), c = t.getBlockEntity(far);
            com.clau.catenary.interlocking.CabinetBlockEntity cabinet = t.getBlockEntity(manager);
            t.assertTrue(com.clau.catenary.radio.Radio.peers(a).equals(java.util.List.of(b)) && com.clau.catenary.radio.Radio.peers(c).equals(java.util.List.of(b))
                    && com.clau.catenary.radio.Radio.peers(b).size() == 2, "the one in the middle talks to " + com.clau.catenary.radio.Radio.peers(b));
            t.assertTrue(reaches(t, manager, signal) && cabinet.signals().contains(t.absolutePos(signal)), "over the repeater the manager has " + cabinet.signals());
            t.assertTrue(cabinet.antennas().contains(a) && cabinet.antennas().contains(b) && cabinet.antennas().contains(c), "over the repeater the manager has the antennas " + cabinet.antennas());
            t.assertTrue(a.wired() && b.wired() && c.wired(), "a manager: " + a.wired() + ", " + b.wired() + ", " + c.wired());
            volts(t, half, 0);
        });
        // Without power in the middle the two ends are cut off from each other again.
        t.runAtTickTime(160, () -> {
            com.clau.catenary.radio.TrackAntennaBlockEntity b = t.getBlockEntity(mid);
            t.assertTrue(!b.powered() && !reaches(t, manager, signal), "with the repeater dead the signal is on the cable: " + reaches(t, manager, signal));
            volts(t, half, 120);
        });
        t.runAtTickTime(200, () -> {
            t.assertTrue(reaches(t, manager, signal), "with the repeater back the signal is not on the cable");
            // What stands above the test is not cleared with it.
            for (BlockPos pos : new BlockPos[]{manager.above(), manager, far, mid, half, high})
                t.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR);
            for (BlockPos pos : new BlockPos[]{mid, far})
                t.getLevel().getEntitiesOfClass(net.minecraft.world.entity.Entity.class, new net.minecraft.world.phys.AABB(t.absolutePos(pos)).inflate(16),
                        e -> !(e instanceof net.minecraft.world.entity.player.Player)).forEach(net.minecraft.world.entity.Entity::discard);
            t.succeed();
        });
    }

    /**
     * The signal concentrator: what is cabled to any of its nine terminals is on one cable, also from one concentrator
     * to the next, and it tells what hangs from it.
     */
    @GameTest(template = "line", timeoutTicks = 100, batch = "radiolink")
    public static void concentrator(GameTestHelper t) {
        BlockPos source = new BlockPos(1, 1, 1), manager = new BlockPos(3, 1, 1), first = new BlockPos(6, 1, 1), second = new BlockPos(6, 1, 8);
        BlockPos here = new BlockPos(9, 1, 1), there = new BlockPos(9, 1, 8), alone = new BlockPos(12, 1, 8);
        source(t, source, 120);
        t.setBlock(manager, PowerGridCatenary.CABINET.get());
        for (BlockPos box : new BlockPos[]{first, second, alone})
            t.setBlock(box, PowerGridCatenary.CONCENTRATOR.get());
        t.setBlock(here, PowerGridCatenary.LINE_SIGNAL.get());
        t.setBlock(there, PowerGridCatenary.LINE_SIGNAL.get());
        t.runAfterDelay(2, () -> {
            power(t, source, manager);
            power(t, source, here);
            power(t, source, there);
            int yellow = com.clau.catenary.signal.LineSignalBlock.MANAGER, trunk = com.clau.catenary.control.ConcentratorBlock.TRUNK;
            cable(t, here, yellow, first, 1);
            cable(t, there, yellow, second, 8);
            cable(t, second, trunk, first, 6);
            cable(t, first, trunk, manager, com.clau.catenary.interlocking.CabinetBlock.SIGNALS);
        });
        t.runAtTickTime(50, () -> {
            com.clau.catenary.interlocking.CabinetBlockEntity cabinet = t.getBlockEntity(manager);
            com.clau.catenary.control.ConcentratorBlockEntity a = t.getBlockEntity(first), b = t.getBlockEntity(second), c = t.getBlockEntity(alone);
            t.assertTrue(reaches(t, manager, here) && reaches(t, manager, there), "on the cable of the manager: " + reaches(t, manager, here) + ", " + reaches(t, manager, there));
            t.assertTrue(cabinet.signals().contains(t.absolutePos(here)) && cabinet.signals().contains(t.absolutePos(there)), "the manager has " + cabinet.signals());
            t.assertTrue(a.signals() == 2 && a.managed() && b.signals() == 2 && b.managed(), "the concentrators have " + a.signals() + " and " + b.signals() + " signals");
            t.assertTrue(c.signals() == 0 && !c.managed(), "the one with nothing cabled has " + c.signals() + " signals");
            t.assertTrue(com.clau.catenary.control.ConcentratorBlock.INPUTS == 8 && a.controlTerminals().length == 9, "it has " + a.controlTerminals().length + " terminals");
            t.succeed();
        });
    }
}
