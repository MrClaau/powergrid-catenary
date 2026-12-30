package com.clau.catenary.test;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.jumper.JumperBlockEntity;
import com.clau.catenary.light.TrainLightBlock;
import com.clau.catenary.light.TrainLightBlockEntity;
import com.clau.catenary.onboard.DmiBlockEntity;
import com.lycoris.loconautics.common.sable.SableTeleportation;
import com.lycoris.loconautics.content.knuckle.KnuckleBlockEntity;
import com.lycoris.loconautics.content.knuckle.KnuckleConnectionManager;
import com.lycoris.loconautics.trainphysics.SableTrain;
import com.lycoris.loconautics.trainphysics.spawn.SableTrainSpawner;
import com.lycoris.loconautics.trainphysics.state.SableTrainRegistry;
import com.lycoris.loconautics.trainphysics.portal.PortalFrame;
import com.lycoris.loconautics.trainphysics.teleport.TrainTeleporter;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.trains.graph.TrackGraphHelper;
import com.simibubi.create.content.trains.track.TrackBlock;
import com.simibubi.create.content.trains.track.TrackShape;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.patryk3211.powergrid.collections.ModdedBlocks;
import org.patryk3211.powergrid.collections.ModdedItems;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.creative.CreativeSourceBlockEntity;
import org.patryk3211.powergrid.electricity.wire.BaseWireEntity;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;
import org.patryk3211.powergrid.electricity.wire.BlockWireEntity;
import org.patryk3211.powergrid.electricity.wire.HangingWireEntity;
import org.patryk3211.powergrid.electricity.wire.powercord.CordEntity;
import org.patryk3211.powergrid.electricity.wire.powercord.IAcceptCord;
import org.patryk3211.powergrid.electricity.wire.powercord.SplitCordEndpoint;

import java.util.List;

@GameTestHolder(PowerGridCatenary.ID)
@PrefixGameTestTemplate(false)
public class JumperTests {
    private static final float VOLTS = 120;

