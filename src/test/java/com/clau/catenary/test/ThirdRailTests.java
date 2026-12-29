package com.clau.catenary.test;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.thirdrail.Anchor;
import com.clau.catenary.contact.Frame;
import com.clau.catenary.thirdrail.RailLayout;
import com.clau.catenary.thirdrail.RailPostBlockEntity;
import com.clau.catenary.thirdrail.ShoeBlockEntity;
import com.clau.catenary.thirdrail.ThirdRailEntity;
import com.simibubi.create.AllBlocks;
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
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.patryk3211.powergrid.collections.ModdedBlocks;
import org.patryk3211.powergrid.electricity.GlobalElectricNetworks;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.creative.CreativeSourceBlockEntity;
import org.patryk3211.powergrid.electricity.resistor.ResistorBlockEntity;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** The third rail is laid with clicks, the way a player does it. */
@GameTestHolder(PowerGridCatenary.ID)
@PrefixGameTestTemplate(false)
public class ThirdRailTests {
    private static final float VOLTS = 20, FEEDER = 0.001f;
    private static final double LOAD = 0.2, CONTACT = 0.02, RAIL = 0.0002, THIRD = 0.00005;
    private static final int Z = 4;

    /** Where the tests are built, from the corner of their template. */
    private static BlockPos home = BlockPos.ZERO;

    private static void floor(GameTestHelper t, int sx, int sz) {
        for (int x = 0; x < sx; x++)
            for (int z = 0; z < sz; z++)
                t.setBlock(home.offset(x, 0, z), Blocks.STONE);
        com.clau.catenary.rail.RailBonds.of(t.getLevel()).positions().clear();
    }

