package com.clau.catenary.test;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.contact.Frame;
import com.clau.catenary.thirdrail.RailLayout;
import com.clau.catenary.thirdrail.ShoeBlockEntity;
import com.clau.catenary.thirdrail.ThirdRailEntity;
import com.lycoris.loconautics.common.sable.SubLevelBlocks;
import com.lycoris.loconautics.content.bearingaxle.BearingAxleBlockEntity;
import com.lycoris.loconautics.registry.LoconauticsRegistries;
import com.lycoris.loconautics.trainphysics.SableTrain;
import com.lycoris.loconautics.trainphysics.spawn.SableTrainSpawner;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.trains.track.TrackShape;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * Real trains of Loconautics with shoes all along both sides, round the tightest bend that Create lays and over a turnout by
 * both of its ways. A shoe has to be on a rail whenever one is beside it within the reach of its arm, on the side that
 * no other track crosses it never lets go, and with rails on both sides a train is never without.
 */
@GameTestHolder(PowerGridCatenary.ID)
@PrefixGameTestTemplate(false)
public class ShoeContactTests {
    /** Where the shoes are along the carriage, from its middle: beyond the bogies, beside them and between them. */
    private static final int[] PLACES = {-4, -3, 0, 3, 4};
    /** Of the creative motor: a quarter of the top speed of a train, and half of it. */
    private static final int SLOW = 64, FAST = 128;
    /** Where the rail is beside a shoe on straight track. */
    private static final double USUAL = 0.65;
    /** The reach of the arm of a shoe, a little less than all of it: out from the middle of its block, and below and above its bottom. */
    private static final double NEAREST = -0.8, FARTHEST = 2.1, LOWEST = -1.8, HIGHEST = 0.5;
    /** Cosine of the greatest angle between a carriage and a rail that its shoes are expected to ride on. */
    private static final double ALONG = Math.cos(Math.toRadians(55));
    /** The last bit of a rail that ends, where a shoe may already be off it. */
    private static final double EDGE = 0.3;
    /** Ticks in a row that a shoe may be off a rail beside it: the test and the shoe do not look at the same moment of a tick. */
    private static final int GRACE = 1;
    /**
     * How far a shoe may go without a rail on the side of a turnout where the other track crosses its rail, in blocks. That
     * is less than the gap in that rail is long, because for a part of it the shoe reaches the rail of the other way.
     */
    private static final double GAP = 4.5;
    private static final Vec3 EAST = new Vec3(1, 0, 0), SOUTH = new Vec3(0, 0, 1);

    /** A point of a rail and the way it runs there. */
    private record Sample(Vec3 at, Vec3 along) {
    }

    private static final class Shoe {
        final BlockPos built;
        final Direction facing;
        final int place;
        /** Where it is in the train. */
        BlockPos pos;
        Vec3 last;
        final StringBuilder marks = new StringBuilder();
        /** Ticks in a row off a rail beside it. */
        int beside;
        /** Blocks without a rail, now and at most. */
        double off, longest;
        final List<String> problems = new ArrayList<>();

        Shoe(BlockPos built, Direction facing, int place) {
            this.built = built;
            this.facing = facing;
            this.place = place;
        }

        boolean isLeft() {
            return facing == Direction.NORTH;
        }

        String name() {
            return (isLeft() ? "left" : "right") + (place < 0 ? "" : "+") + place;
        }
    }

    /** One train on a line of its own. */
    private static final class Line {
        final String name;
        final ServerLevel level;
        final BlockPos base;
        final int sizeX, sizeZ;
        final CurveLine tracks;
        final Player player;
        final List<Shoe> shoes = new ArrayList<>();
        final List<Sample> samples = new ArrayList<>();
        final List<RailLayout> rails = new ArrayList<>();
        final List<String> problems = new ArrayList<>();
        BlockPos deck, axle, moved;
        SableTrain train;
        SubLevel body;
        int watched, without, longestWithout, streakWithout;

