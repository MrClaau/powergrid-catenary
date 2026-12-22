package com.clau.catenary.client;

import com.clau.catenary.interlocking.CabinetBlockEntity.State;
import com.clau.catenary.interlocking.ControlDeskBlock;
import com.clau.catenary.interlocking.ControlDeskBlockEntity;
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
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * The screen of a control desk: the same track diagram as the player sees when he opens it, live. Desks side by side
 * have one wide screen between them, drawn by the one at the left.
 */
public class DeskRenderer implements BlockEntityRenderer<ControlDeskBlockEntity> {
    private static final ResourceLocation WHITE = ResourceLocation.withDefaultNamespace("textures/block/white_concrete.png");
    /** How often it asks the server, in milliseconds: a panel changes only when a train goes into another section or a signal changes. */
    private static final int LOOK = 1000;
    /** The glass: how high it is up the slope, and the frame around it, in blocks. */
    private static final float HIGH = 8 / 16f, FRAME = 1.1f / 16;
    private static final float PIXEL = 1 / 16f;

    private final Font font;

    public DeskRenderer(BlockEntityRendererProvider.Context context) {
        font = context.getFont();
    }

    @Override
    public void render(ControlDeskBlockEntity desk, float partialTicks, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (desk.getBlockState().getValue(ControlDeskBlock.LEFT) || !desk.powered())
            return;
        Plan plan = Plan.of(desk.getBlockPos());
        // A desk in a ponder scene is in no world that a server knows.
        if (!desk.isVirtual())
            plan.ask(LOOK);
        float[] bounds = plan.bounds();
        if (bounds == null)
            return;
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-desk.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING).toYRot() + 180));
        pose.translate(-0.5, 0, -0.5);
        // Onto the glass, leaning back, with x to the right as one looks at it and y down, from its upper left corner.
        pose.translate(0, 8.3 / 16, 8.2 / 16);
        pose.mulPose(Axis.XP.rotationDegrees(22.5f));
        pose.translate(1, HIGH, 0);
        pose.scale(-1, -1, 1);
        float wide = desk.row() - 2 * FRAME, high = HIGH - 2 * FRAME;
        float w = Math.max(bounds[1] - bounds[0], 1), h = Math.max(bounds[3] - bounds[2], 1);
        // Room for the signals and names around the outermost tracks.
        float scale = Math.min((wide - 1.6f * PIXEL) / w, (high - 1.6f * PIXEL) / h);
        new Sheet(pose, buffers, buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE)), scale,
                FRAME + wide / 2 - (bounds[0] + bounds[1]) / 2 * scale, FRAME + high / 2 - (bounds[2] + bounds[3]) / 2 * scale).draw(plan);
        pose.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen(ControlDeskBlockEntity desk) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 32;
    }

    /** Draws on the glass; the places of the diagram are in blocks of the world. */
    private final class Sheet {
        private static final int FREE = 0xFF7C8794, TAKEN = 0xFFE0463A, SET = 0xFF3FD060, SETTING = 0xFFFFE04A, WAITING = 0xFFFF9A2E, BACK = 0xFF0B0E12;
        private final PoseStack pose;
        private final MultiBufferSource buffers;
        private final VertexConsumer buffer;
        private final float scale, left, top;

        private Sheet(PoseStack pose, MultiBufferSource buffers, VertexConsumer buffer, float scale, float left, float top) {
            this.pose = pose;
            this.buffers = buffers;
            this.buffer = buffer;
            this.scale = scale;
            this.left = left;
            this.top = top;
        }

        private void draw(Plan plan) {
            boolean blink = System.currentTimeMillis() / 300 % 2 == 0;
            for (Plan.Track track : plan.tracks) {
                boolean taken = plan.taken.contains(track.block());
                path(track.path(), taken ? 0.22f : 0.18f, taken ? 2 : 1, taken ? TAKEN : FREE);
            }
            for (Plan.Way way : plan.ways) {
                int colour = way.state() == State.SET ? SET : way.state() == State.USED ? TAKEN : way.state() == State.IDLE || !blink ? 0
                        : way.state() == State.SETTING ? SETTING : WAITING;
                if (colour != 0)
                    path(way.path(), 0.28f, 3, colour);
            }
            for (Plan.Switch s : plan.switches)
                for (boolean reverse : new boolean[]{false, true}) {
                    float[] end = reverse ? s.reverse() : s.normal();
                    if (end.length < 2 || !s.moving() && reverse == s.reversed())
                        continue;
                    // The way that is closed has a gap.
                    float dx = end[0] - s.x(), dz = end[1] - s.z();
                    path(new float[]{s.x() + dx * 0.25f, s.z() + dz * 0.25f, s.x() + dx * 0.8f, s.z() + dz * 0.8f}, 0.4f, 4, BACK);
                }
            for (Plan.Signal signal : plan.signals) {
                int lamp = switch (signal.aspect()) {
                    case "clear" -> 0xFF35E05A;
                    case "caution" -> 0xFFFFD83A;
                    case "stop" -> 0xFFFF3B30;
                    default -> 0xFF3A3F45;
                };
                float x = x(signal.x()) - signal.dz() * 0.45f * PIXEL, y = y(signal.z()) + signal.dx() * 0.45f * PIXEL, half = (signal.cabinet() >= 0 ? 0.24f : 0.17f) * PIXEL;
                quad(5, lamp, x - half, y - half, x + half, y - half, x + half, y + half, x - half, y + half);
            }
            for (Plan.Train train : plan.trains)
                draw(train);
            // Text goes to another buffer, and that ends this one: it has to come after everything else.
            for (Plan.Train train : plan.trains)
                name(train);
            for (Plan.Portal portal : plan.portals)
                text(portal.name(), x(portal.x()), y(portal.z()), 0.55f, 0xFFFFD23A);
        }

        /** A white block in the middle of the section the train is in, with a point the way it goes. */
        private void draw(Plan.Train train) {
            float[] shown = train.shown();
            float dx = shown[2], dz = shown[3], reach = 0.4f * PIXEL;
            float x = x(shown[0]), y = y(shown[1]);
            float[] body = {(x - left - dx * reach) / scale, (y - top - dz * reach) / scale, (x - left + dx * reach) / scale, (y - top + dz * reach) / scale};
            path(body, 0.62f, 6, BACK);
            path(body, 0.42f, 7, 0xFFFFFFFF);
            float half = 0.21f * PIXEL, tip = 0.4f * PIXEL, fx = x + dx * reach, fy = y + dz * reach;
            if (train.heads)
                quad(7, 0xFFFFFFFF, fx - dz * half, fy + dx * half, fx + dx * tip, fy + dz * tip, fx + dz * half, fy - dx * half, fx + dz * half, fy - dx * half);
        }

        private void name(Plan.Train train) {
            if (train.name.isBlank())
                return;
            float[] shown = train.shown();
            float dx = shown[2], dz = shown[3], x = x(shown[0]), y = y(shown[1]);
            // Its name beside its track, clear of it whichever way that runs.
            float wide = font.width(train.name) * 0.62f * PIXEL / 7;
            text(train.name, x + dz * (0.6f * PIXEL + wide / 2), y - Math.abs(dx) * 0.95f * PIXEL, 0.62f, 0xFFFFFFFF);
        }

        /** @param high how high the letters are, in sixteenths of a block of the desk */
        private void text(String text, float x, float y, float high, int colour) {
            float size = high * PIXEL / 7;
            pose.pushPose();
            pose.translate(x, y, -0.004);
            // The text looks the other way than the glass.
            pose.scale(size, size, -size);
            font.drawInBatch(text, -font.width(text) / 2f, -3.5f, colour, false, pose.last().pose(), buffers, Font.DisplayMode.POLYGON_OFFSET, 0, LightTexture.FULL_BRIGHT);
            pose.popPose();
        }

        private float x(float blocks) {
            return left + blocks * scale;
        }

        private float y(float blocks) {
            return top + blocks * scale;
        }

        /** @param wide in sixteenths of a block of the desk */
        private void path(float[] path, float wide, int layer, int colour) {
            for (int i = 0; i + 3 < path.length; i += 2) {
                float x1 = x(path[i]), y1 = y(path[i + 1]), x2 = x(path[i + 2]), y2 = y(path[i + 3]), dx = x2 - x1, dy = y2 - y1, length = (float) Math.hypot(dx, dy);
                // Not across a cut in the track.
                if (Float.isNaN(length) || length < 1e-6)
                    continue;
                float half = wide * PIXEL / 2, nx = -dy / length * half, ny = dx / length * half, ex = dx / length * half / 2, ey = dy / length * half / 2;
                quad(layer, colour, x1 - nx - ex, y1 - ny - ey, x2 - nx + ex, y2 - ny + ey, x2 + nx + ex, y2 + ny + ey, x1 + nx - ex, y1 + ny - ey);
            }
        }

        private void quad(int layer, int argb, float... corners) {
            var last = pose.last();
            for (int i = 0; i < 8; i += 2)
                buffer.addVertex(last, corners[i], corners[i + 1], -0.0004f * layer - 0.001f).setColor(argb).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY)
                        .setLight(LightTexture.FULL_BRIGHT).setNormal(last, 0, 0, -1);
        }
    }
}
