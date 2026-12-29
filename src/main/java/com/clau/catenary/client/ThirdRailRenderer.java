package com.clau.catenary.client;

import com.clau.catenary.thirdrail.RailLayout;
import com.clau.catenary.thirdrail.ThirdRailEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.TreeSet;

/** A steel rail with a worn top on insulators, with sloping ends and a cable from each post. */
public class ThirdRailRenderer extends EntityRenderer<ThirdRailEntity> {
    private static final ResourceLocation WORN = ResourceLocation.withDefaultNamespace("block/iron_block"),
            STEEL = ResourceLocation.withDefaultNamespace("block/gray_concrete"),
            CERAMIC = ResourceLocation.withDefaultNamespace("block/white_terracotta"),
            CABLE = ResourceLocation.withDefaultNamespace("block/black_concrete");
    /** Of the head, the web and the foot: the middle below the top of the rail, the height and the width. */
    private static final double[][] PROFILE = {{0.045, 0.09, 0.13}, {0.13, 0.08, 0.05}, {0.185, 0.03, 0.2}};
    private static final double FOOT = 0.2;
    /** Between two insulators, and between a gap and the first of them. */
    private static final double SPACING = 2, FIRST = 0.75;
    private static final double RAMP = 1.2, FAR = 64;

    public ThirdRailRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(ThirdRailEntity rail) {
        return InventoryMenu.BLOCK_ATLAS;
    }

    @Override
    public void render(ThirdRailEntity rail, float yaw, float partialTicks, PoseStack pose, MultiBufferSource buffers, int light) {
        if (!rail.hasPath() || rail.isOverheated())
            return;
        var atlas = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS);
        TextureAtlasSprite worn = atlas.apply(WORN), steel = atlas.apply(STEEL), ceramic = atlas.apply(CERAMIC), cable = atlas.apply(CABLE);
        var buffer = buffers.getBuffer(RenderType.entitySolid(InventoryMenu.BLOCK_ATLAS));
        Level level = rail.level();
        Vec3 origin = rail.position();
        boolean far = rail.getBoundingBox().distanceToSqr(entityRenderDispatcher.camera.getPosition()) > FAR * FAR;

        for (var run : rail.runs()) {
            var stops = new TreeSet<>(rail.stops(run, 1));
            if (rail.isOpenStart(run) && run.from() + RAMP < run.to())
                stops.add(run.from() + RAMP);
            if (rail.isOpenEnd(run) && run.to() - RAMP > run.from())
                stops.add(run.to() - RAMP);
            Vec3 last = null, lastSide = null;
            for (double stop : stops) {
                if (last != null && stop - stops.lower(stop) < 1e-4)
                    continue;
                Vec3 at = rail.at(stop).subtract(origin).subtract(0, rail.drop(run, stop), 0);
                Vec3 along = rail.direction(Math.max(run.from(), stop - 0.01)).add(rail.direction(Math.min(run.to(), stop + 0.01)));
                Vec3 side = new Vec3(-along.z, 0, along.x).normalize();
                if (last != null) {
                    int bright = light(level, last.add(at).scale(0.5).add(origin));
                    var top = new Brush(pose, buffer, worn, bright, OverlayTexture.NO_OVERLAY);
                    var body = new Brush(pose, buffer, steel, bright, OverlayTexture.NO_OVERLAY);
                    boolean first = last.equals(rail.at(run.from()).subtract(origin).subtract(0, rail.drop(run, run.from()), 0));
                    for (int i = 0; i < (far ? 1 : PROFILE.length); i++)
                        piece(i == 0 ? top : body, body, PROFILE[i], last, lastSide, at, side, first, stop >= run.to() - 1e-6);
                }
                last = at;
                lastSide = side;
            }
            if (far)
                continue;
            double length = run.to() - run.from();
            int count = Math.max(1, (int) Math.round((length - 2 * FIRST) / SPACING));
            for (int i = 0; i <= count; i++) {
                double stop = run.from() + FIRST + (length - 2 * FIRST) * i / count;
                Vec3 foot = rail.at(stop).subtract(origin).subtract(0, FOOT + rail.drop(run, stop), 0);
                double ground = rail.at(stop).y - origin.y - RailLayout.HEIGHT;
                var brush = new Brush(pose, buffer, ceramic, light(level, rail.at(stop)), OverlayTexture.NO_OVERLAY);
                var base = brush.with(steel);
                base.bar(new Vec3(foot.x, ground, foot.z), new Vec3(foot.x, ground + 0.05, foot.z), 0.26, 0.26);
                brush.bar(new Vec3(foot.x, ground + 0.05, foot.z), foot, 0.12, 0.12);
                brush.bar(new Vec3(foot.x, ground + 0.1, foot.z), new Vec3(foot.x, ground + 0.15, foot.z), 0.18, 0.18);
            }
        }
        if (far)
            return;
        for (int i = 0; i < 2; i++) {
            var end = i == 0 ? rail.getEndpoint1() : rail.getEndpoint2();
            if (end == null || !end.isValid(level))
                continue;
            // A post may stand a little way along its rail, and feeds it right beside itself.
            Vec3 post = end.getExactPosition(level), foot = rail.at(rail.beside(post)).subtract(0, 0.17, 0);
            var brush = new Brush(pose, buffer, cable, light(level, foot), OverlayTexture.NO_OVERLAY);
            Vec3 middle = foot.lerp(post, 0.5).subtract(0, 0.1, 0);
            brush.bar(foot.subtract(origin), middle.subtract(origin), 0.05, 0.05);
            brush.bar(middle.subtract(origin), post.subtract(origin), 0.05, 0.05);
        }
    }

    /** The top of the head is worn bright, its sides are not. */
    private static void piece(Brush top, Brush body, double[] profile, Vec3 a, Vec3 sideA, Vec3 b, Vec3 sideB, boolean start, boolean end) {
        double up = -profile[0] + profile[1] / 2, down = -profile[0] - profile[1] / 2, half = profile[2] / 2, length = a.distanceTo(b);
        Vec3[] from = ring(a, sideA, up, down, half), to = ring(b, sideB, up, down, half);
        Vec3 side = sideA.add(sideB).normalize(), along = b.subtract(a).normalize();
        Vec3[] normals = {new Vec3(0, 1, 0), side.scale(-1), new Vec3(0, -1, 0), side};
        for (int i = 0; i < 4; i++) {
            int k = (i + 1) % 4;
            (i == 0 ? top : body).quad(normals[i], length, i % 2 == 0 ? profile[2] : profile[1], from[i], from[k], to[k], to[i]);
        }
        if (start)
            body.quad(along.scale(-1), profile[2], profile[1], from);
        if (end)
            body.quad(along, profile[2], profile[1], to);
    }

    private static Vec3[] ring(Vec3 at, Vec3 side, double up, double down, double half) {
        Vec3 w = side.scale(half);
        return new Vec3[]{at.add(0, up, 0).add(w), at.add(0, up, 0).subtract(w), at.add(0, down, 0).subtract(w), at.add(0, down, 0).add(w)};
    }

    private static int light(Level level, Vec3 at) {
        return LevelRenderer.getLightColor(level, BlockPos.containing(at.x, at.y + 0.1, at.z));
    }
}