        Line(String name, GameTestHelper t, int sizeX, int sizeZ) {
            this.name = name;
            this.sizeX = sizeX;
            this.sizeZ = sizeZ;
            level = t.getLevel();
            // Not where the test is: that is millions of blocks out, where the physics of Sable are too coarse for a train. And
            // the world is kept from one run to the next, with all that was built in it, so each run takes another place.
            base = new BlockPos(512 * level.random.nextIntBetweenInclusive(-200, 200), t.absolutePos(BlockPos.ZERO).getY(), 512 * level.random.nextIntBetweenInclusive(-200, 200));
            force(true);
            for (int x = 0; x < sizeX; x++)
                for (int z = 0; z < sizeZ; z++)
                    level.setBlock(base.offset(x, 0, z), Blocks.STONE.defaultBlockState(), 2);
            player = t.makeMockPlayer(GameType.CREATIVE);
            tracks = new CurveLine(level, player);
            tracks.trackId = "create:track";
        }

        private void force(boolean on) {
            for (int x = (base.getX() >> 4) - 2; x <= (base.getX() + sizeX >> 4) + 2; x++)
                for (int z = (base.getZ() >> 4) - 2; z <= (base.getZ() + sizeZ >> 4) + 2; z++)
                    level.setChunkForced(x, z, on);
        }

        /** A block of track. */
        BlockPos at(int x, int z) {
            return base.offset(x, 1, z);
        }

        /** A place on the floor. */
        Vec3 floor(double x, double z) {
            return Vec3.atLowerCornerOf(base).add(x, 1, z);
        }

        /** A place in the world, from the corner of the line. */
        Vec3 here(Vec3 at) {
            return at.subtract(Vec3.atLowerCornerOf(base));
        }

        /** Lays a third rail as a player does, with a click on the floor beside the track at each end. */
        RailLayout rail(String what, Vec3 from, Vec3 to) {
            RailLayout layout = ThirdRailTests.plan(level, from, to);
            if (layout.problem() == null) {
                Vec3 first = here(layout.points().getFirst().rail()), last = here(layout.points().getLast().rail());
                System.out.printf("SHOE %s rail %s: from %.2f %.2f to %.2f %.2f, %.1f blocks, %d posts, the first %.2f from its end, gaps %s%n", name, what,
                        first.x, first.z, last.x, last.z, layout.length(), layout.posts().size(), layout.points().get(layout.posts().getFirst().index()).along(), gaps(layout));
            }
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(PowerGridCatenary.THIRD_RAIL.get()));
            ThirdRailTests.click(level, player, from);
            if (!ThirdRailTests.click(level, player, to).consumesAction())
                throw new IllegalStateException("the rail " + what + " was not laid: " + layout.problem());
            rails.add(layout);
            return layout;
        }

