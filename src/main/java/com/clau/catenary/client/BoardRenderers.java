package com.clau.catenary.client;

import com.clau.catenary.onboard.DmiBlockEntity;
import com.clau.catenary.onboard.EvcBlockEntity;
import com.clau.catenary.onboard.LookAhead;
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
            String number = String.valueOf(unit.of(kmh));
            boolean label = unit != SpeedUnit.KMH;
            int colour = lit ? (((DynamicSpeedSignBlockEntity) sign).reduced() ? 0xFFFFD040 : 0xFFFFFFFF) : 0xFF101010;
            int glow = lit ? LightTexture.FULL_BRIGHT : light;
            text(font, pose, buffers, number, 0, cy + (label ? 0.7 / 16 : 0), number.length() > 2 ? 4.2 / 16 : 5.5 / 16.0, 9 / 16.0, colour, glow);
            if (label)
                text(font, pose, buffers, unit.symbol, 0, cy - 3.2 / 16, 1.6 / 16, 5 / 16.0, colour, glow);
            pose.popPose();
        }

        @Override
        public int getViewDistance() {
            return 128;
        }
    }

    /**
     * Turns the pose onto the slanted screen of the cab display: centred on it, looking up and towards the driver,
     * with y going up the slope.
     */
    private static void slanted(PoseStack pose, BlockEntity be) {
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-be.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING).toYRot() + 180));
        pose.translate(-0.5, 0, -0.5);
        pose.translate(0.5, 4.3 / 16 + com.clau.catenary.onboard.DmiBlock.lift(be.getBlockState()), 8.5 / 16);
        // The screen leans back 22.5 degrees from flat, so its face looks 67.5 degrees up from the horizon.
        pose.mulPose(Axis.XP.rotationDegrees(67.5f));
        pose.translate(0, 0, -0.57 / 16);
        pose.mulPose(Axis.YP.rotationDegrees(180));
    }

    private static final int GREY = 0xFF8090A0, PALE = 0xFFB0C0D0, RED = 0xFFFF4040, AMBER = 0xFFFFB020, GREEN = 0xFF40E060;

    /**
     * The screen in the cab, laid out as the DMI of ETCS with what LZB adds: the speed and the speed allowed now, the
     * limit of the line, the next limit and how far it is, the braking curve to the nearest place to slow down, and the
     * next signal and switch.
     */
    public static class Dmi implements BlockEntityRenderer<DmiBlockEntity> {
        private final Font font;

        public Dmi(BlockEntityRendererProvider.Context context) {
            font = context.getFont();
        }

        private void line(PoseStack pose, MultiBufferSource buffers, String text, double x, double y, double h, double w, int colour) {
            text(font, pose, buffers, text, x, y, h, w, colour, LightTexture.FULL_BRIGHT);
        }

        private static String metres(double distance) {
            return Math.round(distance) + " m";
        }

        @Override
        public void render(DmiBlockEntity dmi, float partialTicks, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            EvcBlockEntity evc = dmi.evc();
            int full = LightTexture.FULL_BRIGHT;
            pose.pushPose();
            slanted(pose, dmi);
            double u = 1 / 16.0;
            if (evc == null) {
                line(pose, buffers, Component.translatable("powergrid_catenary.dmi.no_evc").getString(), 0, 0, 1.2 * u, 11 * u, GREY);
                pose.popPose();
                return;
            }
            SpeedUnit unit = SpeedUnit.current();
            var mode = evc.mode();
            // Top row: the mode, and the brake when it acts.
            line(pose, buffers, mode.name(), -5.2 * u, 4.9 * u, 1.3 * u, 3 * u, mode == EvcBlockEntity.Mode.TR ? RED : PALE);
            if (evc.braking())
                line(pose, buffers, "\u25A0", 5.6 * u, 4.9 * u, 1.3 * u, 2 * u, RED);
            else if (evc.warning())
                line(pose, buffers, "\u25B2", 5.6 * u, 4.9 * u, 1.3 * u, 2 * u, AMBER);
            if (mode == EvcBlockEntity.Mode.IS) {
                pose.popPose();
                return;
            }
            double speed = evc.speed();
            int permitted = evc.permitted(), enforced = evc.enforced(), lineLimit = evc.lineLimit();
            var ahead = evc.shown();
            int colour = evc.braking() ? RED : evc.warning() ? AMBER : 0xFFFFFFFF;

            // Left: the speed, large, and under it the speed allowed now, braking curve included.
            line(pose, buffers, String.valueOf(unit.of(speed)), -3 * u, 2.0 * u, 3.4 * u, 7 * u, colour);
            line(pose, buffers, unit.symbol, -3 * u, -0.4 * u, 0.9 * u, 4 * u, GREY);
            line(pose, buffers, permitted > 0 ? "\u25B8 " + unit.of(permitted) : "\u25B8 --", -3 * u, -1.9 * u, 1.4 * u, 7 * u,
                    enforced >= 0 ? 0xFFFFFFFF : GREY);

            // Right: the limit of the line on a white board, as the boards by the track, and under it the next one.
            double rx = 4.2 * u, ry = 2.4 * u;
            if (lineLimit > 0) {
                rect(buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE)), pose, rx - 2.2 * u, ry - 2.2 * u, rx + 2.2 * u, ry + 2.2 * u, -0.002, 0xFF181818, full);
                rect(buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE)), pose, rx - 1.8 * u, ry - 1.8 * u, rx + 1.8 * u, ry + 1.8 * u, -0.001, 0xFFECECE6, full);
                line(pose, buffers, String.valueOf(unit.of(lineLimit)), rx, ry, 1.8 * u, 3.2 * u, 0xFF101010);
            } else
                line(pose, buffers, "--", rx, ry, 1.6 * u, 3 * u, GREY);
            if (ahead.nextLimit() >= 0) {
                line(pose, buffers, (ahead.nextLimit() < lineLimit || lineLimit == 0 ? "\u2193" : "\u2191") + unit.of(ahead.nextLimit()), rx, -0.6 * u, 1.3 * u, 4 * u, AMBER);
                line(pose, buffers, metres(ahead.limitDistance()), rx, -1.9 * u, 0.9 * u, 4 * u, PALE);
            }

            // The braking curve of LZB: a bar as long as the way to the target, which shrinks as the train comes near.
            double left = -6.4 * u, right = 6.4 * u, y0 = -4.0 * u, y1 = -3.4 * u;
            rect(buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE)), pose, left, y0, right, y1, 0.0005, 0xFF283040, full);
            if (ahead.target() >= 0) {
                double share = Math.min(1, ahead.targetDistance() / LookAhead.REACH);
                rect(buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE)), pose, left, y0, left + (right - left) * share, y1, 0.001, ahead.target() == 0 ? 0xFFD03030 : 0xFFD09020, full);
                String label = (ahead.target() == 0 ? "0" : String.valueOf(unit.of(ahead.target()))) + "  " + metres(ahead.targetDistance());
                line(pose, buffers, label, 0, -4.8 * u, 0.85 * u, 10 * u, PALE);
            }
            // The speed against the speed allowed.
            double top = Math.max(lineLimit > 0 ? lineLimit * 1.25 : 0, Math.max(speed * 1.1, Math.max(permitted * 1.1, 40)));
            double b0 = -2.9 * u, b1 = -2.6 * u;
            rect(buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE)), pose, left, b0, right, b1, 0.0005, 0xFF283040, full);
            if (permitted > 0)
                rect(buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE)), pose, left, b0, left + (right - left) * permitted / top, b1, 0.001, 0xFF607080, full);
            rect(buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE)), pose, left, b0 + 0.08 * u, left + (right - left) * Math.min(1, speed / top), b1 - 0.08 * u, 0.0015, colour, full);

            // The next signal and switch, if the balises told of them.
            double sy = 4.9 * u;
            if (ahead.signal() >= 0) {
                int lamp = switch (com.clau.catenary.signal.Aspect.values()[ahead.signal()]) {
                    case CLEAR -> GREEN;
                    case CAUTION -> AMBER;
                    case STOP -> RED;
                    case OFF -> GREY;
                };
                line(pose, buffers, "\u25CF", -2 * u, sy, 1.3 * u, 2 * u, lamp);
                line(pose, buffers, metres(ahead.signalDistance()), 0 * u, sy, 0.9 * u, 3 * u, PALE);
            }
            if (ahead.route() >= 0) {
                var route = com.clau.catenary.interlocking.Route.values()[ahead.route()];
                // As the route indicator draws it: a stem, and from it a stroke straight on or slanted to its side.
                double x = 2.4 * u, base = sy - 0.6 * u, w = 0.13 * u;
                if (route == com.clau.catenary.interlocking.Route.OFF)
                    line(pose, buffers, "-", x, sy, 1.2 * u, 2 * u, GREY);
                else {
                    rect(buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE)), pose, x - w, base, x + w, base + 0.5 * u, 0.001, 0xFFFFFFFF, full);
                    pose.pushPose();
                    pose.translate(x, base + 0.5 * u, 0);
                    double angle = switch (route) {
                        case LEFT -> 35;
                        case RIGHT -> -35;
                        default -> 0;
                    };
                    pose.mulPose(Axis.ZP.rotationDegrees((float) angle));
                    rect(buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE)), pose, -w, 0, w, 0.75 * u, 0.001, 0xFFFFFFFF, full);
                    pose.popPose();
                }
                line(pose, buffers, metres(ahead.routeDistance()), 4.2 * u, sy, 0.9 * u, 2.6 * u, PALE);
            }
            pose.popPose();
        }
    }

}
