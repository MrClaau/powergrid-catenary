package com.clau.catenary.thirdrail;

import com.clau.catenary.rail.TrackPiece;
import com.clau.catenary.rail.Tracks;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * Where a third rail starts or ends.
 *
 * @param track a point in the middle of the track
 * @param rail  the top of the third rail beside it
 * @param post  the post that is there already
 */
public record Anchor(Vec3 track, Vec3 rail, Optional<BlockPos> post) {
    public static final Codec<Anchor> CODEC = RecordCodecBuilder.create(i -> i.group(
            Vec3.CODEC.fieldOf("track").forGetter(Anchor::track), Vec3.CODEC.fieldOf("rail").forGetter(Anchor::rail),
            BlockPos.CODEC.optionalFieldOf("post").forGetter(Anchor::post)).apply(i, Anchor::new));
    private static final StreamCodec<ByteBuf, Vec3> POINT = StreamCodec.composite(ByteBufCodecs.DOUBLE, Vec3::x,
            ByteBufCodecs.DOUBLE, Vec3::y, ByteBufCodecs.DOUBLE, Vec3::z, Vec3::new);
    public static final StreamCodec<ByteBuf, Anchor> STREAM_CODEC = StreamCodec.composite(POINT, Anchor::track, POINT, Anchor::rail,
            ByteBufCodecs.optional(BlockPos.STREAM_CODEC), Anchor::post, Anchor::new);

    /** How far from the middle of a track a click still counts for it. */
    private static final double REACH = 2.9;
    /** From the tip of the sleepers to the middle of the rail. */
    private static final double CLEAR = 0.278;

    /**
     * For a click on a post, on a track or on the ground beside one.
     *
     * @param eyes decide the side if the click is right in the middle of the track
     */
    @Nullable
    public static Anchor at(Level level, BlockPos pos, Vec3 hit, Vec3 eyes) {
        if (level.getBlockEntity(pos) instanceof RailPostBlockEntity post)
            return post.anchor();
        var spots = Tracks.spotsNear(level, hit, REACH, piece -> piece.sleeper() > 0);
        if (spots.isEmpty())
            return null;
        TrackPiece piece = spots.getFirst().piece();
        double t = spots.getFirst().t();
        Vec3 at = piece.at(t), up = piece.up(t), out = piece.along(t).cross(up).normalize();
        double side = hit.subtract(at).dot(out);
        if (Math.abs(side) < 0.2)
            side = eyes.subtract(at).dot(out);
        return new Anchor(at, rail(at, up, side < 0 ? out.scale(-1) : out, piece.sleeper()), Optional.empty());
    }

    /** It stands just clear of the sleepers, a little higher than the running rails. */
    static Vec3 rail(Vec3 track, Vec3 up, Vec3 out, double sleeper) {
        return track.add(out.scale(sleeper + CLEAR)).add(up.scale(RailLayout.HEIGHT));
    }

    Vec3 out() {
        return rail.subtract(track);
    }
}