        /**
         * A carriage as a player builds it, heading east: a deck on two bogies, a creative motor on a bearing axle, and
         * shoes all along both sides.
         */
        void build(int x, int z, int rpm) {
            BlockPos track = at(x, z);
            deck = track.above(2);
            for (int dx = -4; dx <= 4; dx++)
                for (int dz = -1; dz <= 1; dz++)
                    level.setBlockAndUpdate(deck.offset(dx, 0, dz), Blocks.WHITE_CONCRETE.defaultBlockState());
            for (int dx : new int[]{-3, 3})
                level.setBlockAndUpdate(track.above().east(dx), AllBlocks.SMALL_BOGEY.getDefaultState().setValue(BlockStateProperties.HORIZONTAL_AXIS, Direction.Axis.X));
            axle = track.above().west(2);
            level.setBlockAndUpdate(axle, LoconauticsRegistries.BEARING_AXLE.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
            BlockPos motor = track.above().west();
            level.setBlockAndUpdate(motor, AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(BlockStateProperties.FACING, Direction.WEST));
            BlockEntityBehaviour.get(level, motor, ScrollValueBehaviour.TYPE).setValue(rpm);
            for (int place : PLACES)
                for (Direction facing : new Direction[]{Direction.NORTH, Direction.SOUTH}) {
                    BlockPos pos = track.above().east(place).relative(facing);
                    level.setBlockAndUpdate(pos, PowerGridCatenary.SHOE.get().defaultBlockState().setValue(HorizontalElectricBlock.HORIZONTAL_FACING, facing));
                    shoes.add(new Shoe(pos, facing, place));
                }
        }

        void assemble() {
            train = SableTrainSpawner.assembleAt(level, deck, EAST, null, "Shoes " + name);
            if (train == null)
                throw new IllegalStateException("the train did not assemble");
            body = SubLevelContainer.getContainer(level).getSubLevel(train.car().subLevelId());
            BearingAxleBlockEntity driven = SubLevelBlocks.find(body, BearingAxleBlockEntity.class);
            moved = driven.getBlockPos().subtract(axle);
            for (Shoe shoe : shoes)
                shoe.pos = shoe.built.offset(moved);
        }

        /** The middle of the carriage, at the bottom of its deck. */
        Vec3 where() {
            return Frame.of(level, deck.offset(moved), Direction.EAST).base();
        }

        /** Points all along what there is of the rails, close together, but for the very ends of them. */
        private void sample() {
            for (ThirdRailEntity rail : ThirdRailEntity.loaded(level)) {
                if (!rail.hasPath() || Math.abs(rail.position().x - base.getX()) > 256 || Math.abs(rail.position().z - base.getZ()) > 256)
                    continue;
                for (var run : rail.runs())
                    for (double d = run.from() + (rail.isOpenStart(run) ? EDGE : 0); d <= run.to() - (rail.isOpenEnd(run) ? EDGE : 0); d += 0.05)
                        samples.add(new Sample(rail.at(d), rail.direction(d)));
            }
        }

        /** Notes for every shoe whether it is on a rail, and whether there is one beside it that it should be on. */
        void watch(long tick) {
            if (samples.isEmpty())
                sample();
            Vec3 middle = here(where());
            StringBuilder line = new StringBuilder();
            boolean any = false, wrong = false;
            for (Shoe shoe : shoes) {
                ShoeBlockEntity be = (ShoeBlockEntity) level.getBlockEntity(shoe.pos);
                Frame frame = Frame.of(level, shoe.pos, shoe.facing);
                double gone = shoe.last == null ? 0 : frame.base().distanceTo(shoe.last);
                shoe.last = frame.base();
                // The rail that is nearest to where it usually is, of those within reach.
                double beside = Double.NaN;
                for (Sample sample : samples) {
                    Vec3 from = sample.at.subtract(frame.base());
                    if (Math.abs(from.dot(frame.side())) > 0.05 || Math.abs(sample.along.dot(frame.side())) < ALONG)
                        continue;
                    double out = from.dot(frame.forward()), height = from.dot(frame.up());
                    if (out >= NEAREST && out <= FARTHEST && height >= LOWEST && height <= HIGHEST && !(Math.abs(out - USUAL) >= Math.abs(beside - USUAL)))
                        beside = out;
                }
                boolean on = be.isConnected();
                any |= on;
                char mark = on ? '#' : Double.isNaN(beside) ? '.' : 'x';
                shoe.marks.append(mark);
                shoe.beside = mark == 'x' ? shoe.beside + 1 : 0;
                shoe.off = on ? 0 : shoe.off + gone;
                shoe.longest = Math.max(shoe.longest, shoe.off);
                if (shoe.beside == GRACE + 1) {
                    Vec3 at = here(frame.base());
                    shoe.problems.add(String.format("off a rail %.2f out from it at tick %d at %.1f %.1f", beside, tick, at.x, at.z));
                    wrong = true;
                }
                line.append(String.format(" %s%c%.2f/%.2f", shoe.name(), mark, be.out(1), beside));
            }
            watched++;
            streakWithout = any ? 0 : streakWithout + 1;
            without += any ? 0 : 1;
            longestWithout = Math.max(longestWithout, streakWithout);
            // Each shoe with how far out it is, and how far out the rail beside it is.
            if (tick % 5 == 0 || !any || wrong)
                System.out.printf("SHOETICK %s t=%d at %.1f %.1f speed %.2f%s:%s%n", name, tick, middle.x, middle.z, train.speed(), any ? "" : " NO CONTACT", line);
        }

        /** How far the shoes of one side went without a rail, at most. */
        double longest(boolean left) {
            return shoes.stream().filter(shoe -> shoe.isLeft() == left).mapToDouble(shoe -> shoe.longest).max().orElseThrow();
        }

        /** Takes away what would go on running and what would be in the way of another run, and says what was wrong. */
        List<String> finish() {
            for (Shoe shoe : shoes) {
                System.out.printf("SHOE %s %-8s %s %.1f blocks without at most%n", name, shoe.name(), shoe.marks, shoe.longest);
                if (!shoe.problems.isEmpty())
                    problems.add(shoe.name() + " was " + shoe.problems.getFirst() + (shoe.problems.size() > 1 ? " and " + (shoe.problems.size() - 1) + " times more" : ""));
            }
            System.out.printf("SHOE %s: %d ticks watched, %d without any shoe on a rail, %d in a row; without a rail for %.1f blocks at most on the left and %.1f on the right%n",
                    name, watched, without, longestWithout, longest(true), longest(false));
            if (without > 0)
                problems.add(without + " ticks without any shoe on a rail, " + longestWithout + " in a row");
            if (train != null)
                SableTrainSpawner.remove(train);
            for (ThirdRailEntity rail : List.copyOf(ThirdRailEntity.loaded(level)))
                if (Math.abs(rail.position().x - base.getX()) < 256 && Math.abs(rail.position().z - base.getZ()) < 256)
                    rail.discard();
            for (RailLayout layout : rails)
                for (var post : layout.posts())
                    level.removeBlock(post.pos(), false);
            force(false);
            return problems;
        }
    }

