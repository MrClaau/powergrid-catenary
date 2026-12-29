package com.clau.catenary.client;

import com.clau.catenary.track.Sleepers;
import com.clau.catenary.track.Railway;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.trains.track.BezierConnection;
import dev.engine_room.flywheel.api.material.CardinalLightingMode;
import dev.engine_room.flywheel.lib.material.LightShaders;
import dev.engine_room.flywheel.api.model.Model;
import dev.engine_room.flywheel.lib.instance.TransformedInstance;
import dev.engine_room.flywheel.lib.material.SimpleMaterial;
import dev.engine_room.flywheel.lib.model.ModelUtil;
import dev.engine_room.flywheel.lib.model.baked.BakedModelBuilder;
import dev.engine_room.flywheel.lib.util.RendererReloadCache;
import net.createmod.catnip.data.Couple;
import net.createmod.catnip.render.SuperBufferFactory;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The curves of our track. Create draws a curve piece by piece from three models that belong to the kind of track: a
 * sleeper and a length of each rail. The mixins into its two ways of drawing them ask here, to put in the sleeper a
 * player chose for that curve and to leave out the rail that the blade of a switch stands for.
 */
public final class Curves {
    /** The sleeper of a curve dressed as a block, for each way of drawing. */
    private static final RendererReloadCache<BlockState, Model> MODELS = new RendererReloadCache<>(look ->
            new BakedModelBuilder(new Dressed(Railway.TRACK.getModelHolder().tie().get(), look)).materialFunc((renderType, shaded, ambientOcclusion) -> {
                var material = ModelUtil.getMaterial(renderType, shaded, ambientOcclusion);
                return material == null ? null : SimpleMaterial.builderOf(material).light(LightShaders.FLAT)
                        .cardinalLightingMode(shaded ? CardinalLightingMode.CHUNK : CardinalLightingMode.OFF).build();
            }).build());
    private static final Map<BlockState, SuperByteBuffer> BUFFERS = new ConcurrentHashMap<>();
    /** Where a piece that is not to be seen is drawn: all of it in one point. */
    public static final PoseStack.Pose NOWHERE = nowhere();

    private Curves() {
    }

    private static PoseStack.Pose nowhere() {
        PoseStack pose = new PoseStack();
        pose.scale(0, 0, 0);
        return pose.last();
    }

    static void clear() {
        BUFFERS.clear();
    }

    private static BlockState look(BezierConnection curve) {
        if (TrackLooks.CURVES.isEmpty() || curve.getMaterial() != Railway.TRACK)
            return null;
        return TrackLooks.CURVES.get(Sleepers.Curve.of(curve.bePositions.getFirst(), curve.bePositions.getSecond()));
    }

    /** The sleeper for this curve where instances are drawn, or {@code null} for the one of its track. */
    public static Model tie(BezierConnection curve) {
        BlockState look = look(curve);
        return look == null ? null : MODELS.get(look);
    }

    /** The same where they are not. */
    public static SuperByteBuffer tieBuffer(BezierConnection curve) {
        BlockState look = look(curve);
        return look == null ? null : BUFFERS.computeIfAbsent(look, state ->
                SuperBufferFactory.getInstance().createForBlock(new Dressed(Railway.TRACK.getModelHolder().tie().get(), state), Blocks.AIR.defaultBlockState(), new PoseStack()));
    }

    /** Where instances are drawn: the lengths of rail of a curve that a switch stands for are made nothing, and the sleepers. */
    public static void hide(BezierConnection curve, TransformedInstance[] ties, TransformedInstance[] left, TransformedInstance[] right) {
        HiddenRails.Range range = HiddenRails.of(curve);
        if (range == null)
            return;
        TransformedInstance[] rail = range.first() ? left : right;
        for (int i = 0; i < rail.length; i++)
            if (rail[i] != null && range.rail(i))
                rail[i].setZeroTransform().setChanged();
        for (int i = 0; ties != null && i < ties.length; i++)
            if (ties[i] != null && range.tie(i))
                ties[i].setZeroTransform().setChanged();
    }

    /** Where they are not: whether this length of rail, told by where Create keeps its place, is one of those. */
    public static boolean hidden(BezierConnection curve, Couple<?> rails, boolean first) {
        HiddenRails.Range range = HiddenRails.of(curve);
        if (range == null || range.first() != first)
            return false;
        var all = curve.getBakedSegments().railTransforms;
        // The piece that an instance of number i draws is kept at i + 1.
        for (int i = 1; i < all.length; i++)
            if (all[i] == rails)
                return range.rail(i - 1);
        return false;
    }

    /** The same for a sleeper. */
    public static boolean bare(BezierConnection curve, PoseStack.Pose tie) {
        HiddenRails.Range range = HiddenRails.of(curve);
        if (range == null || range.tiesTo() <= range.tiesFrom())
            return false;
        var all = curve.getBakedSegments().tieTransform;
        for (int i = Math.max(0, range.tiesFrom()) + 1; i <= range.tiesTo() && i < all.length; i++)
            if (all[i] == tie)
                return true;
        return false;
    }

    /** A model with its sleepers showing a block. */
    private static final class Dressed extends BakedModelWrapper<BakedModel> {
        private final BlockState look;

        Dressed(BakedModel model, BlockState look) {
            super(model);
            this.look = look;
        }

        @Override
        public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource rand) {
            return TrackLooks.dress(super.getQuads(state, side, rand), look);
        }

        @Override
        public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource rand, ModelData data, RenderType renderType) {
            return TrackLooks.dress(super.getQuads(state, side, rand, data, renderType), look);
        }
    }
}
