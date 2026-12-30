package com.clau.catenary.client;

import com.simibubi.create.content.trains.track.TrackBlock;
import com.simibubi.create.content.trains.track.TrackModel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;

import java.util.ArrayList;
import java.util.List;

/**
 * The model of a piece of our track as it lies in the world: the one of Create, which leans it where a slope begins,
 * with its sleepers showing the block a player gave them, and without the rail that the blade of a switch stands for.
 */
public class RailwayTrackModel extends TrackModel {
    private static final ModelProperty<BlockState> SLEEPER = new ModelProperty<>();
    /** Which of its rails are not drawn: 1 for the one on the lower side of its line, 2 for the other; see {@link #side}. */
    private static final ModelProperty<Integer> HIDDEN = new ModelProperty<>();
    /** Where it is bent, at the foot or the top of a slope of blocks: see {@link Bends}. */
    private static final ModelProperty<List<Bends.Bend>> BENDS = new ModelProperty<>();
    /** Where the heads of its rails are cut for the flanges of a track that crosses it: see {@link Notches}. */
    private static final ModelProperty<List<Notches.Groove>> GROOVES = new ModelProperty<>();
    /** How far from the middle of a rail a face can be and still be of the rail: its foot is this wide, in blocks. */
    private static final double FOOT = 1.8 / 16;

    public RailwayTrackModel(BakedModel model) {
        super(model);
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        data = super.getModelData(level, pos, state, data);
        BlockState look = TrackLooks.BLOCKS.get(pos);
        Integer hidden = HiddenRails.BLOCKS.get(pos);
        List<Bends.Bend> bends = Bends.of(level, pos, state);
        List<Notches.Groove> grooves = Notches.of(level, pos, state);
        if (look == null && hidden == null && bends.isEmpty() && grooves.isEmpty())
            return data;
        var with = data.derive();
        if (look != null)
            with.with(SLEEPER, look);
        if (hidden != null)
            with.with(HIDDEN, hidden);
        if (!bends.isEmpty())
            with.with(BENDS, bends);
        if (!grooves.isEmpty())
            with.with(GROOVES, grooves);
        return with.build();
    }

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource rand, ModelData data, RenderType renderType) {
        List<BakedQuad> quads = super.getQuads(state, side, rand, data, renderType);
        BlockState look = data.get(SLEEPER);
        Integer hidden = data.get(HIDDEN);
        List<Bends.Bend> bends = data.get(BENDS);
        List<Notches.Groove> grooves = data.get(GROOVES);
        if (quads.isEmpty() || state == null || look == null && hidden == null && bends == null && grooves == null)
            return quads;
        if (hidden != null && state.hasProperty(TrackBlock.SHAPE)) {
            var axes = state.getValue(TrackBlock.SHAPE).getAxes();
            if (axes.size() == 1) {
                List<BakedQuad> left = new ArrayList<>(quads.size());
                var rail = TrackLooks.rail();
                for (BakedQuad quad : quads)
                    if (quad.getSprite() != rail || !hides(quad, axes.getFirst(), hidden))
                        left.add(quad);
                quads = left;
            }
        }
        if (look != null)
            quads = TrackLooks.dress(quads, look);
        if (grooves != null)
            quads = Notches.cut(quads, grooves);
        return bends == null ? quads : Bends.bend(quads, bends);
    }

    /** The side of a line that runs along this axis through the middle of a block: 1 for one and -1 for the other, from the block's corner. */
    public static double side(Vec3 axis, double x, double z) {
        return (x - 0.5) * -axis.z + (z - 0.5) * axis.x;
    }

    /** Whether a face of the picture of rails is of a rail that is not drawn: the rails are the same distance to each side. */
    private static boolean hides(BakedQuad quad, Vec3 axis, int hidden) {
        int[] vertices = quad.getVertices();
        int stride = vertices.length / 4;
        double x = 0, z = 0;
        for (int i = 0; i < 4; i++) {
            x += Float.intBitsToFloat(vertices[i * stride]) / 4;
            z += Float.intBitsToFloat(vertices[i * stride + 2]) / 4;
        }
        double flat = Math.hypot(axis.x, axis.z);
        if (flat < 1e-6)
            return false;
        double across = side(axis, x, z) / flat;
        if (Math.abs(Math.abs(across) - HiddenRails.GAUGE) > FOOT)
            return false;
        return (hidden & (across > 0 ? 2 : 1)) != 0;
    }
}