    /** Where a layout has no rail, by the distance along it, and how long each gap is. */
    private static String gaps(RailLayout layout) {
        StringBuilder gaps = new StringBuilder();
        var points = layout.points();
        for (int i = 1, start = -1; i < points.size(); i++) {
            if (points.get(i - 1).live() && !points.get(i).live())
                start = i - 1;
            if (start >= 0 && !points.get(i - 1).live() && points.get(i).live()) {
                gaps.append(String.format("%.1f..%.1f=%.1f ", points.get(start).along(), points.get(i).along(), points.get(i).along() - points.get(start).along()));
                start = -1;
            }
        }
        return gaps.isEmpty() ? "none" : gaps.toString().trim();
    }

    /**
     * Runs a train from its start until it has got somewhere, and then judges its shoes.
     *
     * @param arrived whether it has got far enough, by the place of its middle from the corner of the line
     * @param there   whether that is on the way it was meant to take
     * @param left    how far the shoes on the left may go without a rail, in blocks
     * @param right   and those on the right
     */
    private static void run(GameTestHelper t, Line line, Predicate<Vec3> arrived, Predicate<Vec3> there, double left, double right) {
        boolean[] done = {false};
        t.runAtTickTime(10, line::assemble);
        t.onEachTick(() -> {
            // By then the shoes have come down on their rails.
            if (done[0] || line.train == null || t.getTick() < 16)
                return;
            line.watch(t.getTick());
            Vec3 where = line.here(line.where());
            boolean late = t.getTick() > 560;
            if (!arrived.test(where) && !line.train.isDerailed() && !late)
                return;
            done[0] = true;
            List<String> problems = line.finish();
            if (line.train.isDerailed())
                problems.add("the train left the track at " + where);
            if (late)
                problems.add("the train only got to " + where);
            // Then it is not the shoes that are wrong.
            if (!late && !there.test(where))
                problems.addFirst("the train took the other way, to " + where);
            if (line.longest(true) > left + 1e-6)
                problems.add(String.format("the shoes on the left went %.1f blocks without a rail", line.longest(true)));
            if (line.longest(false) > right + 1e-6)
                problems.add(String.format("the shoes on the right went %.1f blocks without a rail", line.longest(false)));
            System.out.println("SHOE " + line.name + (problems.isEmpty() ? " passed" : " FAILED: " + problems));
            t.assertTrue(problems.isEmpty(), line.name + ": " + problems);
            t.succeed();
        });
    }

    /** Round the tightest quarter turn, with a rail on the inside and one on the outside: no shoe ever lets go. */
    @GameTest(template = "line", timeoutTicks = 600, batch = "shoes")
    public static void shoesOnTightCurve(GameTestHelper t) {
        Line line = new Line("curve", t, 44, 48);
        line.tracks.track(line.at(0, 4), 1, 0, 17, TrackShape.XO);
        line.tracks.track(line.at(30, 18), 0, 1, 28, TrackShape.ZO);
        line.tracks.curve(line.at(16, 4), EAST, line.at(30, 18), SOUTH, false);
        line.rail("inside", line.floor(1.5, 6.7), line.floor(28.3, 43.5));
        line.rail("outside", line.floor(1.5, 2.3), line.floor(32.7, 43.5));
        line.build(7, 4, SLOW);
        run(t, line, where -> where.z > 36, where -> Math.abs(where.x - 30.5) < 1, 0, 0);
    }

