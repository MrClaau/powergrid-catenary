package com.clau.catenary.test;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.contact.ContactWire;
import com.clau.catenary.contact.Frame;
import com.lycoris.loconautics.content.controls.panel.PanelHost;
import com.lycoris.loconautics.content.quadrant.QuadrantSlot;
import com.lycoris.loconautics.content.controls.panelgauge.GaugeBlockEntity;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import com.clau.catenary.pantograph.PantographBlockEntity;
import com.clau.catenary.rail.RailContactBlockEntity;
import com.clau.catenary.support.CantileverBlock;
import com.clau.catenary.support.Stagger;
import com.clau.catenary.transformer.RoofTransformerBlockEntity;
import org.patryk3211.powergrid.collections.ModdedDataComponents;
import org.patryk3211.powergrid.electricity.wire.WireConnection;
import com.lycoris.loconautics.content.controls.ControlBlocks;
import com.lycoris.loconautics.content.controls.panelgauge.GaugeBlockItem;
import com.lycoris.loconautics.content.controls.panelgauge.GaugeMetric;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.trains.track.ITrackBlock;
import com.simibubi.create.content.trains.track.TrackBlock;
import com.simibubi.create.content.trains.track.TrackShape;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.patryk3211.powergrid.collections.ModdedBlocks;
import org.patryk3211.powergrid.collections.ModdedItems;
import org.patryk3211.powergrid.electricity.GlobalElectricNetworks;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.creative.CreativeSourceBlockEntity;
import org.patryk3211.powergrid.electricity.resistor.ResistorBlockEntity;
import org.patryk3211.powergrid.electricity.transformer.TransformerBlockEntity;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;
import org.patryk3211.powergrid.electricity.wire.HangingWireEntity;

import java.util.ArrayList;
import java.util.List;

/** A 20 V source feeds a 40 block line from its western end. The numbers are small so that losses in the line show. */
@GameTestHolder(PowerGridCatenary.ID)
@PrefixGameTestTemplate(false)
public class CatenaryTests {
    private static final float VOLTS = 20;
    private static final double LOAD = 0.2;
    private static final float FEEDER = 0.001f;
    private static final double CONTACT = 0.02;
    private static final double RAIL = 0.0002;
    private static final BlockPos SOURCE = new BlockPos(0, 1, 0);
    private static final BlockPos BOND = new BlockPos(1, 1, 2);
    private static final int[] SUPPORTS = {1, 21, 41};
    private static final int Z = 4;

    /** For the demo camera. */
    static volatile Vec3 watch;
    static volatile int done;

    private static BlockPos support(int i) {
        return new BlockPos(SUPPORTS[i], 7, Z);
    }

    private static void join(GameTestHelper t, BlockPos a, int ta, BlockPos b, int tb, float r) {
        GlobalElectricNetworks.makeSimpleConnection(t.getLevel(), new BlockWireEndpoint(a, ta), new BlockWireEndpoint(b, tb), r);
    }

