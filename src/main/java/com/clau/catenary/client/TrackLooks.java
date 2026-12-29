package com.clau.catenary.client;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.track.Sleepers;
import com.clau.catenary.track.Railway;
import com.simibubi.create.CreateClient;
import com.simibubi.create.content.trains.track.TrackBlockEntity;
import dev.engine_room.flywheel.lib.visualization.VisualizationHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * How the track of this mod is drawn, and what a client knows of the looks that players have given its sleepers. The
 * chunks are meshed on other threads, which ask here: the maps are made for that.
 */
public final class TrackLooks {
    static final Map<BlockPos, BlockState> BLOCKS = new ConcurrentHashMap<>();
    static final Map<Sleepers.Curve, BlockState> CURVES = new ConcurrentHashMap<>();
    /** What each chunk was told last, to take it away when it is told again or goes. */
    private static final Map<Long, Sleepers.Told> CHUNKS = new HashMap<>();
    private static final ResourceLocation RAIL = ResourceLocation.fromNamespaceAndPath(PowerGridCatenary.ID, "block/track/railway_rail");
    private static volatile TextureAtlasSprite sleeper, rail;
    /** The picture a block shows on each of its faces. */
    private static final Map<BlockState, TextureAtlasSprite[]> FACES = new ConcurrentHashMap<>();

    private TrackLooks() {
    }

    /**
     * Before any model is baked: the model of a track block goes through the one of Create, which is what leans a
     * straight piece over where a slope begins, and through ours on top of it.
     */
    public static void init() {
        CreateClient.MODEL_SWAPPER.getCustomBlockModels().register(ResourceLocation.fromNamespaceAndPath(PowerGridCatenary.ID, "railway_track"), RailwayTrackModel::new);
        Sleepers.receiver = TrackLooks::tell;
        Sleepers.clientBlocks = BLOCKS::get;
        Sleepers.clientCurves = CURVES::get;
        com.clau.catenary.interlocking.PointMachineBlockEntity.bladesTold = HiddenRails::set;
        OtherStands.init();
    }

    /** For a ponder scene: gives the sleepers of a piece a look, or with {@code null} none; what they had before. */
    public static BlockState show(BlockPos pos, BlockState look) {
        return look == null ? BLOCKS.remove(pos) : BLOCKS.put(pos.immutable(), look);
    }

    /** The server tells what a chunk keeps: in place of what it told of it before. */
    static void tell(Sleepers.Told told) {
        Set<BlockPos> changed = new HashSet<>();
        Sleepers.Told before = told.blocks().isEmpty() && told.curves().isEmpty() ? CHUNKS.remove(told.chunk()) : CHUNKS.put(told.chunk(), told);
        if (before != null) {
            for (var block : before.blocks())
                if (BLOCKS.remove(block.pos()) != null)
                    changed.add(block.pos());
            for (var curve : before.curves()) {
                CURVES.remove(Sleepers.Curve.of(curve.a(), curve.b()));
                changed.add(curve.a());
                changed.add(curve.b());
            }
        }
        for (var block : told.blocks()) {
            BLOCKS.put(block.pos(), block.look());
            changed.add(block.pos());
        }
        for (var curve : told.curves()) {
            CURVES.put(Sleepers.Curve.of(curve.a(), curve.b()), curve.look());
            changed.add(curve.a());
            changed.add(curve.b());
        }
        redraw(changed);
    }

    /** Has these pieces of track drawn again, and the curves that start at them. */
    static void redraw(Iterable<BlockPos> pieces) {
        var level = Minecraft.getInstance().level;
        if (level == null)
            return;
        for (BlockPos pos : pieces) {
            if (!level.isLoaded(pos))
                continue;
            BlockState state = level.getBlockState(pos);
            level.sendBlockUpdated(pos, state, state, 8);
            if (level.getBlockEntity(pos) instanceof TrackBlockEntity track)
                VisualizationHelper.queueUpdate(track);
        }
    }

    static void forget(long chunk) {
        Sleepers.Told before = CHUNKS.remove(chunk);
        if (before == null)
            return;
        before.blocks().forEach(block -> BLOCKS.remove(block.pos()));
        before.curves().forEach(curve -> CURVES.remove(Sleepers.Curve.of(curve.a(), curve.b())));
    }

    static void clear() {
        HiddenRails.clear();
        OtherStands.clear();
        CHUNKS.clear();
        BLOCKS.clear();
        CURVES.clear();
    }

    /** The models were baked anew, and with them the pictures. */
    static void baked() {
        sleeper = rail = null;
        FACES.clear();
        Curves.clear();
    }

    static TextureAtlasSprite sleeper() {
        TextureAtlasSprite sprite = sleeper;
        if (sprite == null)
            sleeper = sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(Railway.SLEEPER);
        return sprite;
    }

    static TextureAtlasSprite rail() {
        TextureAtlasSprite sprite = rail;
        if (sprite == null)
            rail = sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(RAIL);
        return sprite;
    }

    /** The picture that a block shows on a face. */
    static TextureAtlasSprite face(BlockState look, Direction face) {
        return FACES.computeIfAbsent(look, state -> {
            var model = Minecraft.getInstance().getBlockRenderer().getBlockModel(state);
            TextureAtlasSprite[] faces = new TextureAtlasSprite[6];
            for (Direction side : Direction.values()) {
                List<BakedQuad> quads = model.getQuads(state, side, RandomSource.create(42), ModelData.EMPTY, null);
                faces[side.ordinal()] = quads.isEmpty() ? model.getParticleIcon(ModelData.EMPTY) : quads.getFirst().getSprite();
            }
            return faces;
        })[face.ordinal()];
    }

    /** The same faces, with those of the sleepers showing the block they were given instead of their own picture. */
    static List<BakedQuad> dress(List<BakedQuad> quads, BlockState look) {
        TextureAtlasSprite own = sleeper();
        List<BakedQuad> dressed = new ArrayList<>(quads.size());
        for (BakedQuad quad : quads) {
            if (quad.getSprite() != own) {
                dressed.add(quad);
                continue;
            }
            TextureAtlasSprite other = face(look, quad.getDirection());
            int[] vertices = quad.getVertices().clone();
            int stride = vertices.length / 4;
            for (int i = 0; i < 4; i++) {
                float u = Float.intBitsToFloat(vertices[i * stride + 4]), v = Float.intBitsToFloat(vertices[i * stride + 5]);
                vertices[i * stride + 4] = Float.floatToRawIntBits(other.getU((u - own.getU0()) / (own.getU1() - own.getU0())));
                vertices[i * stride + 5] = Float.floatToRawIntBits(other.getV((v - own.getV0()) / (own.getV1() - own.getV0())));
            }
            dressed.add(new BakedQuad(vertices, -1, quad.getDirection(), other, quad.isShade(), quad.hasAmbientOcclusion()));
        }
        return dressed;
    }
}
