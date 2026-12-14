package com.clau.catenary.client;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.light.HeadlightBlock;
import com.clau.catenary.light.LightKind;
import com.clau.catenary.light.TrainLightBlock;
import com.clau.catenary.light.TrainLightBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The haze of light in front of the glass, so that a lit lamp is seen from far away. */
public class TrainLightRenderer extends SafeBlockEntityRenderer<TrainLightBlockEntity> {
    private static final RenderType HALO = RenderType.eyes(
            ResourceLocation.fromNamespaceAndPath(PowerGridCatenary.ID, "textures/effect/halo.png"));

    public TrainLightRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    protected void renderSafe(TrainLightBlockEntity be, float partialTicks, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (be.glow() == 0)
            return;
        boolean marker = be.kind() == LightKind.MARKER;
        float size = marker ? 0.42f : 0.85f, strength = 0.35f + 0.45f * be.brightness();
        // From the middle of the block to just before the glass.
        float out = marker ? -0.25f : -0.03f;
        int rgb = be.color().rgb;
        int color = 0xFF000000 | part(rgb >> 16, strength) << 16 | part(rgb >> 8, strength) << 8 | part(rgb, strength);
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        float tilt = HeadlightBlock.degrees(be.getBlockState());
        if (tilt > 0) {
            // About the same hinge as the model.
            var ahead = be.getBlockState().getValue(TrainLightBlock.FACING).step();
            var hinge = new Vector3f(ahead).mul(-4.5f / 16);
            pose.translate(hinge.x, hinge.y, hinge.z);
            pose.mulPose(new Quaternionf().fromAxisAngleDeg(new Vector3f(ahead).cross(0, -1, 0), tilt));
            pose.translate(-hinge.x, -hinge.y, -hinge.z);
        }
        pose.mulPose(be.getBlockState().getValue(TrainLightBlock.FACING).getRotation());
        var buffer = buffers.getBuffer(HALO);
        float[][] corners = {{-1, 1}, {1, 1}, {1, -1}, {-1, -1}};
        for (float[] c : corners)
            buffer.addVertex(pose.last(), c[0] * size, out, c[1] * size).setColor(color)
                    .setUv((c[0] + 1) / 2, (c[1] + 1) / 2).setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(LightTexture.FULL_BRIGHT).setNormal(pose.last(), 0, 1, 0);
        pose.popPose();
    }

    private static int part(int channel, float strength) {
        return (int) ((channel & 0xFF) * strength);
    }

    @Override
    public int getViewDistance() {
        return 192;
    }
}