    private static Block track(String id) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id));
    }

    private static void straight(GameTestHelper t, String id, int z, int from, int to) {
        for (int x = from; x <= to; x++)
            t.setBlock(home.offset(x, 1, z), track(id).defaultBlockState().setValue(TrackBlock.SHAPE, TrackShape.XO));
    }

    private static void join(GameTestHelper t, BlockPos a, int ta, BlockPos b, int tb, float r) {
        GlobalElectricNetworks.makeSimpleConnection(t.getLevel(), new BlockWireEndpoint(a, ta), new BlockWireEndpoint(b, tb), r);
    }

    /** A click on the floor. */
    static InteractionResult click(Level level, Player player, Vec3 at) {
        BlockPos pos = BlockPos.containing(at).below();
        var hit = new BlockHitResult(new Vec3(at.x, pos.getY() + 1, at.z), Direction.UP, pos, false);
        return player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
    }

    private static Vec3 at(GameTestHelper t, double x, double z) {
        return Vec3.atLowerCornerOf(t.absolutePos(home)).add(x, 1, z);
    }

    private static Player player(GameTestHelper t, GameType mode, int rails) {
        Player player = t.makeMockPlayer(mode);
        player.setPos(at(t, 10, 8));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(PowerGridCatenary.THIRD_RAIL.get(), rails));
        return player;
    }

    private static List<ThirdRailEntity> rails(GameTestHelper t, double sx, double sz) {
        Vec3 corner = at(t, 0, 0);
        return t.getLevel().getEntitiesOfClass(ThirdRailEntity.class, new AABB(corner, corner.add(sx, 4, sz)).inflate(2))
                .stream().sorted(Comparator.comparingDouble(rail -> rail.position().x)).toList();
    }

    private static void near(GameTestHelper t, double got, double want, String what) {
        t.assertTrue(Math.abs(got - want) <= Math.abs(want) * 0.01 + 0.002, what + ": " + got + " instead of " + want);
    }

    private static BlockPos post(ThirdRailEntity rail, boolean first) {
        return ((BlockWireEndpoint) (first ? rail.getEndpoint1() : rail.getEndpoint2())).getPos();
    }

    private static BlockPos source(GameTestHelper t, BlockPos pos, float volts) {
        pos = home.offset(pos);
        t.setBlock(pos, ModdedBlocks.CREATIVE_VOLTAGE_SOURCE.get());
        ((CreativeSourceBlockEntity) t.getBlockEntity(pos)).setValue(volts);
        return t.absolutePos(pos);
    }

    /** A straight line, what it costs, the current through a shoe that stands still, and taking it away again. */
    @GameTest(template = "line", timeoutTicks = 200, batch = "third")
    public static void thirdRail(GameTestHelper t) {
        home = BlockPos.ZERO;
        floor(t, 46, 9);
        straight(t, "create:track", Z, 0, 45);
        Player player = player(t, GameType.SURVIVAL, 45);
        t.assertTrue(click(t.getLevel(), player, at(t, 2.5, Z + 2.2)).consumesAction(), "first click");
        t.assertTrue(player.getMainHandItem().has(PowerGridCatenary.RAIL_START), "the start is lost");
        t.assertTrue(click(t.getLevel(), player, at(t, 42.5, Z + 2.2)).consumesAction(), "second click");
        t.assertTrue(player.getMainHandItem().getCount() == 5 && !player.getMainHandItem().has(PowerGridCatenary.RAIL_START), "used " + (45 - player.getMainHandItem().getCount()));
        var rails = rails(t, 46, 9);
        t.assertTrue(rails.size() == 2, rails.size() + " sections");
        for (var rail : rails) {
            near(t, rail.length(), 20, "length");
            near(t, rail.getResistance(), 20 * THIRD, "resistance");
            near(t, rail.at(3).z - t.absolutePos(new BlockPos(0, 0, Z)).getZ() - 0.5, 1.65, "beside the track");
            t.assertTrue(rail.runs().size() == 1, "gaps: " + rail.runs());
        }
        BlockPos source = source(t, new BlockPos(1, 1, 0), VOLTS), bond = new BlockPos(2, 1, 2);
        t.setBlock(bond, PowerGridCatenary.RAIL_BOND.get());
        join(t, source, 0, post(rails.getFirst(), true), 0, FEEDER);
        join(t, source, 1, t.absolutePos(bond), 0, FEEDER);
        // Another substation is nearer, but the current has to return to the one it comes from.
        BlockPos other = new BlockPos(25, 1, 2);
        t.setBlock(other, PowerGridCatenary.RAIL_BOND.get());
        join(t, source(t, new BlockPos(24, 1, 0), VOLTS), 1, t.absolutePos(other), 0, FEEDER);

        BlockPos shoe = new BlockPos(32, 2, Z + 1), load = new BlockPos(32, 4, Z), rail = new BlockPos(32, 2, Z);
        t.setBlock(load, ModdedBlocks.CREATIVE_RESISTOR.get());
        t.setBlock(rail, PowerGridCatenary.RAIL_CONTACT.get());
        t.setBlock(shoe, PowerGridCatenary.SHOE.get().defaultBlockState().setValue(HorizontalElectricBlock.HORIZONTAL_FACING, Direction.SOUTH));
        ((ResistorBlockEntity) t.getBlockEntity(load)).setValue(LOAD - 2 * FEEDER);
        join(t, t.absolutePos(shoe), 0, t.absolutePos(load), 0, FEEDER);
        join(t, t.absolutePos(load), 1, t.absolutePos(rail), 0, FEEDER);
        ShoeBlockEntity be = t.getBlockEntity(shoe);
        t.runAtTickTime(60, () -> {
            double want = VOLTS / (LOAD + 2 * FEEDER + 30 * THIRD + 2 * CONTACT + 30 * RAIL);
            System.out.printf("THIRD out=%.3f height=%.3f current=%.3f expected=%.3f voltage=%.3f%n", be.out(1), be.height(1), be.current(), want, be.voltage());
            near(t, be.out(1), 0.65, "shoe out");
            near(t, be.height(1), -0.55, "shoe height");
            near(t, be.current(), want, "current");
            be.command(0, false);
        });
        t.runAtTickTime(62, () -> t.assertTrue(!be.isConnected(), "a switch on a panel should take it off"));
        t.runAtTickTime(110, () -> {
            t.assertTrue(be.isConnected() == be.isUp(), "it should be back on the rail: " + be.isUp());
            be.toggle(player);
        });
        t.runAtTickTime(150, () -> {
            t.assertTrue(be.isUp() == be.isConnected(), "toggled");
            // Saved and loaded, the rail is the same.
            CompoundTag saved = new CompoundTag();
            t.assertTrue(rails.getFirst().saveAsPassenger(saved), "not saved");
            var copy = (ThirdRailEntity) EntityType.create(saved, t.getLevel()).orElseThrow();
            near(t, copy.length(), rails.getFirst().length(), "length after loading");
            near(t, copy.getResistance(), rails.getFirst().getResistance(), "resistance after loading");
            t.assertTrue(copy.runs().equals(rails.getFirst().runs()), "runs after loading");
            copy.discard();
            // The middle post goes, and both sections with it. The posts at the ends have nothing left to hold, unless they are wired.
            t.getLevel().destroyBlock(post(rails.getFirst(), false), true);
        });
        t.runAtTickTime(160, () -> {
            t.assertTrue(rails(t, 46, 9).isEmpty(), "rails left");
            int dropped = t.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(at(t, 0, 0), at(t, 46, 9)).inflate(3)).stream()
                    .filter(item -> item.getItem().is(PowerGridCatenary.THIRD_RAIL)).mapToInt(item -> item.getItem().getCount()).sum();
            t.assertTrue(dropped == 40, dropped + " rails dropped");
            t.assertTrue(!(t.getLevel().getBlockEntity(post(rails.getLast(), false)) instanceof RailPostBlockEntity), "a post is left behind");
            t.assertTrue(!be.isConnected(), "still connected");
            t.succeed();
        });
    }

    /** Whoever stands on it closes the circuit to the ground. Wire cutters find it by looking at it, and take it away. */
    /** Two shoes of one train that are wired together, each on a section with a source of its own. */
    @GameTest(template = "line", timeoutTicks = 100, batch = "thirdbridge")
    public static void thirdRailBridge(GameTestHelper t) {
        home = BlockPos.ZERO;
        floor(t, 46, 9);
        straight(t, "create:track", Z, 0, 45);
        Player player = player(t, GameType.CREATIVE, 64);
        double[][] sections = {{2.5, 19.5, 150}, {24.5, 42.5, 120}};
        BlockPos load = new BlockPos(22, 4, Z), contact = new BlockPos(22, 2, Z);
        t.setBlock(load, ModdedBlocks.CREATIVE_RESISTOR.get());
        ((ResistorBlockEntity) t.getBlockEntity(load)).setValue(100);
        t.setBlock(contact, PowerGridCatenary.RAIL_CONTACT.get());
        join(t, t.absolutePos(load), 1, t.absolutePos(contact), 0, FEEDER);
        List<ShoeBlockEntity> shoes = new ArrayList<>();
        for (double[] section : sections) {
            click(t.getLevel(), player, at(t, section[0], Z + 2.2));
            t.assertTrue(click(t.getLevel(), player, at(t, section[1], Z + 2.2)).consumesAction(), "not laid");
            int x = (int) section[0];
            var rail = rails(t, 46, 9).stream().min(Comparator.comparingDouble(r -> Math.abs(r.position().x - at(t, (section[0] + section[1]) / 2, 0).x))).orElseThrow();
            BlockPos source = source(t, new BlockPos(x, 1, 0), (float) section[2]), bond = new BlockPos(x, 1, 2);
            t.setBlock(bond, PowerGridCatenary.RAIL_BOND.get());
            join(t, source, 0, post(rail, true), 0, 0.0075f);
            join(t, source, 1, t.absolutePos(bond), 0, 0.0075f);
            BlockPos shoe = new BlockPos(section[2] == 150 ? 17 : 27, 2, Z + 1);
            t.setBlock(shoe, PowerGridCatenary.SHOE.get().defaultBlockState().setValue(HorizontalElectricBlock.HORIZONTAL_FACING, Direction.SOUTH));
            join(t, t.absolutePos(shoe), 0, t.absolutePos(load), 0, 0.006f);
            shoes.add(t.getBlockEntity(shoe));
        }
        t.runAtTickTime(60, () -> {
            var plus = new BlockWireEndpoint(t.absolutePos(load), 0).getNode(t.getLevel()).getVoltage();
            var minus = new BlockWireEndpoint(t.absolutePos(load), 1).getNode(t.getLevel()).getVoltage();
            double high = shoes.get(0).current(), low = shoes.get(1).current();
            System.out.printf("BRIDGE %.1f A in, %.1f A out, %.1f V for the train%n", high, low, plus - minus);
            near(t, high + low, (plus - minus) / 100, "what the train takes");
            t.assertTrue(high > 50 && low < -50, "the sections should feed each other");
            t.succeed();
        });
    }

    @GameTest(template = "line", timeoutTicks = 200, batch = "thirdshock")
    public static void thirdRailShock(GameTestHelper t) {
        home = BlockPos.ZERO;
        floor(t, 46, 9);
        straight(t, "create:track", Z, 0, 25);
        Player player = player(t, GameType.SURVIVAL, 30);
        click(t.getLevel(), player, at(t, 2.5, Z + 2.2));
        t.assertTrue(click(t.getLevel(), player, at(t, 17.5, Z + 2.2)).consumesAction(), "not laid");
        t.assertTrue(player.getMainHandItem().getCount() == 15, "used " + (30 - player.getMainHandItem().getCount()));
        var rail = rails(t, 46, 9).getFirst();
        BlockPos source = source(t, new BlockPos(1, 1, 0), 3000), ground = new BlockPos(38, 6, 4);
        // The rod needs enough soil around it.
        for (int x = 32; x < 45; x++)
            for (int y = 1; y < 6; y++)
                for (int z = 0; z < 9; z++)
                    t.setBlock(x, y, z, Blocks.DIRT);
        t.setBlock(ground, ModdedBlocks.GROUNDING_ROD.get());
        join(t, source, 0, post(rail, true), 0, FEEDER);
        join(t, source, 1, t.absolutePos(ground), 0, FEEDER);
        var on = EntityType.PIG.create(t.getLevel());
        var beside = EntityType.PIG.create(t.getLevel());
        for (var pig : List.of(on, beside)) {
            pig.setNoAi(true);
            pig.setPos(rail.at(7).add(pig == on ? 0 : 4, -RailLayout.HEIGHT, pig == on ? 0 : 1.2));
            // Without its feet on the ground there is no circuit.
            pig.setOnGround(true);
            t.getLevel().addFreshEntity(pig);
        }
        t.runAtTickTime(60, () -> {
            System.out.printf("SHOCK %.0f V, on the rail %.1f, beside it %.1f of %.1f%n", new BlockWireEndpoint(post(rail, true), 0).getNode(t.getLevel()).getVoltage(), on.getHealth(), beside.getHealth(), on.getMaxHealth());
            t.assertTrue(on.getHealth() < on.getMaxHealth(), "no shock");
            t.assertTrue(beside.getHealth() == beside.getMaxHealth(), "a shock without touching it");
            Vec3 eyes = rail.at(7).add(1, 1.6, 2);
            Vec3 seen = rail.raycast(eyes, eyes.add(rail.at(7).subtract(0, 0.1, 0).subtract(eyes).scale(1.5)));
            t.assertTrue(seen != null && seen.distanceTo(rail.at(7)) < 0.3, "looking at it finds " + seen);
            t.assertTrue(rail.raycast(eyes, eyes.add(0, -1.2, -4)) == null, "looking past it");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(org.patryk3211.powergrid.collections.ModdedItems.WIRE_CUTTER.get()));
            t.assertTrue(rail.interact(player, InteractionHand.MAIN_HAND).consumesAction(), "wire cutters");
        });
        t.runAtTickTime(70, () -> {
            t.assertTrue(rail.isRemoved(), "still there");
            int back = player.getInventory().countItem(PowerGridCatenary.THIRD_RAIL.get()) + t.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, rail.getBoundingBox().inflate(6)).stream()
                    .filter(item -> item.getItem().is(PowerGridCatenary.THIRD_RAIL)).mapToInt(item -> item.getItem().getCount()).sum();
            System.out.println("SHOCK rails back " + back);
            t.assertTrue(back == 15, back + " rails back");
            on.discard();
            beside.discard();
            t.succeed();
        });
    }

    static RailLayout plan(Level level, Vec3 from, Vec3 to) {
        Vec3 eyes = from.add(0, 1.6, 0);
        Anchor a = Anchor.at(level, BlockPos.containing(from).below(), from, eyes), b = Anchor.at(level, BlockPos.containing(to).below(), to, eyes);
        if (a == null || b == null)
            throw new IllegalStateException("no track at " + (a == null ? from : to));
        return RailLayout.between(level, a, b);
    }

    /** A turnout and a bend of Steam 'n' Rails track: gaps only where another track is in the way, always at the same distance. */
    /**
     * The branch of a turnout where Create could not put its invisible track blocks, as where the curve runs into ballast or
     * into the other track: the rail return still finds the rails there, and so does a rail bond beside the curve.
     */
    @GameTest(template = "curve", timeoutTicks = 100, batch = "returncurve")
    public static void railReturnOnBranch(GameTestHelper t) {
        home = BlockPos.ZERO;
        floor(t, 48, 48);
        var level = t.getLevel();
        var line = new CurveLine(level, t.makeMockPlayer(GameType.CREATIVE));
        BlockPos start = t.absolutePos(new BlockPos(0, 1, 6)), turnout = start.east(8), branchEnd = turnout.offset(15, 0, 15);
        line.track(start, 1, 0, 48, TrackShape.XO);
        line.track(branchEnd, 0, 1, 20, TrackShape.ZO);
        var branch = line.curve(turnout, new Vec3(1, 0, 0), branchEnd, new Vec3(0, 0, 1), true);
        int fakes = 0;
        for (BlockPos pos : BlockPos.betweenClosed(start.offset(0, -1, -4), branchEnd.offset(4, 3, 0)))
            if (AllBlocks.FAKE_TRACK.has(level.getBlockState(pos))) {
                level.setBlockAndUpdate(pos, Blocks.GRAVEL.defaultBlockState());
                fakes++;
            }
        int buried = fakes;
        Vec3 middle = branch.get(branch.size() / 2), across = branch.get(branch.size() / 2 + 3).subtract(middle).multiply(1, 0, 1).normalize();
        across = new Vec3(-across.z, 0, across.x);
        BlockPos contact = BlockPos.containing(middle).above(2), bond = BlockPos.containing(middle.add(across.scale(1.8)));
        level.setBlockAndUpdate(contact, PowerGridCatenary.RAIL_CONTACT.get().defaultBlockState());
        level.setBlockAndUpdate(bond, PowerGridCatenary.RAIL_BOND.get().defaultBlockState());
        BlockPos source = source(t, new BlockPos(2, 1, 1), VOLTS), load = t.absolutePos(new BlockPos(4, 1, 1));
        level.setBlockAndUpdate(load, ModdedBlocks.CREATIVE_RESISTOR.getDefaultState());
        ((ResistorBlockEntity) level.getBlockEntity(load)).setValue((float) LOAD);
        join(t, source, 0, load, 0, FEEDER);
        join(t, load, 1, contact, 0, FEEDER);
        join(t, source, 1, bond, 0, FEEDER);
        t.runAtTickTime(60, () -> {
            boolean bonded = com.clau.catenary.rail.RailBonds.of(level).positions().contains(bond.asLong());
            boolean connected = ((com.clau.catenary.rail.RailContactBlockEntity) level.getBlockEntity(contact)).isConnected();
            double volts = new BlockWireEndpoint(load, 0).getNode(level).getVoltage() - new BlockWireEndpoint(load, 1).getNode(level).getVoltage();
            System.out.printf("RETURNCURVE %d fake blocks buried, bond %s, contact %s, %.2f V on the load%n", buried, bonded, connected, volts);
            t.assertTrue(buried > 3, "the curve should have had invisible blocks");
            t.assertTrue(bonded, "the bond beside the curve should find the rails");
            t.assertTrue(connected, "the return contact over the curve should touch the rails");
            t.assertTrue(volts > VOLTS * 0.5, "current should flow: " + volts);
            t.succeed();
        });
    }

    @GameTest(template = "curve", timeoutTicks = 100, batch = "thirdcurve")
    public static void thirdRailTurnout(GameTestHelper t) {
        home = BlockPos.ZERO;
        floor(t, 48, 48);
        var level = t.getLevel();
        var line = new CurveLine(level, t.makeMockPlayer(GameType.CREATIVE));
        Vec3 east = new Vec3(1, 0, 0);
        BlockPos start = t.absolutePos(new BlockPos(0, 1, 6)), turnout = start.east(8), branchEnd = turnout.offset(15, 0, 15);
        line.track(start, 1, 0, 48, TrackShape.XO);
        line.track(branchEnd, 0, 1, 20, TrackShape.ZO);
        var branch = line.curve(turnout, east, branchEnd, new Vec3(0, 0, 1), true);

        // Along the main track, on the side of the branch and on the other one.
        var inside = plan(level, at(t, 2.5, 8.7), at(t, 40.5, 8.7));
        var outside = plan(level, at(t, 2.5, 4.3), at(t, 40.5, 4.3));
        var turning = plan(level, at(t, 2.5, 8.7), Vec3.atBottomCenterOf(branchEnd).add(-2.2, 0, 10));
        var turningOut = plan(level, at(t, 2.5, 4.3), Vec3.atBottomCenterOf(branchEnd).add(2.2, 0, 10));
        for (var layout : List.of(inside, outside, turning, turningOut)) {
            System.out.printf("LAYOUT %.1f blocks, %d gaps, %d posts, %s%n", layout.length(), layout.gaps(), layout.posts().size(), layout.problem());
            t.assertTrue(layout.problem() == null, "problem " + layout.problem());
            for (var point : layout.points())
                near(t, point.rail().distanceTo(point.track().add(0, RailLayout.HEIGHT, 0)), 1.65, "distance to the track");
            for (int i = 1; i < layout.points().size(); i++)
                t.assertTrue(layout.points().get(i).rail().distanceTo(layout.points().get(i - 1).rail()) < 0.4, "it jumps at " + i);
        }
        t.assertTrue(inside.gaps() == 1 && outside.gaps() == 0, "gaps along the main track: " + inside.gaps() + " and " + outside.gaps());
        // The rail inside of the bend stays clear of the main track, the one outside has to cross it.
        t.assertTrue(turning.gaps() == 0 && turningOut.gaps() == 1, "gaps along the branch: " + turning.gaps() + " and " + turningOut.gaps());
        for (var point : inside.points())
            if (point.live())
                for (Vec3 other : branch)
                    if (other.subtract(turnout.getBottomCenter()).horizontalDistance() > 4)
                        t.assertTrue(other.subtract(point.rail()).horizontalDistance() > 1.3, "the rail is in the way of the branch");
        t.assertTrue("no_way".equals(plan(level, Vec3.atBottomCenterOf(branchEnd).add(2.2, 0, 10), at(t, 40.5, 4.3)).problem()), "from the branch to the main track it would have to turn back");

        Player player = player(t, GameType.CREATIVE, 1);
        click(level, player, at(t, 2.5, 4.3));
        t.assertTrue(click(level, player, at(t, 40.5, 4.3)).consumesAction(), "not laid");
        click(level, player, at(t, 2.5, 8.7));
        t.assertTrue(click(level, player, Vec3.atBottomCenterOf(branchEnd).add(-2.2, 0, 10)).consumesAction(), "not laid");
        // What is there already is left alone, and from a post it goes on.
        var again = plan(level, at(t, 1.5, 4.3), at(t, 40.5, 4.3));
        t.assertTrue("no_room".equals(again.problem()), "a second rail in the same place: " + again.problem());
        BlockPos last = level.getEntitiesOfClass(ThirdRailEntity.class, new AABB(at(t, 0, 0), at(t, 48, 5)).inflate(0, 3, 0)).stream()
                .map(rail -> post(rail, false)).max(Comparator.comparingInt(BlockPos::getX)).orElseThrow();
        var further = RailLayout.between(level, ((RailPostBlockEntity) level.getBlockEntity(last)).anchor(), Anchor.at(level, t.absolutePos(new BlockPos(45, 0, 3)), at(t, 45.5, 3.8), at(t, 45, 3)));
        t.assertTrue(further.problem() == null && further.gaps() == 0 && further.posts().getFirst().existing(), "going on from a post: " + further.problem() + " " + further.gaps());
        t.succeed();
    }

    /** Wide and narrow gauge of Steam 'n' Rails, a monorail, something in the way, and a slope. */
    @GameTest(template = "curve", timeoutTicks = 100, batch = "thirdcurve2")
    public static void thirdRailGauges(GameTestHelper t) {
        home = BlockPos.ZERO;
        floor(t, 48, 48);
        var level = t.getLevel();
        String[] ids = {"railways:track_oak", "railways:track_oak_wide", "railways:track_oak_narrow", "railways:track_monorail"};
        double[] offsets = {1.65, 2.15, 1.212, 0};
        for (int i = 0; i < ids.length; i++) {
            t.assertTrue(track(ids[i]) instanceof TrackBlock, "no such track " + ids[i]);
            int z = 5 + 10 * i;
            straight(t, ids[i], z, 0, 30);
            if (i == 3) {
                t.assertTrue(Anchor.at(level, t.absolutePos(new BlockPos(3, 0, z + 2)), at(t, 3.5, z + 2.2), at(t, 3, z + 4)) == null, "a monorail has no place for it");
                break;
            }
            var layout = plan(level, at(t, 2.5, z + 2.5), at(t, 28.5, z + 2.5));
            t.assertTrue(layout.problem() == null && layout.gaps() == 0, ids[i] + ": " + layout.problem());
            near(t, layout.points().get(9).rail().z - t.absolutePos(new BlockPos(0, 0, z)).getZ() - 0.5, offsets[i], ids[i]);
            // A platform beside the track takes a piece out.
            for (int x = 10; x < 16; x++)
                t.setBlock(x, 1, z + (int) Math.floor(offsets[i] + 0.5), Blocks.STONE);
            t.assertTrue(plan(level, at(t, 2.5, z + 2.5), at(t, 28.5, z + 2.5)).gaps() == 1, ids[i] + " through a platform");
        }
        // Up a slope and on at the top.
        for (int i = 0; i < 4; i++) {
            for (int y = 0; y < i; y++)
                t.setBlock(34 + i, 1 + y, 5, Blocks.STONE);
            t.setBlock(34 + i, 1 + i, 5, AllBlocks.TRACK.getDefaultState().setValue(TrackBlock.SHAPE, TrackShape.AE));
        }
        for (int x = 31; x < 34; x++)
            t.setBlock(x, 1, 5, AllBlocks.TRACK.getDefaultState().setValue(TrackBlock.SHAPE, TrackShape.XO));
        for (int x = 38; x < 44; x++)
            t.setBlock(x, 5, 5, AllBlocks.TRACK.getDefaultState().setValue(TrackBlock.SHAPE, TrackShape.XO));
        var slope = plan(level, at(t, 25.5, 3.3), at(t, 42.5, 3.3).add(0, 4, 0));
        System.out.printf("SLOPE %.1f blocks, %d gaps, %s%n", slope.length(), slope.gaps(), slope.problem());
        t.assertTrue(slope.problem() == null && slope.gaps() == 0, "slope: " + slope.problem() + " " + slope.gaps());
        for (int i = 1; i < slope.points().size(); i++)
            t.assertTrue(slope.points().get(i).rail().distanceTo(slope.points().get(i - 1).rail()) < 0.8, "it jumps at " + slope.points().get(i).rail());
        t.succeed();
    }

    /**
     * A rail that is asked for where another one lies already begins where that one ends, and a post that has no room at the
     * end of its rail stands a little way along it.
     */
    @GameTest(template = "line", timeoutTicks = 100, batch = "thirdends")
    public static void thirdRailEnds(GameTestHelper t) {
        home = BlockPos.ZERO;
        floor(t, 46, 9);
        var level = t.getLevel();
        straight(t, "create:track", Z, 0, 45);
        Player player = player(t, GameType.CREATIVE, 1);
        double corner = at(t, 0, 0).x;
        click(level, player, at(t, 2.5, Z + 2.2));
        t.assertTrue(click(level, player, at(t, 20.5, Z + 2.2)).consumesAction(), "the first rail");
        // From the middle of that one on: only what is past its end can be laid, and that is what is laid.
        RailLayout on = plan(level, at(t, 10.5, Z + 2.2), at(t, 40.5, Z + 2.2));
        double begins = on.points().isEmpty() ? 0 : on.points().getFirst().rail().x - corner;
        System.out.printf("ENDS from 10.5 to 40.5 over a rail that ends at 20.5: %s, it begins at %.2f, %.1f blocks, %d gaps%n", on.problem(), begins, on.length(), on.gaps());
        t.assertTrue(on.problem() == null && on.gaps() == 0 && begins > 20.7 && begins < 21.3 && on.length() > 19 && on.length() < 20,
                "going on over a rail: " + on.problem() + ", from " + begins + ", " + on.length() + " long");
        click(level, player, at(t, 10.5, Z + 2.2));
        t.assertTrue(click(level, player, at(t, 40.5, Z + 2.2)).consumesAction(), "the rail that goes on");
        t.assertTrue(rails(t, 46, 9).size() == 2, rails(t, 46, 9).size() + " rails on that side");

        // On the other side something hangs over the place of the first post, but not in the way of the rail.
        for (int x = 2; x <= 3; x++)
            for (int z = Z - 3; z <= Z - 2; z++)
                t.setBlock(x, 1, z, Blocks.STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
        RailLayout past = plan(level, at(t, 2.5, Z - 1.2), at(t, 20.5, Z - 1.2));
        t.assertTrue(past.problem() == null, "no room for a post at the end: " + past.problem());
        double from = past.points().getFirst().rail().x - corner, stands = past.points().get(past.posts().getFirst().index()).along();
        System.out.printf("ENDS with no room for a post at the end: the rail begins at %.2f and its post stands %.2f along it%n", from, stands);
        t.assertTrue(Math.abs(from - 2.5) < 0.01 && stands > 1 && stands <= 3, "the rail begins at " + from + " and its post stands " + stands + " along it");
        click(level, player, at(t, 2.5, Z - 1.2));
        t.assertTrue(click(level, player, at(t, 20.5, Z - 1.2)).consumesAction(), "the rail that goes on past its post");
        ThirdRailEntity rail = rails(t, 46, 9).stream().filter(other -> other.position().z < at(t, 0, Z).z).findFirst().orElseThrow();
        near(t, rail.at(0).x - corner, 2.5, "where it begins");
        near(t, rail.length(), 18, "length");
        near(t, post(rail, true).getX() - corner, 4, "where its post stands");
        near(t, rail.beside(Vec3.atBottomCenterOf(post(rail, true))), 2, "where the post feeds it");
        // A shoe that looks north from a train on this track: on the rail before its post, and just past its end, but no further.
        double[] out = new double[3];
        double[] places = {3, 2.3, 2.1};
        for (int i = 0; i < 3; i++) {
            var touch = rail.touch(new Frame(at(t, places[i], Z - 0.5).add(0, 1, 0), new Vec3(0, 1, 0), new Vec3(0, 0, -1), new Vec3(1, 0, 0)));
            out[i] = touch == null ? Double.NaN : touch.out();
        }
        System.out.printf("ENDS a shoe at 3.0, 2.3 and 2.1 has the rail that begins at 2.5 at %.2f, %.2f and %.2f%n", out[0], out[1], out[2]);
        t.assertTrue(Math.abs(out[0] - 0.65) < 0.01 && Math.abs(out[1] - 0.65) < 0.01 && Double.isNaN(out[2]), "a shoe near the end of the rail: " + out[0] + " " + out[1] + " " + out[2]);
        t.succeed();
    }

    /** A train runs from a rail of one substation over a gap onto that of another one. */
    @GameTest(template = "line", timeoutTicks = 300, batch = "thirdmoving")
    public static void thirdRailTrain(GameTestHelper t) {
        var level = t.getLevel();
        // Tests are run millions of blocks away, where the physics of Sable, with their short numbers, only move by half a block.
        // And the world is kept from one run to the next with all that was built in it, so each run takes another place: where
        // the posts of the last run still stand, and its rails have not been loaded yet, there is no room for new posts.
        BlockPos site = new BlockPos(512 * level.random.nextIntBetweenInclusive(-200, 200), t.absolutePos(BlockPos.ZERO).getY(), 512 * level.random.nextIntBetweenInclusive(-200, 200));
        home = site.subtract(t.absolutePos(BlockPos.ZERO));
        for (int x = -2; x <= 5; x++)
            for (int z = -2; z <= 2; z++)
                level.setChunkForced((site.getX() >> 4) + x, (site.getZ() >> 4) + z, true);
        floor(t, 46, 9);
        straight(t, "create:track", Z, 0, 45);
        Player player = player(t, GameType.CREATIVE, 1);
        for (double[] part : new double[][]{{1.5, 20.5}, {23.5, 43.5}}) {
            click(level, player, at(t, part[0], Z + 2.2));
            t.assertTrue(click(level, player, at(t, part[1], Z + 2.2)).consumesAction(), "not laid");
        }
        var rails = rails(t, 46, 9);
        t.assertTrue(rails.size() == 2, rails.size() + " sections");
        BlockPos bond = new BlockPos(2, 1, 2);
        t.setBlock(home.offset(bond), PowerGridCatenary.RAIL_BOND.get());
        // The second substation gives less, so the change shows.
        BlockPos a = source(t, new BlockPos(1, 1, 0), VOLTS), b = source(t, new BlockPos(44, 1, 0), VOLTS / 2);
        join(t, a, 0, post(rails.getFirst(), true), 0, FEEDER);
        join(t, b, 0, post(rails.getLast(), false), 0, FEEDER);
        join(t, a, 1, t.absolutePos(home.offset(bond)), 0, FEEDER);
        join(t, b, 1, t.absolutePos(home.offset(bond)), 0, FEEDER);

        BlockPos shoe = t.absolutePos(home.offset(4, 2, Z + 1)), rail = shoe.north(), floor = rail.above(), load = floor.above(2);
        level.setBlockAndUpdate(floor, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(floor.above(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(load, ModdedBlocks.CREATIVE_RESISTOR.getDefaultState());
        level.setBlockAndUpdate(rail, PowerGridCatenary.RAIL_CONTACT.get().defaultBlockState());
        level.setBlockAndUpdate(shoe, PowerGridCatenary.SHOE.get().defaultBlockState().setValue(HorizontalElectricBlock.HORIZONTAL_FACING, Direction.SOUTH));
        // One on either side, as on a real train: they also keep it in balance.
        BlockPos idle = rail.north();
        level.setBlockAndUpdate(idle, PowerGridCatenary.SHOE.get().defaultBlockState().setValue(HorizontalElectricBlock.HORIZONTAL_FACING, Direction.NORTH));
        ServerSubLevel[] train = new ServerSubLevel[1];
        BlockPos[] moved = new BlockPos[1];
        List<Double> seen = new ArrayList<>();
        int[] lost = {0};
        t.runAtTickTime(5, () -> {
            var blocks = List.of(floor, floor.above(), load, rail, shoe, idle);
            train[0] = SubLevelAssemblyHelper.assembleBlocks(level, floor, blocks, new BoundingBox3i(rail.getX(), rail.getY(), idle.getZ(), load.getX(), load.getY(), shoe.getZ()));
            moved[0] = train[0].getPlot().getCenterBlock().subtract(floor);
            ((ResistorBlockEntity) level.getBlockEntity(load.offset(moved[0]))).setValue(LOAD - 2 * FEEDER);
            join(t, shoe.offset(moved[0]), 0, load.offset(moved[0]), 0, FEEDER);
            join(t, load.offset(moved[0]), 1, rail.offset(moved[0]), 0, FEEDER);
        });
        t.onEachTick(() -> {
            long tick = t.getTick();
            if (train[0] == null || train[0].isRemoved() || tick > 195)
                return;
            // It sways a little from side to side, as in a bend.
            double gone = Math.max(0, Math.min(36, (tick - 60) * 0.3)), sway = 0.3 * Math.sin(gone / 5);
            var pose = train[0].logicalPose();
            // Placed by one of its blocks: its centre of mass is off to one side.
            Vec3 want = floor.getCenter().add(gone, 0, sway), block = floor.offset(moved[0]).getCenter();
            pose.position().set(want.x, want.y, want.z).add(pose.rotationPoint()).sub(block.x, block.y, block.z);
            pose.orientation().set(new Quaterniond());
            var pipeline = SubLevelContainer.getContainer(level).physicsSystem().getPipeline();
            pipeline.teleport(train[0], pose.position(), pose.orientation());
            pipeline.resetVelocity(train[0]);
            train[0].updateLastPose();
            if (tick < 58)
                return;
            var be = (ShoeBlockEntity) level.getBlockEntity(shoe.offset(moved[0]));
            t.assertTrue(!((ShoeBlockEntity) level.getBlockEntity(idle.offset(moved[0]))).isConnected(), "there is no rail on that side");
            double x = 4.5 + gone;
            boolean gap = x > 20.5 && x < 23.5;
            if (tick % 10 == 5 || gap != be.isConnected() == false)
                System.out.printf("THIRDTRAIN x=%.1f out=%.2f height=%.2f connected=%s current=%.2f%n", x, be.out(1), be.height(1), be.isConnected(), be.current());
            // The sole of the shoe is half a block long, and what is read here is a tick old.
            if (gap && x > 21.2 && x < 23.2)
                t.assertTrue(!be.isConnected(), "contact in the gap at " + x);
            if (!gap && (x < 20 || x > 25.2)) {
                t.assertTrue(be.isConnected(), "contact lost at " + x);
                // It may be a tick behind.
                t.assertTrue(x > 24 && x < 26 || Math.abs(be.out(1) - 0.65 + sway) < 0.04, "shoe beside the rail at " + x + ": " + be.out(1));
                // The solver needs a tick after the contact is made.
                if (x < 20 || x > 25)
                    seen.add(be.current());
            }
            if (!be.isConnected())
                lost[0]++;
        });
        t.runAtTickTime(200, () -> {
            double resistance = LOAD + 2 * FEEDER + 2 * CONTACT, first = VOLTS / resistance, second = VOLTS / 2 / resistance;
            System.out.printf("THIRDTRAIN first %.2f (%.2f at most), last %.2f (%.2f), %d ticks without%n", seen.getFirst(), first, seen.getLast(), second, lost[0]);
            t.assertTrue(seen.getFirst() < first && seen.getFirst() > first * 0.97, "current on the first rail " + seen.getFirst());
            t.assertTrue(seen.getLast() < second && seen.getLast() > second * 0.95, "current on the second rail " + seen.getLast());
            t.assertTrue(lost[0] >= 8 && lost[0] <= 13, lost[0] + " ticks without contact");
            var container = SubLevelContainer.getContainer(level);
            container.removeSubLevel(train[0], dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.REMOVED);
            // Nothing is left that would have to be loaded and kept running the next time.
            for (var laid : rails) {
                laid.discard();
                level.removeBlock(post(laid, true), false);
                level.removeBlock(post(laid, false), false);
            }
            for (int x = -2; x <= 5; x++)
                for (int z = -2; z <= 2; z++)
                    level.setChunkForced((site.getX() >> 4) + x, (site.getZ() >> 4) + z, false);
            t.succeed();
        });
    }
}
