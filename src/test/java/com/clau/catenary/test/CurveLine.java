package com.clau.catenary.test;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.support.CantileverBlock;
import com.clau.catenary.rail.Tracks;
import com.simibubi.create.content.trains.track.BezierConnection;
import com.simibubi.create.content.trains.track.TrackBlock;
import com.simibubi.create.content.trains.track.TrackBlockItem;
import com.simibubi.create.content.trains.track.TrackPlacement;
import com.simibubi.create.content.trains.track.TrackShape;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;
import org.patryk3211.powergrid.electricity.wire.HangingWireEntity;

import java.util.ArrayList;
import java.util.List;

/** Lays Steam 'n' Rails track with curves, and hangs a catenary over it the way a player does. */
final class CurveLine {
    final ServerLevel level;
    final Player player;
    double worstOffset;
    /** Which of the catenary wires it hangs. */
    net.minecraft.world.item.Item wireItem = PowerGridCatenary.CATENARY_WIRE.get();
    /** And which arms. */
    com.clau.catenary.support.CantileverBlock cantilever = PowerGridCatenary.CANTILEVER.get();
    /** How far from the middle of the track the arms go: farther for a train wider than its bogies. */
    double aside = 2.3;
    /** Which track it lays. */
    String trackId = "railways:track_oak";
    /** The track of this mod, unless a run asks for another: -Pvia=create:track. */
    static final String RAILWAY = System.getProperty("catenary.via", "powergrid_catenary:railway_track");

    CurveLine(ServerLevel level, Player player) {
        this.level = level;
        this.player = player;
    }

    void track(BlockPos from, int dx, int dz, int count, TrackShape shape) {
        var block = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(trackId));
        for (int i = 0; i < count; i++)
            level.setBlockAndUpdate(from.offset(dx * i, 0, dz * i), block.defaultBlockState().setValue(TrackBlock.SHAPE, shape));
    }

    /** Both ends are track blocks, and the looks are the ones of a player walking along the curve. */
    List<Vec3> curve(BlockPos from, Vec3 look, BlockPos to, Vec3 lookThere, boolean wide) {
        ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(trackId)), 64);
        if (!TrackBlockItem.select(level, from, look, stack))
            throw new IllegalStateException("cannot start a curve at " + from);
        player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, player.getEyePosition().add(lookThere));
        // The track of this mod is laid wide unless the key is held; here "wide" says what comes out, for any track.
        var info = TrackPlacement.tryConnect(level, player, to, level.getBlockState(to), stack, false, wide != com.clau.catenary.track.Railway.is(stack));
        BezierConnection curve;
        try {
            var field = info.getClass().getDeclaredField("curve");
            field.setAccessible(true);
            curve = (BezierConnection) field.get(info);
            var message = info.getClass().getDeclaredField("message");
            message.setAccessible(true);
            if (curve == null || message.get(info) != null)
                throw new IllegalStateException("no curve from " + from + " to " + to + ": " + message.get(info));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        // Create fills what the curve leaves over at its ends with straight track.
        List<Vec3> points = new ArrayList<>(straight(from.getBottomCenter(), curve.getPosition(0)));
        int steps = (int) Math.ceil(curve.getLength() * 10);
        for (int i = 1; i <= steps; i++)
            points.add(curve.getPosition((double) i / steps));
        points.addAll(straight(points.getLast(), to.getBottomCenter()));
        System.out.printf("CURVE radius=%.1f length=%.1f%n", curve.getRadius(), curve.getLength());
        return points;
    }

    static List<Vec3> straight(Vec3 from, Vec3 to) {
        List<Vec3> points = new ArrayList<>();
        int steps = (int) Math.ceil(from.distanceTo(to) * 10);
        for (int i = 0; i < steps; i++)
            points.add(from.lerp(to, (double) i / steps));
        return points;
    }

    /** A post beside this point of the track, with an arm placed by a click on its side. */
    BlockPos arm(List<Vec3> line, int index, boolean right, int height) {
        Vec3 at = line.get(index);
        Vec3 along = line.get(Math.min(index + 5, line.size() - 1)).subtract(line.get(Math.max(index - 5, 0))).normalize();
        Vec3 out = new Vec3(-along.z, 0, along.x).scale(right ? 1 : -1);
        Direction facing = Direction.getNearest(-out.x, 0, -out.z);
        BlockPos arm = null;
        BlockState state = null;
        double offset = 0;
        // As far out as asked, or nearer if from there the arm does not reach the middle of the track.
        for (double far = aside; far >= 2.29; far -= 0.5) {
            arm = BlockPos.containing(at.add(out.scale(far))).atY((int) Math.floor(at.y) + height);
            BlockPos post = arm.relative(facing.getOpposite());
            for (int y = -height; y <= 2; y++)
                level.setBlockAndUpdate(post.above(y), com.simibubi.create.AllBlocks.METAL_GIRDER.getDefaultState());
            var place = new BlockPlaceContext(level, null, InteractionHand.MAIN_HAND, new ItemStack(cantilever),
                    new BlockHitResult(post.getCenter().relative(facing, 0.5), facing, post, false));
            state = cantilever.getStateForPlacement(place);
            level.setBlockAndUpdate(arm, state);
            Vec3 wire = new BlockWireEndpoint(arm, 0).getExactPosition(level);
            offset = Tracks.pointsIn(level, new AABB(wire, wire).inflate(2, 12, 2)).stream().mapToDouble(p -> p.at().subtract(wire).horizontalDistance()).min().orElse(9);
            if (offset < 0.7 || far - 0.5 < 2.29)
                break;
            level.setBlockAndUpdate(arm, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            for (int y = -height; y <= 2; y++)
                level.setBlockAndUpdate(post.above(y), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
        }
        worstOffset = Math.max(worstOffset, offset);
        Vec3 wire = new BlockWireEndpoint(arm, 0).getExactPosition(level);
        System.out.printf("ARM %s turn %s reach %s%s: %.2f from the middle, arm %.2f square%n", facing, state.getValue(CantileverBlock.TURN), state.getValue(CantileverBlock.REACH),
                state.getValue(CantileverBlock.HALF) ? ".5" : "", offset, Math.abs(wire.subtract(arm.getCenter()).multiply(1, 0, 1).normalize().dot(out)));
        return arm;
    }

    HangingWireEntity wire(BlockPos a, BlockPos b) {
        var wire = HangingWireEntity.create(level, new BlockWireEndpoint(a, 0), new BlockWireEndpoint(b, 0), new ItemStack(wireItem, 10), null);
        level.addFreshEntity(wire);
        return wire;
    }

    /** Arms evenly spaced along the line, joined by wires. The first one can be shared with another line. */
    List<BlockPos> hang(List<Vec3> line, double spacing, boolean right, int height, BlockPos first) {
        double length = 0;
        for (int i = 1; i < line.size(); i++)
            length += line.get(i).distanceTo(line.get(i - 1));
        int spans = (int) Math.ceil(length / spacing);
        List<BlockPos> arms = new ArrayList<>();
        for (int i = 0; i <= spans; i++) {
            BlockPos arm = i == 0 && first != null ? first : arm(line, (line.size() - 1) * i / spans, right, height);
            if (i > 0)
                wire(arms.getLast(), arm);
            arms.add(arm);
        }
        return arms;
    }
}
