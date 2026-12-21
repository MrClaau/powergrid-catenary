package com.clau.catenary.client;

import com.clau.catenary.onboard.DmiBlockEntity;
import com.clau.catenary.onboard.EvcBlockEntity;
import com.clau.catenary.speed.DynamicSpeedSignBlockEntity;
import com.clau.catenary.speed.SpeedSign;
import com.clau.catenary.speed.SpeedUnit;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * What the boards by the track and the screen in the cab show. It is drawn here and not in the models because every
 * player sees the speeds in the unit he chose.
 */
public final class BoardRenderers {
    private static final ResourceLocation RING = ResourceLocation.fromNamespaceAndPath("powergrid_catenary", "textures/block/speed_ring_led.png");
    private static final ResourceLocation WHITE = ResourceLocation.withDefaultNamespace("textures/block/white_concrete.png");

    private BoardRenderers() {
    }

    /** Turns the pose so that the board looks north, as in its model, and puts it on the face at that depth. */
    private static void face(PoseStack pose, BlockEntity be, double z) {
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-be.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING).toYRot() + 180));
        pose.translate(-0.5, 0, -0.5);
        pose.translate(0.5, 0, z);
        // Text is drawn looking at +z with y going down: turn it to look north, and up the right way.
        pose.mulPose(Axis.YP.rotationDegrees(180));
    }

    /** A line of text centred at x and y, in blocks from the middle of the face as one looks at it, so high. */
    private static void text(Font font, PoseStack pose, MultiBufferSource buffers, String text, double x, double y, double height,
                             double maxWidth, int colour, int light) {
        int width = Math.max(1, font.width(text));
        double scale = Math.min(height / 7, maxWidth / width);
        pose.pushPose();
        pose.translate(x, y, 0);
        pose.scale((float) scale, (float) -scale, (float) scale);
        font.drawInBatch(text, -width / 2f, -3.5f, colour, false, pose.last().pose(), buffers, Font.DisplayMode.POLYGON_OFFSET, 0, light);
        pose.popPose();
    }

    /** A flat rectangle facing the viewer after {@link #face}, with its corners in blocks. */
    private static void rect(VertexConsumer buffer, PoseStack pose, double x0, double y0, double x1, double y1, double z, int argb, int light) {
        var last = pose.last();
        int a = argb >>> 24, r = argb >> 16 & 255, g = argb >> 8 & 255, b = argb & 255;
        float[][] corners = {{(float) x0, (float) y0, 0, 1}, {(float) x1, (float) y0, 1, 1}, {(float) x1, (float) y1, 1, 0}, {(float) x0, (float) y1, 0, 0}};
        for (float[] c : corners)
            buffer.addVertex(last, c[0], c[1], (float) z).setColor(r, g, b, a).setUv(c[2], c[3]).setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(light).setNormal(last, 0, 0, 1);
    }

    /** The number on a speed sign: black on the white board, or lit on the screen of a dynamic one. */
    public static class Signs<T extends BlockEntity & SpeedSign> implements BlockEntityRenderer<T> {
        private final Font font;

        public Signs(BlockEntityRendererProvider.Context context) {
            font = context.getFont();
        }

        @Override
        public void render(T sign, float partialTicks, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            int kmh = sign.shown();
            if (kmh <= 0)
                return;
            SpeedUnit unit = SpeedUnit.current();
            boolean lit = sign instanceof DynamicSpeedSignBlockEntity;
            pose.pushPose();
            face(pose, sign, 8 / 16.0 - 0.004);
            double cy = 8 / 16.0;
            if (lit) {
                // A red ring of lamps and the number in white, as the screens of the lines with variable limits.
                var ring = buffers.getBuffer(RenderType.eyes(RING));
                rect(ring, pose, -6 / 16.0, cy - 6 / 16.0, 6 / 16.0, cy + 6 / 16.0, 0.001, 0xFFFFFFFF, LightTexture.FULL_BRIGHT);
            }
            String number = String.valueOf(unit.of(kmh));
            boolean label = unit != SpeedUnit.KMH;
            int colour = lit ? (((DynamicSpeedSignBlockEntity) sign).reduced() ? 0xFFFFD040 : 0xFFFFFFFF) : 0xFF101010;
            int glow = lit ? LightTexture.FULL_BRIGHT : light;
            text(font, pose, buffers, number, 0, cy + (label ? 0.5 / 16 : 0), number.length() > 2 ? 4.2 / 16 : 5 / 16.0, 7.5 / 16, colour, glow);
            if (label)
                text(font, pose, buffers, unit.symbol, 0, cy - 3.2 / 16, 1.6 / 16, 5 / 16.0, colour, glow);
            pose.popPose();
        }

        @Override
        public int getViewDistance() {
            return 128;
        }
    }

    /** The screen in the cab: the speed, the highest speed allowed, the mode and a bar of the two. */
    public static class Dmi implements BlockEntityRenderer<DmiBlockEntity> {
        private final Font font;

        public Dmi(BlockEntityRendererProvider.Context context) {
            font = context.getFont();
        }

        @Override
        public void render(DmiBlockEntity dmi, float partialTicks, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            EvcBlockEntity evc = dmi.evc();
            int full = LightTexture.FULL_BRIGHT;
            pose.pushPose();
            face(pose, dmi, 12 / 16.0 - 0.004);
            if (evc == null) {
                text(font, pose, buffers, Component.translatable("powergrid_catenary.dmi.no_evc").getString(), 0, 7.5 / 16, 1.2 / 16, 12 / 16.0, 0xFF808890, full);
                pose.popPose();
                return;
            }
            SpeedUnit unit = SpeedUnit.current();
            var mode = evc.mode();
            text(font, pose, buffers, mode.name(), -4.0 / 16, 2.9 / 16, 1.8 / 16, 4 / 16.0, mode == EvcBlockEntity.Mode.TR ? 0xFFFF4040 : 0xFFB0C0D0, full);
            if (mode == EvcBlockEntity.Mode.IS) {
                pose.popPose();
                return;
            }
            double speed = evc.speed();
            int permitted = evc.permitted();
            int enforced = evc.enforced();
            int colour = evc.braking() ? 0xFFFF4040 : evc.warning() ? 0xFFFFA020 : 0xFFFFFFFF;
            text(font, pose, buffers, String.valueOf(unit.of(speed)), 0, 9.5 / 16, 4.5 / 16, 10 / 16.0, colour, full);
            text(font, pose, buffers, unit.symbol, 4.6 / 16, 7.1 / 16, 1.2 / 16, 4 / 16.0, 0xFFB0C0D0, full);
            String limit = permitted > 0 ? "\u25B8 " + unit.of(permitted) : "\u25B8 --";
            text(font, pose, buffers, limit, 0, 5.6 / 16, 1.7 / 16, 10 / 16.0, enforced >= 0 ? 0xFFFFFFFF : 0xFF8090A0, full);
            if (evc.braking())
                text(font, pose, buffers, "\u25A0", 4.0 / 16, 2.9 / 16, 1.8 / 16, 4 / 16.0, 0xFFFF4040, full);
            // The bar: grey up to the limit, the speed over it in the colour of the warning.
            var bar = buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE));
            double left = -6 / 16.0, right = 6 / 16.0, y0 = 3.9 / 16, y1 = 4.5 / 16;
            double top = Math.max(permitted > 0 ? permitted * 1.25 : 0, Math.max(speed * 1.1, 40));
            rect(bar, pose, left, y0, right, y1, 0.0005, 0xFF283040, full);
            if (permitted > 0)
                rect(bar, pose, left, y0, left + (right - left) * permitted / top, y1, 0.001, 0xFF607080, full);
            rect(bar, pose, left, y0 + 0.1 / 16, left + (right - left) * Math.min(1, speed / top), y1 - 0.1 / 16, 0.0015, colour, full);
            pose.popPose();
        }
    }

}