    /**
     * The main line with a siding five blocks beside it, which leaves it to the right by the shortest S bend. All four
     * rails are asked for from before the turnout, as a player would who does not know where they can begin: those of the
     * siding begin where the ones of the main line leave their way.
     *
     * @param siding whether the points are set for the siding
     */
    private static Line turnout(String name, GameTestHelper t, int rpm, boolean siding) {
        Line line = new Line(name, t, 62, 16);
        line.tracks.track(line.at(0, 4), 1, 0, 60, TrackShape.XO);
        line.tracks.track(line.at(27, 9), 1, 0, 33, TrackShape.XO);
        line.tracks.curve(line.at(16, 4), EAST, line.at(27, 9), EAST, false);
        line.rail("main left", line.floor(1.5, 2.3), line.floor(57.5, 2.3));
        RailLayout through = line.rail("main right", line.floor(1.5, 6.7), line.floor(57.5, 6.7));
        RailLayout outer = line.rail("siding right", line.floor(1.5, 6.7), line.floor(57.5, 11.7));
        RailLayout inner = line.rail("siding left", line.floor(1.5, 2.3), line.floor(57.5, 7.3));
        // The rail between the two tracks has its gap where the siding crosses it, and no longer than the sleepers of the siding are in its way.
        var points = through.points();
        int stops = 0, restarts = 0;
        for (int i = 1; i < points.size(); i++) {
            if (points.get(i - 1).live() && !points.get(i).live())
                stops = i - 1;
            if (!points.get(i - 1).live() && points.get(i).live())
                restarts = i;
        }
        double gap = points.get(restarts).along() - points.get(stops).along();
        Vec3 stop = points.get(stops).rail(), restart = points.get(restarts).rail();
        double hole = outer.points().getFirst().rail().distanceTo(stop), fork = inner.points().getFirst().rail().x - restart.x;
        System.out.printf("SHOE %s gap of the main rail %.2f blocks, the rail of the siding takes over %.2f from its end, the one between the tracks begins %.2f past its other end%n", name, gap, hole, fork);
        t.assertTrue(through.gaps() == 1 && gap > GAP && gap < 5.5, "the gap of the main rail is " + gap + " long");
        t.assertTrue(outer.gaps() == 0 && hole < 0.75, "the outer rail of the siding begins " + hole + " from the end of the main one");
        t.assertTrue(inner.gaps() == 0 && Math.abs(fork) < 1, "the inner rail of the siding begins " + fork + " past the other end of the gap");
        // The points are set by taking out the first track of the other way, now that the rails are laid for both. Steering
        // would do for the bogies, but at a fork Loconautics lets the body of a car choose for itself, and now and then it
        // goes the other way than they do: that is not what is tested here.
        line.level.removeBlock(siding ? line.at(17, 4) : line.at(27, 9), false);
        line.build(7, 4, rpm);
        return line;
    }

    /** Straight on: the left rail has no gap, and the shoes on the right are on the rail of the siding until that is out of reach. */
    @GameTest(template = "line", timeoutTicks = 600, batch = "shoes")
    public static void shoesStraightOverTurnout(GameTestHelper t) {
        run(t, turnout("straight", t, SLOW, false), where -> where.x > 50, where -> Math.abs(where.z - 4.5) < 1, 0, GAP);
    }

    /** Into the siding: there it is the right rail that has no gap, though it is two rails, one after the other. */
    @GameTest(template = "line", timeoutTicks = 600, batch = "shoes")
    public static void shoesOverTurnoutToSiding(GameTestHelper t) {
        run(t, turnout("siding", t, SLOW, true), where -> where.x > 50, where -> Math.abs(where.z - 9.5) < 1, GAP, 0);
    }

    /** The same at twice the speed, where a shoe that is late by a tick is late by more than half a block. */
    @GameTest(template = "line", timeoutTicks = 600, batch = "shoes")
    public static void shoesFastOverTurnout(GameTestHelper t) {
        run(t, turnout("fast straight", t, FAST, false), where -> where.x > 50, where -> Math.abs(where.z - 4.5) < 1, 0, GAP);
    }

    @GameTest(template = "line", timeoutTicks = 600, batch = "shoes")
    public static void shoesFastOverTurnoutToSiding(GameTestHelper t) {
        run(t, turnout("fast siding", t, FAST, true), where -> where.x > 50, where -> Math.abs(where.z - 9.5) < 1, GAP, 0);
    }
}
