package com.clau.catenary.track;

import com.clau.catenary.PowerGridCatenary;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.simibubi.create.content.trains.track.TrackBlock;
import com.simibubi.create.content.trains.track.TrackBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.event.level.ChunkWatchEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * The block that the sleepers of a piece of track look like, where a player has given them one. A plain piece of track
 * has no block entity to keep it in, and has to have none, or Create would not take it for a plain piece: so it is
 * kept with the chunk, by where the piece is, and a curve by the two blocks it joins. The clients are told chunk by
 * chunk, as they are sent each chunk and whenever something in it changes.
 */
public final class Sleepers {
    /** How far a second click carries the look along the track, in pieces. */
    public static final int SPREAD = 64;

    private Sleepers() {
    }

    /** A curve, by the two blocks it joins: the lower one first, so that both ends name it alike. */
    public record Curve(BlockPos a, BlockPos b) {
        public static Curve of(BlockPos one, BlockPos other) {
            return one.compareTo(other) <= 0 ? new Curve(one.immutable(), other.immutable()) : new Curve(other.immutable(), one.immutable());
        }
    }

    public record OfBlock(BlockPos pos, BlockState look) {
        private static final Codec<OfBlock> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockPos.CODEC.fieldOf("pos").forGetter(OfBlock::pos), BlockState.CODEC.fieldOf("look").forGetter(OfBlock::look)).apply(i, OfBlock::new));
        private static final StreamCodec<RegistryFriendlyByteBuf, OfBlock> STREAM = StreamCodec.composite(
                BlockPos.STREAM_CODEC, OfBlock::pos, ByteBufCodecs.idMapper(Block.BLOCK_STATE_REGISTRY), OfBlock::look, OfBlock::new);
    }

    public record OfCurve(BlockPos a, BlockPos b, BlockState look) {
        private static final Codec<OfCurve> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockPos.CODEC.fieldOf("a").forGetter(OfCurve::a), BlockPos.CODEC.fieldOf("b").forGetter(OfCurve::b),
                BlockState.CODEC.fieldOf("look").forGetter(OfCurve::look)).apply(i, OfCurve::new));
        private static final StreamCodec<RegistryFriendlyByteBuf, OfCurve> STREAM = StreamCodec.composite(
                BlockPos.STREAM_CODEC, OfCurve::a, BlockPos.STREAM_CODEC, OfCurve::b, ByteBufCodecs.idMapper(Block.BLOCK_STATE_REGISTRY), OfCurve::look, OfCurve::new);
    }

    /** What a chunk keeps: the looks of the pieces in it, and of the curves whose lower end is in it. */
    public static final class Chosen {
        final Map<BlockPos, BlockState> blocks = new HashMap<>();
        final Map<Curve, BlockState> curves = new HashMap<>();

        public Chosen() {
        }

        private Chosen(List<OfBlock> blocks, List<OfCurve> curves) {
            blocks.forEach(b -> this.blocks.put(b.pos(), b.look()));
            curves.forEach(c -> this.curves.put(Curve.of(c.a(), c.b()), c.look()));
        }

        public boolean isEmpty() {
            return blocks.isEmpty() && curves.isEmpty();
        }

        private List<OfBlock> listBlocks() {
            List<OfBlock> list = new ArrayList<>();
            blocks.forEach((pos, look) -> list.add(new OfBlock(pos, look)));
            return list;
        }

        private List<OfCurve> listCurves() {
            List<OfCurve> list = new ArrayList<>();
            curves.forEach((curve, look) -> list.add(new OfCurve(curve.a(), curve.b(), look)));
            return list;
        }
    }

    public static final Codec<Chosen> CODEC = RecordCodecBuilder.create(i -> i.group(
            OfBlock.CODEC.listOf().fieldOf("blocks").forGetter(Chosen::listBlocks),
            OfCurve.CODEC.listOf().fieldOf("curves").forGetter(Chosen::listCurves)).apply(i, Chosen::new));

    /** To a client: all that a chunk keeps, in place of what it was told of that chunk before. */
    public record Told(long chunk, List<OfBlock> blocks, List<OfCurve> curves) implements CustomPacketPayload {
        public static final Type<Told> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(PowerGridCatenary.ID, "sleepers"));
        private static final StreamCodec<RegistryFriendlyByteBuf, Told> STREAM = StreamCodec.composite(
                ByteBufCodecs.VAR_LONG, Told::chunk, OfBlock.STREAM.apply(ByteBufCodecs.list()), Told::blocks,
                OfCurve.STREAM.apply(ByteBufCodecs.list()), Told::curves, Told::new);

        @Override
        public Type<Told> type() {
            return TYPE;
        }
    }

    /** What a client does with what it is told. Set on the client. */
    public static Consumer<Told> receiver = told -> {
    };
    /** On a client: the look of a piece, and of a curve. Set on the client. */
    public static Function<BlockPos, BlockState> clientBlocks = pos -> null;
    public static Function<Curve, BlockState> clientCurves = curve -> null;

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(Told.TYPE, Told.STREAM, (told, context) -> context.enqueueWork(() -> receiver.accept(told)));
    }

    /** A player has just been sent a chunk: what it keeps goes after it. */
    public static void onWatch(ChunkWatchEvent.Sent event) {
        Chosen chosen = event.getChunk().getExistingDataOrNull(PowerGridCatenary.SLEEPERS.get());
        if (chosen != null && !chosen.isEmpty())
            PacketDistributor.sendToPlayer(event.getPlayer(), told(event.getChunk().getPos(), chosen));
    }

    private static Told told(ChunkPos pos, Chosen chosen) {
        return new Told(pos.toLong(), chosen.listBlocks(), chosen.listCurves());
    }

    /** Whether sleepers can look like this block: a whole block, drawn as blocks are. */
    public static boolean fits(Block block) {
        BlockState state = block.defaultBlockState();
        return !(block instanceof TrackBlock) && state.getRenderShape() == RenderShape.MODEL
                && state.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
    }

    /** The look of the sleepers of a piece of track, or {@code null} for their own. */
    public static BlockState at(Level level, BlockPos pos) {
        if (level.isClientSide)
            return clientBlocks.apply(pos);
        Chosen chosen = level.getChunkAt(pos).getExistingDataOrNull(PowerGridCatenary.SLEEPERS.get());
        return chosen == null ? null : chosen.blocks.get(pos);
    }

    /** The look of the sleepers of a curve, or {@code null} for their own. */
    public static BlockState of(Level level, Curve curve) {
        if (level.isClientSide)
            return clientCurves.apply(curve);
        Chosen chosen = level.getChunkAt(curve.a()).getExistingDataOrNull(PowerGridCatenary.SLEEPERS.get());
        return chosen == null ? null : chosen.curves.get(curve);
    }

    private static boolean put(ServerLevel level, BlockPos pos, BlockState look, Set<LevelChunk> touched) {
        LevelChunk chunk = level.getChunkAt(pos);
        if (look == null && !chunk.hasData(PowerGridCatenary.SLEEPERS.get()))
            return false;
        Chosen chosen = chunk.getData(PowerGridCatenary.SLEEPERS.get());
        BlockState was = look == null ? chosen.blocks.remove(pos) : chosen.blocks.put(pos.immutable(), look);
        if (Objects.equals(was, look))
            return false;
        chunk.setUnsaved(true);
        touched.add(chunk);
        return true;
    }

    private static boolean put(ServerLevel level, Curve curve, BlockState look, Set<LevelChunk> touched) {
        LevelChunk chunk = level.getChunkAt(curve.a());
        if (look == null && !chunk.hasData(PowerGridCatenary.SLEEPERS.get()))
            return false;
        Chosen chosen = chunk.getData(PowerGridCatenary.SLEEPERS.get());
        BlockState was = look == null ? chosen.curves.remove(curve) : chosen.curves.put(curve, look);
        if (Objects.equals(was, look))
            return false;
        chunk.setUnsaved(true);
        touched.add(chunk);
        return true;
    }

    private static void tell(ServerLevel level, Set<LevelChunk> touched) {
        for (LevelChunk chunk : touched)
            PacketDistributor.sendToPlayersTrackingChunk(level, chunk.getPos(), told(chunk.getPos(), chunk.getData(PowerGridCatenary.SLEEPERS.get())));
    }

    /** The curves of our track that start at a piece of it: the blocks at their far ends. */
    private static List<BlockPos> curves(Level level, BlockPos pos) {
        List<BlockPos> ends = new ArrayList<>();
        if (level.getBlockEntity(pos) instanceof TrackBlockEntity track)
            track.getConnections().forEach((end, curve) -> {
                if (curve.getMaterial() == Railway.TRACK)
                    ends.add(end);
            });
        return ends;
    }

    /** The pieces of our track that a piece goes on to, lying flat or up and down a slope; not over its curves. */
    private static List<BlockPos> next(Level level, BlockPos pos, BlockState state) {
        List<BlockPos> next = new ArrayList<>();
        for (var axis : state.getValue(TrackBlock.SHAPE).getAxes())
            for (int way = -1; way <= 1; way += 2) {
                BlockPos flat = pos.offset((int) Math.signum(axis.x) * way, 0, (int) Math.signum(axis.z) * way);
                for (int up : new int[]{0, 1, -1})
                    if (level.getBlockState(flat.above(up)).getBlock() instanceof RailwayTrackBlock) {
                        next.add(flat.above(up));
                        break;
                    }
            }
        return next;
    }

    /**
     * A player gives the sleepers of a piece a look, or with {@code null} takes it away. The first time it is the piece
     * and the curves that start at it; on a piece that has that look already, it is carried along the track from there.
     * @param along whether it may be carried along
     * @return how many pieces and curves changed
     */
    public static int paint(ServerLevel level, BlockPos pos, BlockState look, boolean along) {
        Set<LevelChunk> touched = new HashSet<>();
        int changed = 0;
        boolean had = Objects.equals(at(level, pos), look);
        for (BlockPos end : curves(level, pos))
            had &= Objects.equals(of(level, Curve.of(pos, end)), look);
        if (!had) {
            if (put(level, pos, look, touched))
                changed++;
            for (BlockPos end : curves(level, pos))
                if (put(level, Curve.of(pos, end), look, touched))
                    changed++;
        } else if (along) {
            Map<BlockPos, Integer> reached = new HashMap<>();
            ArrayDeque<BlockPos> open = new ArrayDeque<>();
            reached.put(pos.immutable(), 0);
            open.add(pos.immutable());
            while (!open.isEmpty()) {
                BlockPos here = open.poll();
                int far = reached.get(here);
                BlockState state = level.getBlockState(here);
                if (!(state.getBlock() instanceof RailwayTrackBlock))
                    continue;
                if (put(level, here, look, touched))
                    changed++;
                if (far >= SPREAD)
                    continue;
                List<BlockPos> on = next(level, here, state);
                for (BlockPos end : curves(level, here)) {
                    if (put(level, Curve.of(here, end), look, touched))
                        changed++;
                    on.add(end);
                }
                for (BlockPos there : on)
                    if (level.isLoaded(there) && reached.putIfAbsent(there.immutable(), far + 1) == null)
                        open.add(there.immutable());
            }
        }
        tell(level, touched);
        return changed;
    }

    public static int paint(ServerLevel level, BlockPos pos, BlockState look) {
        return paint(level, pos, look, true);
    }

    /** A piece of track is gone: so is what was kept of it and of its curves. */
    public static void forget(ServerLevel level, BlockPos pos) {
        Set<LevelChunk> touched = new HashSet<>();
        put(level, pos, null, touched);
        // Its curves are kept where their lower end is: here, or in the chunks around.
        for (int dx = -2; dx <= 2; dx++)
            for (int dz = -2; dz <= 2; dz++) {
                ChunkPos near = new ChunkPos(new ChunkPos(pos).x + dx, new ChunkPos(pos).z + dz);
                LevelChunk chunk = level.getChunkSource().getChunkNow(near.x, near.z);
                Chosen chosen = chunk == null ? null : chunk.getExistingDataOrNull(PowerGridCatenary.SLEEPERS.get());
                if (chosen != null && chosen.curves.keySet().removeIf(curve -> curve.a().equals(pos) || curve.b().equals(pos))) {
                    chunk.setUnsaved(true);
                    touched.add(chunk);
                }
            }
        tell(level, touched);
    }
}
