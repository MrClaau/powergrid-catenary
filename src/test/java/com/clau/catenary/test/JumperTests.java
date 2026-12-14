package com.clau.catenary.test;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.jumper.JumperBlockEntity;
import com.clau.catenary.light.TrainLightBlock;
import com.clau.catenary.light.TrainLightBlockEntity;
import com.lycoris.loconautics.content.knuckle.KnuckleBlockEntity;
import com.lycoris.loconautics.content.knuckle.KnuckleConnectionManager;
import com.lycoris.loconautics.trainphysics.SableTrain;
import com.lycoris.loconautics.trainphysics.spawn.SableTrainSpawner;
import com.lycoris.loconautics.trainphysics.state.SableTrainRegistry;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.trains.track.TrackBlock;
import com.simibubi.create.content.trains.track.TrackShape;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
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

    private static void report(String what, Carriage[] train) {
        var a = train[0].body.logicalPose().position();
        var b = train[1].body.logicalPose().position();
        System.out.printf("JUMPER %s: x=%.2f/%.2f knuckle=%s plugged=%s/%s %.3f V %.3f V, %.3f A glow %d %d%n", what, a.x(), b.x(), train[0].coupled(),
                train[0].socket(false).partner(), train[0].socket(true).partner(), train[1].volts(train[1].device), train[1].volts(train[1].lamp), train[0].socket(false).current(),
                ((TrainLightBlockEntity) train[1].level.getBlockEntity(train[1].device)).glow(), ((TrainLightBlockEntity) train[1].level.getBlockEntity(train[1].lamp)).glow());
    }
}