    private static List<HangingWireEntity> buildLine(GameTestHelper t) {
        for (int x = 0; x < 46; x++)
            for (int z = 0; z < 9; z++)
                t.setBlock(x, 0, z, Blocks.STONE);
        for (int x = 0; x < 46; x++)
            t.setBlock(x, 1, Z, AllBlocks.TRACK.getDefaultState().setValue(TrackBlock.SHAPE, TrackShape.XO));
        for (int i = 0; i < SUPPORTS.length; i++) {
            t.setBlock(support(i).above(), Blocks.STONE);
            t.setBlock(support(i), ModdedBlocks.HEAVY_WIRE_CONNECTOR.getDefaultState().setValue(BlockStateProperties.FACING, Direction.UP));
        }
        t.setBlock(SOURCE, ModdedBlocks.CREATIVE_VOLTAGE_SOURCE.get());
        // The rails lead to any bond within a kilometre, so also to those that other tests left behind.
        com.clau.catenary.rail.RailBonds.of(t.getLevel()).positions().clear();
        // Beside the sleepers, which reach one block to either side.
        t.setBlock(BOND.south(), PowerGridCatenary.RAIL_BOND.get());
        ((CreativeSourceBlockEntity) t.getBlockEntity(SOURCE)).setValue(VOLTS);
        List<HangingWireEntity> wires = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            var wire = HangingWireEntity.create(t.getLevel(),
                    new BlockWireEndpoint(t.absolutePos(support(i)), 0), new BlockWireEndpoint(t.absolutePos(support(i + 1)), 0),
                    new ItemStack(PowerGridCatenary.CONTACT_WIRE.get(), 10), null);
            t.getLevel().addFreshEntity(wire);
            wires.add(wire);
        }
        join(t, t.absolutePos(SOURCE), 0, t.absolutePos(support(0)), 0, FEEDER);
        join(t, t.absolutePos(SOURCE), 1, t.absolutePos(BOND.south()), 0, FEEDER);
        return wires;
    }

    /** Current by Ohm's law with the pantograph at a world x. */
    private static double expected(GameTestHelper t, List<HangingWireEntity> wires, double x) {
        double west = t.absolutePos(support(0)).getX() + 0.5;
        double along = x - west;
        double line = along / 20 * wires.get(0).getResistance();
        return VOLTS / (LOAD + 2 * FEEDER + line + CONTACT + CONTACT + Math.abs(along) * RAIL);
    }

    @GameTest(template = "line", timeoutTicks = 200, batch = "still")
    public static void stillPantograph(GameTestHelper t) {
        var wires = buildLine(t);
        BlockPos panto = new BlockPos(31, 4, Z);
        BlockPos load = new BlockPos(31, 4, 1);
        BlockPos rail = new BlockPos(31, 2, Z);
        t.setBlock(load.below(), Blocks.STONE);
        t.setBlock(load, ModdedBlocks.CREATIVE_RESISTOR.get());
        t.setBlock(rail, PowerGridCatenary.RAIL_CONTACT.get());
        t.setBlock(panto, PowerGridCatenary.PANTOGRAPH.get().defaultBlockState().setValue(HorizontalElectricBlock.HORIZONTAL_FACING, Direction.EAST));
        ((ResistorBlockEntity) t.getBlockEntity(load)).setValue(LOAD - 2 * FEEDER);
        join(t, t.absolutePos(panto), 0, t.absolutePos(load), 0, FEEDER);
        join(t, t.absolutePos(load), 1, t.absolutePos(rail), 0, FEEDER);
        PantographBlockEntity be = t.getBlockEntity(panto);
        watch = t.absolutePos(panto).getCenter();
        t.runAtTickTime(70, () -> {
            double want = expected(t, wires, t.absolutePos(panto).getX() + 0.5);
            System.out.printf("STILL height=%.3f current=%.3f expected=%.3f wireR=%.5f%n", be.height(1), be.current(), want, wires.get(0).getResistance());
            near(t, be.current(), want, "still current");
            t.setBlock(panto.west(), Blocks.REDSTONE_BLOCK);
        });
        t.runAtTickTime(90, () -> {
            t.assertTrue(!be.isConnected() && be.current() == 0, "redstone should lower it");
            t.setBlock(panto.west(), Blocks.AIR);
        });
        t.runAtTickTime(130, () -> {
            near(t, be.current(), expected(t, wires, t.absolutePos(panto).getX() + 0.5), "current after raising again");
            // A second substation connection beyond the train halves part of the rail's resistance.
            t.setBlock(BOND.south().east(40), PowerGridCatenary.RAIL_BOND.get());
            join(t, t.absolutePos(SOURCE), 1, t.absolutePos(BOND.south().east(40)), 0, FEEDER);
        });
        t.runAtTickTime(160, () -> {
            double west = FEEDER + 30 * RAIL, east = FEEDER + 10 * RAIL;
            double want = VOLTS / (LOAD + FEEDER + 1.5 * wires.get(0).getResistance() + 2 * CONTACT + west * east / (west + east));
            System.out.printf("STILL two bonds current=%.3f expected=%.3f%n", be.current(), want);
            near(t, be.current(), want, "current with two bonds");
            wires.get(1).discard();
        });
        t.runAtTickTime(165, () -> {
            t.assertTrue(!be.isConnected(), "no wire, no contact");
            done++;
            t.succeed();
        });
    }

    @GameTest(template = "line", timeoutTicks = 400, batch = "moving")
    public static void movingTrain(GameTestHelper t) {
        var wires = buildLine(t);
        var level = t.getLevel();
        BlockPos floor = t.absolutePos(new BlockPos(4, 3, Z));
        BlockPos panto = floor.above(), rail = floor.below(), load = floor.west().above();
        level.setBlockAndUpdate(floor, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(floor.west(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(load, ModdedBlocks.CREATIVE_RESISTOR.getDefaultState());
        level.setBlockAndUpdate(rail, PowerGridCatenary.RAIL_CONTACT.get().defaultBlockState());
        level.setBlockAndUpdate(panto, PowerGridCatenary.PANTOGRAPH.get().defaultBlockState()
                .setValue(HorizontalElectricBlock.HORIZONTAL_FACING, Direction.EAST));

        // Ordinary copper wires, hung the way a player would before the train is assembled.
        for (var wire : List.of(
                HangingWireEntity.create(level, new BlockWireEndpoint(panto, 0), new BlockWireEndpoint(load, 0), new ItemStack(ModdedItems.WIRE.get()), FEEDER),
                HangingWireEntity.create(level, new BlockWireEndpoint(load, 1), new BlockWireEndpoint(rail, 0), new ItemStack(ModdedItems.WIRE.get()), FEEDER)))
            level.addFreshEntity(wire);

        ServerSubLevel[] train = new ServerSubLevel[1];
        BlockPos[] offset = new BlockPos[1];
        Vector3d start = new Vector3d();
        int[] samples = {0};
        double[] worst = {0};
        double[] worstLoad = {0};
        double[] range = {1e9, 0};
        t.runAtTickTime(5, () -> {
            var bounds = new BoundingBox3i(floor.getX() - 1, floor.getY() - 1, floor.getZ(), floor.getX(), floor.getY() + 1, floor.getZ());
            train[0] = SubLevelAssemblyHelper.assembleBlocks(level, floor, List.of(floor, floor.west(), load, rail, panto), bounds);
            t.assertTrue(train[0] != null, "train did not assemble");
            start.set(train[0].logicalPose().position());
            // The anchor lands on the centre block of the plot.
            offset[0] = train[0].getPlot().getCenterBlock().subtract(floor);
            BlockPos d = offset[0];
            ((ResistorBlockEntity) level.getBlockEntity(load.offset(d))).setValue(LOAD - 2 * FEEDER);
        });
        t.onEachTick(() -> {
            long tick = t.getTick();
            if (train[0] == null || train[0].isRemoved() || tick > 185)
                return;
            // Wait for the arm, then 0.3 blocks per tick: 6 blocks a second.
            double gone = Math.max(0, Math.min(36, (tick - 60) * 0.3));
            var pose = train[0].logicalPose();
            pose.position().set(start.x + gone, start.y, start.z);
            pose.orientation().set(new Quaterniond());
            var pipeline = SubLevelContainer.getContainer(level).physicsSystem().getPipeline();
            pipeline.teleport(train[0], pose.position(), pose.orientation());
            pipeline.resetVelocity(train[0]);
            train[0].updateLastPose();
            watch = panto.getCenter().add(gone, 0, 0);

            var be = (PantographBlockEntity) level.getBlockEntity(panto.offset(offset[0]));
            var railBe = (RailContactBlockEntity) level.getBlockEntity(rail.offset(offset[0]));
            if (tick < 55)
                return;
            t.assertTrue(railBe.isConnected(), "rail contact lost at tick " + tick);
            t.assertTrue(be.isConnected(), "wire lost at tick " + tick + " after " + gone + " blocks");
            double want = expected(t, wires, panto.getX() + 0.5 + gone);
            var loadAt = load.offset(offset[0]);
            double drawn = (new BlockWireEndpoint(loadAt, 0).getNode(level).getVoltage() - new BlockWireEndpoint(loadAt, 1).getNode(level).getVoltage()) / (LOAD - 2 * FEEDER);
            worstLoad[0] = Math.max(worstLoad[0], Math.abs(drawn / want - 1));
            if (tick % 10 == 5)
                System.out.printf("MOVING x=%.1f height=%.3f current=%.3f load=%.3f expected=%.3f%n", gone, be.height(1), be.current(), drawn, want);
            if (Math.abs(be.current() / want - 1) > 0.01)
                System.out.printf("MOVING off at x=%.1f current=%.3f expected=%.3f voltage=%.3f%n", gone, be.current(), want, be.voltage());
            worst[0] = Math.max(worst[0], Math.abs(be.current() / want - 1));
            range[0] = Math.min(range[0], be.current());
            range[1] = Math.max(range[1], be.current());
            samples[0]++;
        });
        t.runAtTickTime(190, () -> {
            System.out.printf("MOVING samples=%d worst error=%.3f%% at load=%.3f%% min=%.2fA max=%.2fA%n", samples[0], worst[0] * 100, worstLoad[0] * 100, range[0], range[1]);
            t.assertTrue(samples[0] > 120 && worst[0] < 0.02, "current strays from Ohm's law by " + worst[0]);
            t.assertTrue(range[1] > range[0] * 1.03, "no voltage drop along the line");
            done++;
            t.succeed();
        });
    }

    /** A transformer substation on Power Grid's side, cantilevers with the double wire, Steam 'n' Rails track and a Loconautics gauge. */
    @GameTest(template = "line", timeoutTicks = 200, batch = "substation")
    public static void substation(GameTestHelper t) {
        var level = t.getLevel();
        TrackBlock oak = (TrackBlock) BuiltInRegistries.BLOCK.get(ResourceLocation.parse("railways:track_oak"));
        for (int x = 0; x < 46; x++) {
            for (int z = 0; z < 9; z++)
                t.setBlock(x, 0, z, Blocks.STONE);
            t.setBlock(x, 1, Z, oak.defaultBlockState().setValue(TrackBlock.SHAPE, TrackShape.XO));
        }
        BlockPos[] arms = new BlockPos[3];
        for (int i = 0; i < 3; i++) {
            arms[i] = new BlockPos(SUPPORTS[i], 7, Z - 2);
            for (int y = 1; y < 10; y++)
                t.setBlock(SUPPORTS[i], y, Z - 3, Blocks.IRON_BLOCK);
            // As a player does it: a click on the side of the post.
            var post = t.absolutePos(arms[i].north());
            var place = new BlockPlaceContext(level, null, InteractionHand.MAIN_HAND, new ItemStack(PowerGridCatenary.CANTILEVER),
                    new BlockHitResult(post.getCenter().add(0, 0, 0.5), Direction.SOUTH, post, false));
            BlockState state = PowerGridCatenary.CANTILEVER.get().getStateForPlacement(place);
            t.assertTrue(state.getValue(CantileverBlock.REACH) == 2, "the arm should find the track 2 blocks out");
            t.setBlock(arms[i], state);
            Vec3 wireAt = new BlockWireEndpoint(t.absolutePos(arms[i]), 0).getExactPosition(level);
            Vec3 track = t.absolutePos(new BlockPos(SUPPORTS[i], 1, Z)).getCenter();
            t.assertTrue(Math.abs(wireAt.x - track.x) < 0.6 && Math.abs(wireAt.z - track.z) < 0.6, "the wire is not over the track: " + wireAt);
        }
        // Strung by hand: a click on one arm and a click on the next.
        Player player = t.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(PowerGridCatenary.CATENARY_WIRE.get(), 64));
        for (int i = 0; i < 2; i++)
            for (int end = 0; end < 2; end++) {
                BlockPos arm = t.absolutePos(arms[i + end]);
                var result = PowerGridCatenary.CANTILEVER.get().onWire(level.getBlockState(arm), click(player, arm));
                t.assertTrue(result.consumesAction(), "the wire was not accepted at arm " + (i + end));
            }
        var spans = level.getEntitiesOfClass(HangingWireEntity.class, new AABB(t.absolutePos(arms[1])).inflate(24));
        System.out.println("SUBSTATION spans=" + spans.size() + " wire left=" + player.getMainHandItem().getCount());
        t.assertTrue(spans.size() == 2 && player.getMainHandItem().getCount() == 44, "two spans of 10 items");
        float perSpan = spans.get(0).getResistance();
        // The substation: 400 V from the network down to 200 V.
        BlockPos transformer = new BlockPos(1, 1, 7), source = new BlockPos(4, 1, 7), bond = new BlockPos(3, 1, Z + 2);
        t.setBlock(source, ModdedBlocks.CREATIVE_VOLTAGE_SOURCE.get());
        t.setBlock(transformer, ModdedBlocks.TRANSFORMER_SMALL.get());
        t.setBlock(bond, PowerGridCatenary.RAIL_BOND.get());
        ((CreativeSourceBlockEntity) t.getBlockEntity(source)).setValue(400);
        TransformerBlockEntity coils = t.getBlockEntity(transformer);
        coils.makePrimary(0, 1, 40, ModdedItems.WIRE.get());
        coils.makeSecondary(2, 3, 20, ModdedItems.WIRE.get());
        join(t, t.absolutePos(source), 0, t.absolutePos(transformer), 0, FEEDER);
        join(t, t.absolutePos(source), 1, t.absolutePos(transformer), 1, FEEDER);
        join(t, t.absolutePos(transformer), 2, t.absolutePos(arms[0]), 0, FEEDER);
        join(t, t.absolutePos(transformer), 3, t.absolutePos(bond), 0, FEEDER);

        BlockPos panto = new BlockPos(31, 4, Z), load = new BlockPos(31, 4, 1), rail = new BlockPos(31, 2, Z);
        t.setBlock(load, ModdedBlocks.CREATIVE_RESISTOR.get());
        t.setBlock(rail, PowerGridCatenary.RAIL_CONTACT.get());
        t.setBlock(panto, PowerGridCatenary.PANTOGRAPH.get().defaultBlockState().setValue(HorizontalElectricBlock.HORIZONTAL_FACING, Direction.EAST));
        ((ResistorBlockEntity) t.getBlockEntity(load)).setValue(20);
        join(t, t.absolutePos(panto), 0, t.absolutePos(load), 0, FEEDER);
        join(t, t.absolutePos(load), 1, t.absolutePos(rail), 0, FEEDER);
        PantographBlockEntity be = t.getBlockEntity(panto);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ControlBlocks.LOCOMOTIVE_GAUGE_ITEM.get()));
        player.getMainHandItem().useOn(click(player, t.absolutePos(panto)));
        t.assertTrue(t.absolutePos(panto).equals(GaugeBlockItem.boundFirebox(player.getMainHandItem()))
                && GaugeBlockItem.boundMetric(player.getMainHandItem()).getSerializedName().equals("catenary_voltage"), "the gauge should bind to the pantograph");
        var group = GaugeMetric.Group.of(be);
        t.assertTrue(group != null && GaugeMetric.valuesOf(group).length == 3, "Loconautics does not know the pantograph");
        GaugeMetric volts = GaugeMetric.defaultFor(group), amps = GaugeMetric.byName("catenary_current"), watts = GaugeMetric.byName("catenary_power");
        float spanR = perSpan;
        t.runAtTickTime(80, () -> {
            double supply = node(t, arms[0], 0) - node(t, bond, 0);
            double want = Math.abs(supply) / (20 + 2 * FEEDER + 1.5 * spanR + 2 * CONTACT + 28 * RAIL);
            System.out.printf("SUBSTATION supply=%.1fV current=%.3fA expected=%.3fA spanR=%.5f gauges: %s (%.2f) %s (%.2f) %s (%.2f)%n", supply, be.current(), want, spanR,
                    volts.read(be), volts.normalized(be), amps.read(be), amps.normalized(be), watts.read(be), watts.normalized(be));
            near(t, Math.abs(supply), 200, "supply after the transformer");
            near(t, Math.abs(be.current()), want, "current from the substation");
            t.assertTrue(Double.parseDouble(volts.read(be).split(" ")[0]) > 190 && volts.normalized(be) > 0.6, "voltmeter " + volts.read(be));
            // Clicks on the gauge itself, the way the server gets them from a player.
            BlockPos panel = new BlockPos(33, 3, 1);
            t.setBlock(panel.below(), Blocks.STONE);
            t.setBlock(panel, ControlBlocks.LOCOMOTIVE_GAUGE.get().defaultBlockState().setValue(BlockStateProperties.ATTACH_FACE, AttachFace.FLOOR));
            GaugeBlockEntity gauges = t.getBlockEntity(panel);
            var clicker = t.makeMockPlayer(GameType.SURVIVAL);
            var hit = new BlockHitResult(t.absolutePos(panel).getBottomCenter(), Direction.UP, t.absolutePos(panel), false);
            var panelState = level.getBlockState(t.absolutePos(panel));
            QuadrantSlot slot = ((PanelHost) panelState.getBlock()).slotFor(gauges, t.absolutePos(panel), panelState, hit.getLocation());
            t.assertTrue(gauges.addGauge(slot, t.absolutePos(panto), volts), "the gauge was not added at " + slot);
            for (double max : new double[]{250, 300, 400}) {
                var event = new PlayerInteractEvent.RightClickBlock(clicker, InteractionHand.MAIN_HAND, t.absolutePos(panel), hit);
                NeoForge.EVENT_BUS.post(event);
                pick(gauges, clicker, hit, max == 250 ? 5 : max == 300 ? 6 : 7);
                System.out.printf("GAUGE click: taken=%s max=%.0f needle=%.3f%n", event.isCanceled(), be.readout().scaleOf("catenary_voltage").full(), volts.normalized(be));
                t.assertTrue(event.isCanceled() && Math.abs(volts.normalized(be) - Math.abs(supply) / max) < 0.02, "the maximum should be " + max);
            }
            var copy = new PantographBlockEntity(be.getBlockPos(), be.getBlockState());
            copy.loadWithComponents(be.saveWithoutMetadata(level.registryAccess()), level.registryAccess());
            t.assertTrue(copy.readout().scaleOf("catenary_voltage").full() == 400, "the maximum should be saved");
            pick(gauges, clicker, hit, 0);
            t.assertTrue(be.readout().scaleOf("catenary_voltage").isAutomatic(), "the first choice should make it automatic");
            clicker.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Blocks.STONE));
            var busy = new PlayerInteractEvent.RightClickBlock(clicker, InteractionHand.MAIN_HAND, t.absolutePos(panel), hit);
            NeoForge.EVENT_BUS.post(busy);
            t.assertTrue(!busy.isCanceled(), "an item in hand has to work as usual");
            ((CreativeSourceBlockEntity) t.getBlockEntity(source)).setValue(0);
        });
        t.runAtTickTime(110, () -> {
            System.out.printf("SUBSTATION dead line: connected=%s %s %s%n", be.isConnected(), volts.read(be), amps.read(be));
            t.assertTrue(be.isConnected() && volts.normalized(be) < 0.01 && amps.normalized(be) < 0.01, "the needles should fall to 0");
            int tracks = 0;
            for (var entry : BuiltInRegistries.BLOCK.entrySet())
                if (entry.getKey().location().getNamespace().equals("railways") && entry.getKey().location().getPath().startsWith("track_")) {
                    boolean known = entry.getValue() instanceof ITrackBlock;
                    if (known)
                        tracks++;
                    else
                        System.out.println("TRACKS not a track: " + entry.getKey().location() + " " + entry.getValue().getClass().getName());
                }
            System.out.println("TRACKS of Steam 'n' Rails recognised: " + tracks);
            t.assertTrue(tracks > 20, "tracks");
            t.succeed();
        });
    }

    /** A turnout into a quarter circle and a straight line that bends off at 45 degrees, followed all the way under the wires. */
    /** Wound by hand for several lines, always for a 250 V motor, next to a small transformer of Power Grid doing the same. */
    @GameTest(template = "line", timeoutTicks = 200, batch = "roof")
    public static void roofTransformer(GameTestHelper t) {
        var level = t.getLevel();
        int[][] coils = {{1000, 80, 20}, {1500, 120, 20}, {3000, 216, 18}, {250, 20, 20}, {1000, 40, 10}, {3000, 216, 18}, {250, 18, 216}};
        BlockPos[] sources = new BlockPos[coils.length], boxes = new BlockPos[coils.length];
        for (int i = 0; i < coils.length; i++) {
            boolean small = i == 4, idle = i == 5;
            BlockPos source = sources[i] = new BlockPos(1 + 6 * i, 1, 1), box = boxes[i] = source.offset(2, 0, 2), load = source.offset(2, 0, 5);
            for (BlockPos pos : new BlockPos[]{source, box, load})
                t.setBlock(pos.below(), Blocks.STONE);
            t.setBlock(source, ModdedBlocks.CREATIVE_VOLTAGE_SOURCE.get());
            ((CreativeSourceBlockEntity) t.getBlockEntity(source)).setValue(coils[i][0]);
            if (small) {
                t.setBlock(box, ModdedBlocks.TRANSFORMER_SMALL.get());
                ((TransformerBlockEntity) t.getBlockEntity(box)).makePrimary(0, 1, coils[i][1], ModdedItems.WIRE.get());
                ((TransformerBlockEntity) t.getBlockEntity(box)).makeSecondary(2, 3, coils[i][2], ModdedItems.WIRE.get());
            } else {
                t.setBlock(box, PowerGridCatenary.ROOF_TRANSFORMER.get().defaultBlockState()
                        .setValue(HorizontalElectricBlock.HORIZONTAL_FACING, Direction.from2DDataValue(i)));
                Player player = t.makeMockPlayer(GameType.SURVIVAL);
                wind(t, player, box, 0, 1, coils[i][1], true);
                wind(t, player, box, 2, 3, 241 - coils[i][1], false);
                wind(t, player, box, 2, 3, coils[i][2], true);
            }
            join(t, t.absolutePos(source), 0, t.absolutePos(box), 0, FEEDER);
            join(t, t.absolutePos(source), 1, t.absolutePos(box), 1, FEEDER);
            if (!small && !idle) {
                t.setBlock(load, ModdedBlocks.CREATIVE_RESISTOR.get());
                ((ResistorBlockEntity) t.getBlockEntity(load)).setValue(i == 6 ? 3600 : 25.6f);
                join(t, t.absolutePos(box), 2, t.absolutePos(load), 0, FEEDER);
                join(t, t.absolutePos(box), 3, t.absolutePos(load), 1, FEEDER);
            }
        }
        // A gauge is bound to the transformer with a click, as to the pantograph.
        Player driver = t.makeMockPlayer(GameType.SURVIVAL);
        driver.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ControlBlocks.LOCOMOTIVE_GAUGE_ITEM.get()));
        driver.getMainHandItem().useOn(click(driver, t.absolutePos(boxes[0])));
        t.assertTrue(t.absolutePos(boxes[0]).equals(GaugeBlockItem.boundFirebox(driver.getMainHandItem()))
                && GaugeBlockItem.boundMetric(driver.getMainHandItem()).getSerializedName().equals("transformer_voltage"), "the gauge should bind to the transformer");
        t.assertTrue(GaugeMetric.valuesOf(GaugeMetric.Group.of(t.getBlockEntity(boxes[0]))).length == 4, "four readings");
        BlockPos panel = new BlockPos(2, 1, 8);
        t.setBlock(panel.below(), Blocks.STONE);
        t.setBlock(panel, ControlBlocks.LOCOMOTIVE_GAUGE.get().defaultBlockState().setValue(BlockStateProperties.ATTACH_FACE, AttachFace.FLOOR));
        t.runAtTickTime(100, () -> {
            for (int i = 0; i < coils.length; i++) {
                if (i != 4) {
                    RoofTransformerBlockEntity source = t.getBlockEntity(boxes[i]);
                    double volts = Math.abs(node(t, boxes[i], 2) - node(t, boxes[i], 3)), amps = i == 5 ? 0 : volts / (i == 6 ? 3600 : 25.6);
                    double[] want = {volts, amps, volts * amps};
                    String[] names = {"voltage", "current", "power", "temperature"}, read = new String[4];
                    for (int k = 0; k < 4; k++) {
                        read[k] = GaugeMetric.byName("transformer_" + names[k]).read(source);
                        double shown = Double.parseDouble(read[k].split(" ")[0]) * (read[k].endsWith("kW") ? 1000 : 1);
                        if (k < 3)
                            t.assertTrue(Math.abs(shown - want[k]) <= Math.max(0.1, want[k] * 0.03), names[k] + " of " + i + " shows " + read[k] + ", it is " + want[k]);
                        else
                            t.assertTrue(shown > 5 && shown < 40, "temperature " + read[k]);
                    }
                    System.out.println("ROOF gauges " + i + ": " + String.join(" | ", read));
                }
            }
            for (String name : new String[]{"transformer_voltage", "transformer_temperature"}) {
                GaugeBlockEntity gauges = t.getBlockEntity(panel);
                var hit = new BlockHitResult(t.absolutePos(panel).getBottomCenter(), Direction.UP, t.absolutePos(panel), false);
                var state = level.getBlockState(t.absolutePos(panel));
                var slot = ((PanelHost) state.getBlock()).slotFor(gauges, t.absolutePos(panel), state, hit.getLocation());
                gauges.removePart(slot);
                t.assertTrue(gauges.addGauge(slot, t.absolutePos(boxes[0]), GaugeMetric.byName(name)), "the gauge was not added");
                driver.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                var event = new PlayerInteractEvent.RightClickBlock(driver, InteractionHand.MAIN_HAND, t.absolutePos(panel), hit);
                NeoForge.EVENT_BUS.post(event);
                t.assertTrue(event.isCanceled() == name.endsWith("voltage"), "click on " + name);
                if (event.isCanceled())
                    pick(gauges, driver, hit, 6);
            }
            t.assertTrue(((RoofTransformerBlockEntity) t.getBlockEntity(boxes[0])).readout().scaleOf("transformer_voltage").full() == 300, "the maximum should be 300 V");
            for (int i = 0; i < coils.length; i++) {
                double out = Math.abs(node(t, boxes[i], 2) - node(t, boxes[i], 3)), in = Math.abs(node(t, boxes[i], 0) - node(t, boxes[i], 1));
                TransformerBlockEntity be = t.getBlockEntity(boxes[i]);
                if (!(be instanceof RoofTransformerBlockEntity roof)) {
                    System.out.printf("ROOF Power Grid small %.0f V %d:%d idle out=%.2f V%n", in, coils[i][1], coils[i][2], out);
                    continue;
                }
                // What the source gives, measured at the first metres of wire, against what gets to the motor.
                double given = in * Math.abs(node(t, sources[i], 0) - node(t, boxes[i], 0)) / FEEDER, used = i == 5 ? 0 : out * out / (i == 6 ? 3600 : 25.6);
                System.out.printf("ROOF %.0f V %d:%d out=%.2f V given=%.1f W used=%.1f W difference=%.1f W shown=%.1f W / %.1f V / %.1f V%n", in, coils[i][1], coils[i][2], out,
                        given, used, given - used, roof.loss(), roof.primaryVoltage(), roof.secondaryVoltage());
                near(t, out, i == 6 ? 3000 : 250, "output of the transformer wound for " + coils[i][0] + " V");
                t.assertTrue(roof.loss() > 0 && roof.loss() < 15, "losses " + roof.loss());
                t.assertTrue(Math.abs(roof.secondaryVoltage() - out) < 0.02 * out, "goggles " + roof.secondaryVoltage());
                var copy = new RoofTransformerBlockEntity(be.getBlockPos(), be.getBlockState());
                copy.loadWithComponents(be.saveWithoutMetadata(level.registryAccess()), level.registryAccess());
                t.assertTrue(copy.getPrimary().getTurns() == coils[i][1] && copy.getSecondary().getTurns() == coils[i][2], "the windings should be saved");
                int wire = 0, block = 0;
                for (ItemStack drop : net.minecraft.world.level.block.Block.getDrops(be.getBlockState(), level, be.getBlockPos(), be))
                    if (drop.is(ModdedItems.WIRE.get()))
                        wire += drop.getCount();
                    else if (drop.is(PowerGridCatenary.ROOF_TRANSFORMER.asItem()))
                        block += drop.getCount();
                t.assertTrue(block == 1 && wire == coils[i][1] + coils[i][2], "it should give everything back: " + block + " and " + wire + " wire");
            }
            t.succeed();
        });
    }

    /** What the menu of the gauge that was hit sends when it closes. */
    private static void pick(GaugeBlockEntity panel, Player player, BlockHitResult hit, int choice) {
        for (var behaviour : panel.getAllBehaviours())
            if (behaviour instanceof com.clau.catenary.gauge.GaugeMenu menu && menu.isActive() && menu.testHit(hit.getLocation()))
                menu.setValueSettings(player, new com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBehaviour.ValueSettings(0, choice), false);
    }

    /** Every combination of signal, inversion and a pantograph lowered by hand. */
    @GameTest(template = "line", timeoutTicks = 200, batch = "redstone")
    public static void redstone(GameTestHelper t) {
        BlockPos panto = new BlockPos(5, 1, 1), lever = panto.east();
        t.setBlock(panto.below(), Blocks.STONE);
        t.setBlock(panto, PowerGridCatenary.PANTOGRAPH.get());
        PantographBlockEntity be = t.getBlockEntity(panto);
        Player player = t.makeMockPlayer(GameType.SURVIVAL);
        Runnable click = () -> t.getBlockState(panto).useWithoutItem(t.getLevel(), player, new BlockHitResult(t.absolutePos(panto).getCenter(), Direction.UP, t.absolutePos(panto), false));
        t.runAtTickTime(40, () -> {
            t.assertTrue(be.isUp() && be.height(1) > 3, "no signal: up, height " + be.height(1));
            t.setBlock(lever, Blocks.REDSTONE_BLOCK);
        });
        t.runAtTickTime(90, () -> {
            t.assertTrue(!be.isUp() && be.height(1) < 0.6, "signal: down, height " + be.height(1));
            click.run();
            be.setInverted(true);
            t.assertTrue(be.isUp(), "inverted with signal: up, even if it was lowered by hand");
            click.run();
            t.assertTrue(!be.isUp(), "a click still lowers it");
            click.run();
        });
        t.runAtTickTime(130, () -> {
            t.assertTrue(be.isUp() && be.height(1) > 3, "inverted, up at " + be.height(1));
            t.setBlock(lever, Blocks.AIR);
        });
        t.runAtTickTime(180, () -> {
            t.assertTrue(!be.isUp() && be.height(1) < 0.6, "inverted without signal: down, height " + be.height(1));
            var copy = new PantographBlockEntity(be.getBlockPos(), be.getBlockState());
            copy.loadWithComponents(be.saveWithoutMetadata(t.getLevel().registryAccess()), t.getLevel().registryAccess());
            t.assertTrue(!copy.isUp(), "the inversion should be saved");
            be.setInverted(false);
            t.assertTrue(be.isUp(), "back to normal without signal: up");
            System.out.println("REDSTONE ok");
            t.succeed();
        });
    }

    /** Far too much load: the gauge has to climb to the end before the transformer is lost. */
    @GameTest(template = "line", timeoutTicks = 400, batch = "heat")
    public static void overload(GameTestHelper t) {
        BlockPos source = new BlockPos(2, 1, 1), box = new BlockPos(5, 1, 1), load = new BlockPos(5, 1, 5);
        for (BlockPos pos : new BlockPos[]{source, box, load})
            t.setBlock(pos.below(), Blocks.STONE);
        t.setBlock(source, ModdedBlocks.CREATIVE_VOLTAGE_SOURCE.get());
        ((CreativeSourceBlockEntity) t.getBlockEntity(source)).setValue(3000);
        t.setBlock(box, PowerGridCatenary.ROOF_TRANSFORMER.get());
        RoofTransformerBlockEntity be = t.getBlockEntity(box);
        be.makePrimary(0, 1, 216, ModdedItems.WIRE.get());
        be.makeSecondary(2, 3, 18, ModdedItems.WIRE.get());
        t.setBlock(load, ModdedBlocks.CREATIVE_RESISTOR.get());
        ((ResistorBlockEntity) t.getBlockEntity(load)).setValue(250f / 120);
        join(t, t.absolutePos(source), 0, t.absolutePos(box), 0, FEEDER);
        join(t, t.absolutePos(source), 1, t.absolutePos(box), 1, FEEDER);
        join(t, t.absolutePos(box), 2, t.absolutePos(load), 0, FEEDER);
        join(t, t.absolutePos(box), 3, t.absolutePos(load), 1, FEEDER);
        GaugeMetric heat = GaugeMetric.byName("transformer_temperature");
        float[] last = new float[1];
        t.onEachTick(() -> {
            if (!t.getBlockState(box).is(PowerGridCatenary.ROOF_TRANSFORMER.get())) {
                System.out.printf("HEAT burnt at tick %d, the needle was at %.2f%n", t.getTick(), last[0]);
                t.assertTrue(last[0] > 0.95, "it burnt with the needle at " + last[0]);
                t.succeed();
                return;
            }
            last[0] = heat.normalized(be);
            if (t.getTick() % 20 == 0)
                System.out.printf("HEAT tick %d %s needle=%.2f %s%n", t.getTick(), heat.read(be), last[0], GaugeMetric.byName("transformer_current").read(be));
        });
    }

    /** A click on a terminal, the turns from the screen, and a click on the other terminal. */
    private static void wind(GameTestHelper t, Player player, BlockPos pos, int from, int to, int turns, boolean fits) {
        var level = t.getLevel();
        BlockPos at = t.absolutePos(pos);
        var block = PowerGridCatenary.ROOF_TRANSFORMER.get();
        player.getInventory().clearContent();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModdedItems.WIRE.get(), 64));
        for (int i = 0; i < 4; i++)
            player.getInventory().add(new ItemStack(ModdedItems.WIRE.get(), 64));
        var state = level.getBlockState(at);
        var first = block.onWire(state, click(player, at, new BlockWireEndpoint(at, from).getExactPosition(level)));
        t.assertTrue(first.consumesAction(), "terminal " + from + " was not found");
        player.getMainHandItem().set(ModdedDataComponents.CONNECTION_DATA.get(), WireConnection.of(at, turns, new BlockWireEndpoint(at, from)));
        var second = block.onWire(state, click(player, at, new BlockWireEndpoint(at, to).getExactPosition(level)));
        t.assertTrue(second.consumesAction() == fits, turns + " turns gave " + second);
        t.assertTrue(player.getInventory().countItem(ModdedItems.WIRE.get()) == 320 - (fits ? turns : 0), "wire left " + player.getInventory().countItem(ModdedItems.WIRE.get()));
    }

    private static UseOnContext click(Player player, BlockPos pos, Vec3 where) {
        return new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(where, Direction.UP, pos, false));
    }

    @GameTest(template = "curve", timeoutTicks = 100, batch = "curve")
    public static void curves(GameTestHelper t) {
        curves(t, true);
    }

    /** The same with the tightest curves, which is how Create lays them unless told otherwise. */
    @GameTest(template = "curve", timeoutTicks = 100, batch = "tight")
    public static void tightCurves(GameTestHelper t) {
        curves(t, false);
    }

    private static void curves(GameTestHelper t, boolean wide) {
        var level = t.getLevel();
        for (int x = 0; x < 48; x++)
            for (int z = 0; z < 48; z++)
                t.setBlock(x, 0, z, Blocks.STONE);
        // An arm saved by version 0.2.0 has to come back as it was.
        var saved = new net.minecraft.nbt.CompoundTag();
        var properties = new net.minecraft.nbt.CompoundTag();
        properties.putString("facing", "west");
        properties.putString("reach", "3");
        saved.putString("Name", "powergrid_catenary:cantilever");
        saved.put("Properties", properties);
        BlockState old = BlockState.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, saved).getOrThrow();
        t.assertTrue(old.getValue(HorizontalElectricBlock.HORIZONTAL_FACING) == Direction.WEST && old.getValue(CantileverBlock.REACH) == 3
                && !old.getValue(CantileverBlock.HALF) && old.getValue(CantileverBlock.TURN) == CantileverBlock.AHEAD && old.getValue(CantileverBlock.STAGGER) == Stagger.NONE, "old arm read as " + old);
        var line = new CurveLine(level, t.makeMockPlayer(GameType.CREATIVE));
        Vec3 east = new Vec3(1, 0, 0), south = new Vec3(0, 0, 1), diagonal = new Vec3(1, 0, 1).normalize();
        BlockPos start = t.absolutePos(new BlockPos(1, 1, 6));
        line.track(start, 1, 0, 22, TrackShape.XO);
        BlockPos turnout = start.east(8), branchEnd = turnout.offset(15, 0, 15), mainEnd = start.east(21), diagonalStart = mainEnd.offset(14, 0, 6);
        line.track(branchEnd, 0, 1, 16, TrackShape.ZO);
        TrackShape shape = java.util.Arrays.stream(new TrackShape[]{TrackShape.PD, TrackShape.ND})
                .filter(s -> Math.abs(s.getAxes().getFirst().normalize().dot(diagonal)) > 0.9).findFirst().orElseThrow();
        line.track(diagonalStart, 1, 1, 9, shape);
        var branch = line.curve(turnout, east, branchEnd, south, wide);
        var bend = line.curve(mainEnd, east, diagonalStart, diagonal, wide);
        var exit = CurveLine.straight(branchEnd.getBottomCenter(), branchEnd.getBottomCenter().add(0, 0, 14));
        var slant = CurveLine.straight(diagonalStart.getBottomCenter(), diagonalStart.getBottomCenter().add(8, 0, 8));
        var entry = CurveLine.straight(start.getBottomCenter(), bend.getFirst());
        t.runAtTickTime(5, () -> {
            // Posts on the outer side of both curves. The arm before the turnout carries the wires of both ways.
            var first = line.hang(entry, 8, false, 6, null);
            var main = line.hang(bend, 6, false, 6, first.getLast());
            line.hang(slant, 8, false, 6, main.getLast());
            var turning = line.hang(branch, 6.5, true, 6, first.get(1));
            line.hang(exit, 8, true, 6, turning.getLast());
            System.out.printf("CURVE wide=%s worst arm is %.2f off%n", wide, line.worstOffset);
            t.assertTrue(line.worstOffset < 0.65, "an arm misses the track by " + line.worstOffset);
        });
        t.runAtTickTime(20, () -> {
            follow(t, "main", List.of(entry, bend, slant));
            follow(t, "branch", List.of(entry.subList(0, 80), branch, exit));
            t.succeed();
        });
    }

    /** Placed one after another, with posts on both sides of the track, and then changed with a wrench. */
    /** An arm turned and moved by hand, and the wires on it saved and loaded again, as when the game is restarted. */
    @GameTest(template = "curve", timeoutTicks = 120, batch = "reloadarm")
    public static void armAfterReload(GameTestHelper t) {
        var level = t.getLevel();
        for (int x = 0; x < 48; x++)
            for (int z = 0; z < 12; z++)
                t.setBlock(x, 0, z, Blocks.STONE);
        var line = new CurveLine(level, t.makeMockPlayer(GameType.CREATIVE));
        BlockPos start = t.absolutePos(new BlockPos(1, 1, 6));
        line.track(start, 1, 0, 45, TrackShape.XO);
        var way = CurveLine.straight(start.getBottomCenter(), start.getBottomCenter().add(44, 0, 0));
        List<BlockPos> arms = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            arms.add(line.arm(way, 40 + 150 * i, false, 6));
            if (i > 0)
                line.wire(arms.get(i - 1), arms.get(i));
        }
        BlockPos moved = arms.get(1);
        // The girder it hangs from puts its beam out to it.
        for (BlockPos arm : arms) {
            var facing = level.getBlockState(arm).getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING);
            BlockState girder = level.getBlockState(arm.relative(facing.getOpposite()));
            var beam = facing.getAxis() == Direction.Axis.X ? com.simibubi.create.content.decoration.girder.GirderBlock.X : com.simibubi.create.content.decoration.girder.GirderBlock.Z;
            System.out.println("RELOADARM girder " + girder);
            t.assertTrue(girder.getValue(beam), "the girder has no beam towards the arm");
            t.assertTrue(level.getBlockState(arm.relative(facing.getOpposite()).above()).getValue(beam), "the girder above the arm has no beam, though the arm reaches it");
            t.assertFalse(level.getBlockState(arm.relative(facing.getOpposite()).above(2)).getValue(beam), "the girder two above the arm has a beam");
            t.assertFalse(level.getBlockState(arm.relative(facing.getOpposite()).below()).getValue(beam), "the girder below the arm has a beam");
        }
        BlockState turned = level.getBlockState(moved).setValue(CantileverBlock.TURN, 4);
        turned = turned.setValue(CantileverBlock.REACH, 2).setValue(CantileverBlock.HALF, true);
        level.setBlockAndUpdate(moved, turned);
        ((CantileverBlock) turned.getBlock()).refreshConnectionEntities(level, moved);
        Vec3 tip = new BlockWireEndpoint(moved, 0).getExactPosition(level);
        java.util.function.Function<HangingWireEntity, Double> off = wire ->
                Math.min(wire.terminalPos1.distanceTo(tip), wire.terminalPos2.distanceTo(tip));
        t.runAtTickTime(5, () -> {
            var wires = level.getEntitiesOfClass(HangingWireEntity.class, new AABB(moved).inflate(60, 20, 60), w -> moved.equals(((BlockWireEndpoint) w.getEndpoint1()).getPos()) || moved.equals(((BlockWireEndpoint) w.getEndpoint2()).getPos()));
            t.assertTrue(wires.size() == 2, "two wires: " + wires.size());
            for (var wire : wires) {
                System.out.printf("RELOADARM before %.3f%n", off.apply(wire));
                var tag = new net.minecraft.nbt.CompoundTag();
                wire.save(tag);
                wire.discard();
                var again = net.minecraft.world.entity.EntityType.loadEntityRecursive(tag, level, e -> e);
                level.addFreshEntity(again);
            }
        });
        t.runAtTickTime(15, () -> {
            var wires = level.getEntitiesOfClass(HangingWireEntity.class, new AABB(moved).inflate(60, 20, 60), w -> moved.equals(((BlockWireEndpoint) w.getEndpoint1()).getPos()) || moved.equals(((BlockWireEndpoint) w.getEndpoint2()).getPos()));
            for (var wire : wires) {
                System.out.printf("RELOADARM after %.3f%n", off.apply(wire));
                t.assertTrue(off.apply(wire) < 0.01, "the wire no longer ends at the arm: " + off.apply(wire));
                // As when a wire loads before the arm: that end at the middle of the block.
                if (((BlockWireEndpoint) wire.getEndpoint1()).getPos().equals(moved))
                    wire.terminalPos1 = moved.getCenter();
                else
                    wire.terminalPos2 = moved.getCenter();
                wire.updateCurveParams();
            }
        });
        t.runAtTickTime(70, () -> {
            for (var wire : level.getEntitiesOfClass(HangingWireEntity.class, new AABB(moved).inflate(60, 20, 60), w -> moved.equals(((BlockWireEndpoint) w.getEndpoint1()).getPos()) || moved.equals(((BlockWireEndpoint) w.getEndpoint2()).getPos()))) {
                System.out.printf("RELOADARM put back %.3f%n", off.apply(wire));
                t.assertTrue(off.apply(wire) < 0.01, "the arm did not take the wire back: " + off.apply(wire));
            }
            t.succeed();
        });
    }

    @GameTest(template = "curve", timeoutTicks = 100, batch = "zigzag")
    public static void zigzag(GameTestHelper t) {
        var level = t.getLevel();
        for (int x = 0; x < 48; x++)
            for (int z = 0; z < 12; z++)
                t.setBlock(x, 0, z, Blocks.STONE);
        var line = new CurveLine(level, t.makeMockPlayer(GameType.CREATIVE));
        BlockPos start = t.absolutePos(new BlockPos(1, 1, 6));
        line.track(start, 1, 0, 45, TrackShape.XO);
        var way = CurveLine.straight(start.getBottomCenter(), start.getBottomCenter().add(44, 0, 0));
        List<BlockPos> arms = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            arms.add(line.arm(way, 10 + 100 * i, i >= 3, 6));
            if (i > 0)
                line.wire(arms.get(i - 1), arms.get(i));
        }
        double middle = start.getBottomCenter().z;
        java.util.function.Supplier<double[]> sides = () -> arms.stream().mapToDouble(a -> new BlockWireEndpoint(a, 0).getExactPosition(level).z - middle).toArray();
        Player player = t.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, com.simibubi.create.AllItems.WRENCH.asStack());
        Runnable wrench = () -> t.assertTrue(player.getMainHandItem().useOn(click(player, arms.get(2))).consumesAction(), "the wrench did nothing");
        t.runAtTickTime(10, () -> {
            System.out.println("ZIGZAG placed " + java.util.Arrays.toString(sides.get()));
            alternating(t, sides.get());
            follow(t, "zigzag", List.of(way.subList(10, 400)));
            wrench.run();
            System.out.println("ZIGZAG off " + java.util.Arrays.toString(sides.get()));
            for (double side : sides.get())
                t.assertTrue(Math.abs(side) < 0.01, "the wires should be back in the middle");
        });
        t.runAtTickTime(20, () -> {
            for (var wire : level.getEntitiesOfClass(HangingWireEntity.class, new AABB(arms.get(2)).inflate(14, 8, 6)))
                t.assertTrue(Math.abs(wire.terminalPos1.z - middle) < 0.01 && Math.abs(wire.terminalPos2.z - middle) < 0.01, "the wires did not follow");
            wrench.run();
            System.out.println("ZIGZAG on " + java.util.Arrays.toString(sides.get()));
            alternating(t, sides.get());
        });
        t.runAtTickTime(30, () -> {
            follow(t, "zigzag again", List.of(way.subList(10, 400)));
            t.succeed();
        });
    }

    private static void alternating(GameTestHelper t, double[] sides) {
        for (int i = 0; i < sides.length; i++) {
            t.assertTrue(Math.abs(Math.abs(sides[i]) - 0.25) < 0.01, "arm " + i + " is " + sides[i] + " off");
            t.assertTrue(i == 0 || sides[i] * sides[i - 1] < 0, "arm " + i + " is on the same side as the one before");
        }
    }

    private static void follow(GameTestHelper t, String name, List<List<Vec3>> parts) {
        List<Vec3> way = new ArrayList<>();
        parts.forEach(way::addAll);
        HangingWireEntity wire = null;
        double widest = 0;
        int changes = 0, lost = 0;
        for (int i = 10; i < way.size() - 25; i++) {
            Vec3 forward = way.get(i + 5).subtract(way.get(i - 5)).multiply(1, 0, 1).normalize();
            Vec3 up = new Vec3(0, 1, 0);
            var frame = new Frame(way.get(i).add(0, 3, 0), up, forward, forward.cross(up));
            var hit = ContactWire.find(t.getLevel(), frame, 0.75, 3.75, wire);
            if (hit == null) {
                lost++;
                System.out.println("CURVE " + name + " no wire at " + t.relativeVec(way.get(i)));
                wire = null;
                continue;
            }
            Vec3 a = hit.wire().terminalPos1, b = hit.wire().terminalPos2;
            widest = Math.max(widest, Math.abs(a.lerp(b, hit.fraction()).subtract(frame.base()).dot(frame.side())));
            if (hit.wire() != wire)
                changes++;
            wire = hit.wire();
        }
        System.out.printf("CURVE %s: %d points, %d wires, %d without contact, up to %.2f off the middle%n", name, way.size(), changes, lost, widest);
        t.assertTrue(lost == 0, name + " line loses the wire");
    }

    private static UseOnContext click(Player player, BlockPos pos) {
        return new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(pos.getCenter(), Direction.UP, pos, false));
    }

    private static double node(GameTestHelper t, BlockPos pos, int terminal) {
        return new BlockWireEndpoint(t.absolutePos(pos), terminal).getNode(t.getLevel()).getVoltage();
    }

    private static void near(GameTestHelper t, double got, double want, String what) {
        t.assertTrue(Math.abs(got / want - 1) < 0.02, what + ": " + got + " instead of " + want);
    }
}