    static void track(ServerLevel level, BlockPos from, int length) {
        var track = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("railways:track_oak")).defaultBlockState().setValue(TrackBlock.SHAPE, TrackShape.XO);
        for (int x = 0; x < length; x++)
            level.setBlockAndUpdate(from.east(x), track);
    }

    /** A carriage on the track, with a knuckle and two sockets on one end. The engine carries the supply, the other one only two lights. */
    static final class Carriage {
        final ServerLevel level;
        final SableTrain train;
        final SubLevel body;
        final BlockPos knuckle, jumper, spare, device, lamp;

        Carriage(ServerLevel level, BlockPos end, Direction facing, boolean engine, String name) {
            this(level, end, facing, engine, name, false);
        }

        /** @param series for 250 V, with both lights one after the other */
        Carriage(ServerLevel level, BlockPos end, Direction facing, boolean engine, String name, boolean series) {
            this.level = level;
            Direction back = facing.getOpposite();
            BlockPos floor = end.above(2);
            for (int d = 1; d <= 7; d++)
                for (int z = -1; z <= 1; z++)
                    level.setBlockAndUpdate(floor.relative(back, d).south(z), (engine ? Blocks.RED_CONCRETE : Blocks.WHITE_CONCRETE).defaultBlockState());
            for (int d : new int[]{2, 6})
                level.setBlockAndUpdate(end.above().relative(back, d), AllBlocks.SMALL_BOGEY.getDefaultState().setValue(BlockStateProperties.HORIZONTAL_AXIS, facing.getAxis()));
            level.setBlockAndUpdate(floor, BuiltInRegistries.BLOCK.get(ResourceLocation.parse("loconautics:knuckle")).defaultBlockState()
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, facing));
            BlockState socket = PowerGridCatenary.JUMPER.get().defaultBlockState().setValue(HorizontalElectricBlock.HORIZONTAL_FACING, facing);
            level.setBlockAndUpdate(floor.south(), socket);
            level.setBlockAndUpdate(floor.north(), socket);
            BlockPos top = floor.above().relative(back, 3), side = floor.above().relative(back, 2).south();
            if (engine) {
                level.setBlockAndUpdate(top, ModdedBlocks.CREATIVE_VOLTAGE_SOURCE.getDefaultState());
                ((CreativeSourceBlockEntity) level.getBlockEntity(top)).setValue(VOLTS);
                wire(level, top, 0, floor.south(), 0);
                wire(level, top, 1, floor.south(), 1);
            } else {
                var light = PowerGridCatenary.MARKER_LIGHT.get().defaultBlockState().setValue(TrainLightBlock.FACING, Direction.UP);
                level.setBlockAndUpdate(top, light);
                level.setBlockAndUpdate(side, light);
                wire(level, floor.south(), 0, top, 0);
                if (series)
                    wire(level, top, 1, side, 0);
                wire(level, floor.south(), 1, series ? side : top, 1);
                // The other lamp on a cord, as a player clicks it onto the socket. At 250 V it is a headlight on the other socket.
                if (series) {
                    BlockPos head = floor.above().relative(back, 2).north();
                    level.setBlockAndUpdate(head, PowerGridCatenary.HEADLIGHT.get().defaultBlockState().setValue(TrainLightBlock.FACING, Direction.UP));
                    cord(level, floor.north(), facing, head);
                } else {
                    cord(level, floor.south(), facing, side);
                }
            }
            train = SableTrainSpawner.assembleAt(level, floor.relative(back), Vec3.atLowerCornerOf(facing.getNormal()), null, name);
            if (train == null)
                throw new IllegalStateException(name + " did not assemble");
            body = SubLevelContainer.getContainer(level).getSubLevel(train.car().subLevelId());
            BlockPos moved = null;
            for (var chunk : body.getPlot().getLoadedChunks())
                for (BlockEntity be : chunk.getChunk().getBlockEntities().values())
                    if (be instanceof KnuckleBlockEntity)
                        moved = be.getBlockPos().subtract(floor);
            knuckle = floor.offset(moved);
            jumper = knuckle.south();
            spare = knuckle.north();
            device = top.offset(moved);
            lamp = side.offset(moved);
        }

        /** The same carriage where Loconautics has put it, in another dimension and maybe on another plot. */
        private Carriage(Carriage old, ServerLevel level) {
            this.level = level;
            train = old.train;
            body = SubLevelContainer.getContainer(level).getSubLevel(train.car().subLevelId());
            if (body == null)
                throw new IllegalStateException("a carriage did not arrive");
            BlockPos moved = body.getPlot().getCenterBlock().subtract(old.body.getPlot().getCenterBlock());
            knuckle = old.knuckle.offset(moved);
            jumper = old.jumper.offset(moved);
            spare = old.spare.offset(moved);
            device = old.device.offset(moved);
            lamp = old.lamp.offset(moved);
        }

        Carriage in(ServerLevel level) {
            return new Carriage(this, level);
        }

        JumperBlockEntity socket(boolean second) {
            return (JumperBlockEntity) level.getBlockEntity(second ? spare : jumper);
        }

        boolean coupled() {
            return ((KnuckleBlockEntity) level.getBlockEntity(knuckle)).isConnected();
        }

        double volts(BlockPos pos) {
            return new BlockWireEndpoint(pos, 0).getNode(level).getVoltage() - new BlockWireEndpoint(pos, 1).getNode(level).getVoltage();
        }
    }

    private static void cord(ServerLevel level, BlockPos at, Direction facing, BlockPos lamp) {
        var click = new UseOnContext(level, null, InteractionHand.MAIN_HAND, new ItemStack(ModdedItems.CORD.get()), new BlockHitResult(at.getCenter(), facing, at, false));
        var plug = new IAcceptCord.Handler().place(level.getBlockState(at), click).getObject();
        if (plug == null || !plug.isValid(level))
            throw new IllegalStateException("the socket does not take cords");
        level.addFreshEntity(CordEntity.create(level, plug, new SplitCordEndpoint(new BlockWireEndpoint(lamp, 0), new BlockWireEndpoint(lamp, 1)),
                new ItemStack(ModdedItems.CORD.get(), 2), null));
    }

    private static void wire(ServerLevel level, BlockPos a, int ta, BlockPos b, int tb) {
        Item item = ModdedItems.WIRE.get();
        level.addFreshEntity(HangingWireEntity.create(level, new BlockWireEndpoint(a, ta), new BlockWireEndpoint(b, tb), new ItemStack(item, 2), null));
    }

    /** Two real trains on rails, which Loconautics couples and lets go of. */
    @GameTest(template = "line", timeoutTicks = 500, batch = "jumper")
    public static void jumper(GameTestHelper t) {
        var level = t.getLevel();
        Carriage[] apart = new Carriage[2], train = new Carriage[2];
        // Not in the test area: that lies millions of blocks out, where the physics are too coarse to keep a train on its rails.
        // The world stays from one run to the next, and so do the trains: each run takes another place.
        BlockPos base = new BlockPos(512 * level.random.nextIntBetweenInclusive(-200, 200), t.absolutePos(BlockPos.ZERO).getY(), 512 * level.random.nextIntBetweenInclusive(-200, 200)), first = base.offset(9, 1, 4), second = base.offset(29, 1, 4);
        for (int x = -2; x <= 4; x++)
            for (int z = -2; z <= 2; z++)
                level.setChunkForced((base.getX() >> 4) + x, (base.getZ() >> 4) + z, true);
        for (int x = 0; x < 46; x++)
            for (int z = 0; z < 9; z++)
                level.setBlockAndUpdate(base.offset(x, 0, z), Blocks.STONE.defaultBlockState());
        track(level, base.offset(0, 1, 4), 46);
        t.runAtTickTime(10, () -> {
            apart[0] = new Carriage(level, first, Direction.EAST, true, "Engine A");
            train[0] = new Carriage(level, second, Direction.EAST, true, "Engine B");
        });
        // Within reach of the cable with nothing to hold them together, and knuckle to knuckle.
        t.runAtTickTime(12, () -> {
            apart[1] = new Carriage(level, first.east(3), Direction.WEST, false, "Carriage A");
            train[1] = new Carriage(level, second.east(), Direction.WEST, false, "Carriage B");
        });
        t.onEachTick(() -> {
            if (train[1] != null && t.getTick() < 70 && t.getTick() % 10 == 0)
                report("t=" + t.getTick(), train);
        });
        t.runAtTickTime(100, () -> {
            report("apart", apart);
            report("coupled", train);
            t.assertTrue(!apart[0].coupled() && apart[0].socket(false).partner() == null && Math.abs(apart[1].volts(apart[1].device)) < 0.1, "joined without a coupler");
            t.assertTrue(train[0].coupled(), "Loconautics did not couple them");
            for (boolean spare : new boolean[]{false, true})
                t.assertTrue((spare ? train[1].spare : train[1].jumper).equals(train[0].socket(spare).partner())
                        && (spare ? train[0].spare : train[0].jumper).equals(train[1].socket(spare).partner()), "each socket should go with the one in front");
            for (BlockPos light : List.of(train[1].device, train[1].lamp)) {
                t.assertTrue(Math.abs(train[1].volts(light) - VOLTS) < 1, "a light has " + train[1].volts(light) + " V");
                t.assertTrue(((TrainLightBlockEntity) level.getBlockEntity(light)).glow() > 0, "a light is dark");
            }
            double amps = train[0].socket(false).current();
            t.assertTrue(amps > 0.01 && Math.abs(amps + train[1].socket(false).current()) < 1e-6 && Math.abs(train[0].socket(true).current()) < 1e-6, "current " + amps);
            KnuckleConnectionManager.disconnect(level, train[0].knuckle);
        });
        t.runAtTickTime(115, () -> {
            report("uncoupled", train);
            t.assertTrue(!train[0].coupled() && train[0].socket(false).partner() == null && train[1].socket(false).partner() == null
                    && Math.abs(train[1].volts(train[1].device)) < 0.1, "still joined after uncoupling");
            // By hand, as Loconautics waits until they have been pulled apart.
            for (int i = 0; i < 2; i++)
                ((KnuckleBlockEntity) level.getBlockEntity(train[i].knuckle)).setConnection(train[1 - i].body.getUniqueId(), train[1 - i].knuckle);
        });
        // Coupled again, and then one of the sockets is taken away.
        t.runAtTickTime(140, () -> {
            report("again", train);
            t.assertTrue(train[0].coupled() && train[1].volts(train[1].device) > VOLTS - 1, "not joined the second time");
            level.removeBlock(train[0].jumper, false);
        });
        t.runAtTickTime(155, () -> {
            System.out.printf("JUMPER broken: %.2f V%n", train[1].volts(train[1].device));
            t.assertTrue(train[1].socket(false).partner() == null && Math.abs(train[1].volts(train[1].device)) < 0.1, "still joined to a socket that is gone");
            t.assertTrue(train[0].socket(true).partner() != null, "the other cable should stay");
            t.succeed();
        });
    }

    /**
     * A train of two carriages is taken to the Nether the way Loconautics takes one through a portal: each carriage is saved,
     * removed and loaded again over there. Its cables are entities, which do not go with the blocks by themselves.
     */
    @GameTest(template = "line", timeoutTicks = 400, batch = "portal")
    public static void portal(GameTestHelper t) {
        portal(t, t.getLevel().getServer().getLevel(Level.NETHER), false);
    }

    /**
     * The same, and the plot of Sable that the engine has is taken in the Nether, as it is when something was built there:
     * it gets another one, and everything that is kept as a position in the old plot has to follow.
     */
    @GameTest(template = "line", timeoutTicks = 400, batch = "portalOtherPlot")
    public static void portalOtherPlot(GameTestHelper t) {
        portal(t, t.getLevel().getServer().getLevel(Level.NETHER), true);
    }

    /**
     * Loconautics moves a train in the same way inside one dimension, when it puts it back on the rails for instance:
     * its carriages are removed and loaded again somewhere else.
     */
    @GameTest(template = "line", timeoutTicks = 400, batch = "portalSameDimension")
    public static void movedInItsDimension(GameTestHelper t) {
        portal(t, t.getLevel(), false);
    }

    private static void portal(GameTestHelper t, ServerLevel nether, boolean otherPlot) {
        var level = t.getLevel();
        t.assertTrue(nether != null, "this server has no Nether");
        Carriage[] train = new Carriage[2];
        BlockPos base = new BlockPos(512 * level.random.nextIntBetweenInclusive(-200, 200), t.absolutePos(BlockPos.ZERO).getY(), 512 * level.random.nextIntBetweenInclusive(-200, 200)), second = base.offset(29, 1, 4);
        // Above the roof of the Nether, where there is nothing in the way.
        BlockPos far = new BlockPos(base.getX(), 200, base.getZ());
        for (ServerLevel world : List.of(level, nether))
            for (int x = -2; x <= 4; x++)
                for (int z = -2; z <= 2; z++)
                    world.setChunkForced((base.getX() >> 4) + x, (base.getZ() >> 4) + z, true);
        for (int x = 0; x < 46; x++)
            for (int z = 0; z < 9; z++) {
                level.setBlockAndUpdate(base.offset(x, 0, z), Blocks.STONE.defaultBlockState());
                nether.setBlockAndUpdate(far.offset(x, 0, z), Blocks.STONE.defaultBlockState());
            }
        track(level, base.offset(0, 1, 4), 46);
        track(nether, far.offset(0, 1, 4), 46);
        int[] before = new int[3];
        BlockPos[] cab = new BlockPos[2];
        SubLevel[] inTheWay = new SubLevel[1];
        t.runAtTickTime(10, () -> train[0] = new Carriage(level, second, Direction.EAST, true, "Engine P"));
        t.runAtTickTime(12, () -> train[1] = new Carriage(level, second.east(), Direction.WEST, false, "Carriage P"));
        t.runAtTickTime(100, () -> {
            report("before the portal", train);
            t.assertTrue(train[0].coupled() && train[1].volts(train[1].device) > VOLTS - 1, "the train does not work before it leaves");
            // One cable laid along the blocks as well, which lives inside the carriage, and one from carriage to carriage.
            var laid = BlockWireEntity.create(level, new BlockWireEndpoint(train[0].device, 0), new ItemStack(ModdedItems.WIRE.get(), 2),
                    List.of(BlockWireEntity.Point.x(1), BlockWireEntity.Point.z(1)));
            laid.setEndpoint2(new BlockWireEndpoint(train[0].jumper, 0));
            level.addFreshEntity(laid);
            wire(level, train[0].spare, 0, train[1].spare, 0);
            // And the screen of the cab, which is linked to its EVC by where that is.
            cab[0] = train[0].lamp;
            cab[1] = train[0].lamp.north(2);
            level.setBlockAndUpdate(cab[0], PowerGridCatenary.EVC.get().defaultBlockState());
            level.setBlockAndUpdate(cab[1], PowerGridCatenary.DMI.get().defaultBlockState());
            ((DmiBlockEntity) level.getBlockEntity(cab[1])).link(cab[0], level.getBlockEntity(cab[0]));
            t.assertTrue(((DmiBlockEntity) level.getBlockEntity(cab[1])).evc() != null, "the screen does not find its EVC before it leaves");
            System.arraycopy(cables(level, train), 0, before, 0, 3);
            System.out.printf("PORTAL before: %d hanging, %d laid, %d cords%n", before[0], before[1], before[2]);
            if (nether == level) {
                // And a cable to something that stays: it cannot follow, and its wire has to fall instead of vanishing.
                BlockPos post = second.above(2).north(3);
                level.setBlockAndUpdate(post, PowerGridCatenary.JUMPER.get().defaultBlockState());
                inTheWay[0] = SubLevelAssemblyHelper.assembleBlocks(level, post, List.of(post), new BoundingBox3i(post, post));
                for (var chunk : inTheWay[0].getPlot().getLoadedChunks())
                    for (BlockEntity be : chunk.getChunk().getBlockEntities().values())
                        if (be instanceof JumperBlockEntity)
                            wire(level, train[0].spare, 1, be.getBlockPos(), 1);
                t.assertTrue(cables(level, train)[0] == before[0] + 1, "the cable to the post was not made");
            }
            var slot = SableTeleportation.plotSlot((ServerSubLevel) train[0].body);
            if (otherPlot && SableTeleportation.plotSlotFree(nether, slot)) {
                // Something that is already in the Nether, on the very plot the engine has here.
                BlockPos stone = base.offset(3, 6, 1);
                level.setBlockAndUpdate(stone, Blocks.STONE.defaultBlockState());
                var blocker = SubLevelAssemblyHelper.assembleBlocks(level, stone, List.of(stone), new BoundingBox3i(stone, stone));
                var sent = SableTeleportation.teleport(blocker, nether, new Vector3d(far.getX() + 3.5, far.getY() + 6, far.getZ() + 1.5), new Quaterniond(), slot);
                t.assertTrue(sent.ok(), "could not take the plot of the engine in the Nether: " + sent.failure());
                inTheWay[0] = sent.moved();
            }
            var spot = TrackGraphHelper.getGraphLocationAt(nether, far.offset(38, 1, 4), Direction.AxisDirection.POSITIVE, new Vec3(1, 0, 0));
            t.assertTrue(spot != null, "no track to land on in the Nether");
            // The way a portal does it: the leading carriage first, every carriage keeps the way it faces.
            var frame = new PortalFrame(level.dimension(), nether.dimension(), null, null, Vec3.atCenterOf(base.offset(40, 1, 4)), Vec3.atCenterOf(far.offset(40, 1, 4)), new Vec3(1, 0, 0), 0);
            var result = TrainTeleporter.teleportThroughPortal(train[1].train, nether, spot, new Vec3(0, 1, 0), new Vec3(1, 0, 0), frame, line -> System.out.println("PORTAL " + line));
            t.assertTrue(result.ok(), "Loconautics did not take the train over: " + result.failure());
        });
        Carriage[][] now = new Carriage[1][];
        t.runAtTickTime(160, () -> {
            now[0] = new Carriage[]{train[0].in(nether), train[1].in(nether)};
            BlockPos moved = arrived(t, "after the portal", level, base, nether, far, train, now[0], before, cab, nether == level ? 1 : 0);
            t.assertTrue(!otherPlot || !moved.equals(BlockPos.ZERO), "the engine kept its plot, this checks nothing");
            if (nether == level)
                return;
            // And back through the portal, to whatever plot it gets at home now.
            var spot = TrackGraphHelper.getGraphLocationAt(level, base.offset(38, 1, 4), Direction.AxisDirection.POSITIVE, new Vec3(1, 0, 0));
            var frame = new PortalFrame(nether.dimension(), level.dimension(), null, null, Vec3.atCenterOf(far.offset(40, 1, 4)), Vec3.atCenterOf(base.offset(40, 1, 4)), new Vec3(1, 0, 0), 0);
            var result = TrainTeleporter.teleportThroughPortal(train[1].train, level, spot, new Vec3(0, 1, 0), new Vec3(1, 0, 0), frame, line -> System.out.println("PORTAL " + line));
            t.assertTrue(result.ok(), "Loconautics did not bring the train back: " + result.failure());
        });
        t.runAtTickTime(220, () -> {
            if (nether != level)
                arrived(t, "back home", nether, far, level, base, train, new Carriage[]{now[0][0].in(level), now[0][1].in(level)}, before, cab, 0);
            // The train stays where the others of these tests do. What is not a train is taken away, so the next run finds the plots free.
            if (inTheWay[0] != null && !inTheWay[0].isRemoved())
                scrap(inTheWay[0]);
            t.succeed();
        });
    }

    /**
     * The train has been taken from one place to another, in another dimension or not: all its cables are on it and carry
     * current, nothing stayed behind, and what was linked by position is still linked.
     *
     * @return how far the blocks of the engine are from where they were when the train was built
     */
    private static BlockPos arrived(GameTestHelper t, String what, ServerLevel from, BlockPos left, ServerLevel to, BlockPos landed, Carriage[] built, Carriage[] there, int[] before, BlockPos[] cab,
                                    int falls) {
        int[] after = cables(to, there);
        BlockPos moved = there[0].device.subtract(built[0].device);
        int behind = 0, dropped = 0;
        for (BlockPos centre : List.of(left, landed)) {
            ServerLevel world = centre == left ? from : to;
            for (var entity : world.getEntities((net.minecraft.world.entity.Entity) null, new net.minecraft.world.phys.AABB(centre).inflate(60, 30, 60), e -> true))
                if (entity instanceof BaseWireEntity && centre == left)
                    behind++;
                else if (entity instanceof net.minecraft.world.entity.item.ItemEntity item) {
                    dropped++;
                    System.out.printf("PORTAL   on the ground in %s at %s: %s%n", world.dimension().location().getPath(), item.blockPosition().toShortString(), item.getItem());
                }
        }
        System.out.printf("PORTAL %s: %d hanging, %d laid, %d cords on the train in %s, %d left behind, %d things dropped, the engine is %s from its first plot%n",
                what, after[0], after[1], after[2], to.dimension().location().getPath(), behind, dropped, moved.toShortString());
        report(what, there);
        t.assertTrue(java.util.Arrays.equals(before, after), what + ", cables lost on the way: " + java.util.Arrays.toString(before) + " left, " + java.util.Arrays.toString(after) + " arrived");
        // Only a cable to something that stayed falls, as the wire it was made of.
        t.assertTrue(behind == 0 && dropped == falls, what + ", " + behind + " cables stayed behind and " + dropped + " things fell on the ground");
        t.assertTrue(there[0].coupled(), what + ", the carriages came apart");
        t.assertTrue(there[0].socket(false).partner() != null && there[1].socket(false).partner() != null, what + ", the jumper cable did not plug in again");
        for (BlockPos light : List.of(there[1].device, there[1].lamp)) {
            t.assertTrue(Math.abs(there[1].volts(light) - VOLTS) < 1, what + ", a light has " + there[1].volts(light) + " V");
            t.assertTrue(((TrainLightBlockEntity) to.getBlockEntity(light)).glow() > 0, what + ", a light is dark");
        }
        // The laid cable and the one between the carriages are on their blocks again, not only there.
        for (var entity : to.getAllEntities())
            if (entity instanceof BaseWireEntity cable && !(cable instanceof CordEntity) && cable.getEndpoint1() instanceof BlockWireEndpoint end
                    && (end.getPos().equals(there[0].device) && cable instanceof BlockWireEntity || end.getPos().equals(there[0].spare)))
                t.assertTrue(cable.getEndpoint1().isValid(to) && cable.getEndpoint2() != null && cable.getEndpoint2().isValid(to),
                        what + ", a " + cable.getClass().getSimpleName() + " arrived without its ends");
        t.assertTrue(to.getBlockEntity(cab[1].offset(moved)) instanceof DmiBlockEntity screen && screen.evc() != null
                && screen.evc().getBlockPos().equals(cab[0].offset(moved)), what + ", the screen of the cab lost its EVC");
        return moved;
    }

    /** Takes away for good something that is not a train, with its cables. */
    private static void scrap(SubLevel body) {
        ServerLevel level = (ServerLevel) body.getLevel();
        List<BaseWireEntity> cables = new java.util.ArrayList<>();
        for (var entity : level.getAllEntities())
            if (entity instanceof BaseWireEntity cable && !cable.isRemoved())
                for (var end : new org.patryk3211.powergrid.electricity.wire.IWireEndpoint[]{cable.getEndpoint1(), cable.getEndpoint2()})
                    try {
                        var on = end == null ? null : dev.ryanhcode.sable.companion.SableCompanion.INSTANCE.getContaining(level, end.getExactPosition(level));
                        if (on != null && on.getUniqueId().equals(body.getUniqueId()) && !cables.contains(cable))
                            cables.add(cable);
                    } catch (RuntimeException gone) {
                        // An end on a block that is not there any more.
                    }
        cables.forEach(net.minecraft.world.entity.Entity::discard);
        SubLevelContainer.getContainer(level).removeSubLevel(body, SubLevelRemovalReason.REMOVED);
    }

    /** The cables with an end on these carriages: hanging ones, laid ones and cords. */
    private static int[] cables(ServerLevel level, Carriage[] train) {
        int[] count = new int[3];
        for (var entity : level.getAllEntities())
            if (entity instanceof BaseWireEntity cable && !cable.isRemoved() && cable.getEndpoint1() != null) {
                var body = dev.ryanhcode.sable.companion.SableCompanion.INSTANCE.getContaining(level, cable.getEndpoint1().getExactPosition(level));
                if (body != null && (body.getUniqueId().equals(train[0].body.getUniqueId()) || body.getUniqueId().equals(train[1].body.getUniqueId())))
                    count[cable instanceof HangingWireEntity ? 0 : cable instanceof BlockWireEntity ? 1 : 2]++;
            }
        return count;
    }

    private static void report(String what, Carriage[] train) {
        var a = train[0].body.logicalPose().position();
        var b = train[1].body.logicalPose().position();
        System.out.printf("JUMPER %s: x=%.2f/%.2f knuckle=%s plugged=%s/%s %.3f V %.3f V, %.3f A glow %d %d%n", what, a.x(), b.x(), train[0].coupled(),
                train[0].socket(false).partner(), train[0].socket(true).partner(), train[1].volts(train[1].device), train[1].volts(train[1].lamp), train[0].socket(false).current(),
                ((TrainLightBlockEntity) train[1].level.getBlockEntity(train[1].device)).glow(), ((TrainLightBlockEntity) train[1].level.getBlockEntity(train[1].lamp)).glow());
    }
}
