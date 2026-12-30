package com.clau.catenary.client;

import com.clau.catenary.balise.BaliseBlockEntity;
import com.clau.catenary.signal.Aspect;
import com.clau.catenary.signal.LineSignalBlock;
import com.clau.catenary.signal.LineSignalBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.content.trains.track.ITrackBlock;
import com.simibubi.create.content.trains.track.TrackTargetingBehaviour;
import dev.engine_room.flywheel.lib.transform.TransformStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.phys.Vec3;

/** The lit lamps of the light signals, and the balises on the track. */
public final class SignalRenderers {
    private static final int FULL_BRIGHT = 0xF000F0;

    private SignalRenderers() {
    }

    private static TextureAtlasSprite sprite(String path) {
        return Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(ResourceLocation.parse(path));
    }

    private static Brush brush(PoseStack pose, MultiBufferSource buffers, String texture, int light, int overlay) {
        return new Brush(pose, buffers.getBuffer(RenderType.entityCutout(InventoryMenu.BLOCK_ATLAS)), sprite(texture), light, overlay);
    }

    /** A box from one corner to the other, in sixteenths. */
    private static void box(Brush brush, double x0, double y0, double z0, double x1, double y1, double z1) {
        double y = (y0 + y1) / 32, z = (z0 + z1) / 32;
        brush.bar(new Vec3(x0 / 16, y, z), new Vec3(x1 / 16, y, z), (y1 - y0) / 16, (z1 - z0) / 16);
    }

    /** The same, with the whole texture on each face however small the box is. */
    private static void stretched(Brush brush, double x0, double y0, double z0, double x1, double y1, double z1) {
        var pose = brush.pose();
        pose.pushPose();
        pose.translate(x0 / 16, y0 / 16, z0 / 16);
        pose.scale((float) (x1 - x0) / 16, (float) (y1 - y0) / 16, (float) (z1 - z0) / 16);
        brush.bar(new Vec3(0, 0.5, 0.5), new Vec3(1, 0.5, 0.5), 1, 1);
        pose.popPose();
    }

    /**
     * The lamp that is lit shines at full brightness, day or night, on the glass of the board; and when the player
     * looks, the mark of a signal on the track it was aimed at, as Create draws for its own.
     */
    public static class Lamps implements BlockEntityRenderer<LineSignalBlockEntity> {
        public Lamps(BlockEntityRendererProvider.Context context) {
        }

        @Override
        public void render(LineSignalBlockEntity signal, float partialTicks, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            var level = signal.getLevel();
            var target = signal.edgePoint;
            if (level != null && target != null && target.hasValidTrack()) {
                BlockPos track = target.getGlobalPosition(), from = signal.getBlockPos();
                pose.pushPose();
                pose.translate(track.getX() - from.getX(), track.getY() - from.getY(), track.getZ() - from.getZ());
                TrackTargetingBehaviour.render(level, track, target.getTargetDirection(), target.getTargetBezier(), pose, buffers, light, overlay,
                        TrackTargetingBehaviour.RenderedTrackOverlayType.SIGNAL, 1);
                pose.popPose();
            }
            Aspect aspect = signal.aspect();
            if (aspect == Aspect.OFF)
                return;
            // The lit lens itself is in the model, and shines; here, a halo of its colour around it, which adds to what
            // is behind as the eyes of an enderman do, and which shaders take for light.
            double bottom = switch (aspect) {
                case STOP, OFF -> 23;
                case CAUTION -> 13;
                case CLEAR -> 3;
            };
            String colour = switch (aspect) {
                case STOP, OFF -> "red";
                case CAUTION -> "yellow";
                case CLEAR -> "green";
            };
            pose.pushPose();
            pose.translate(0.5, 0, 0.5);
            pose.mulPose(Axis.YP.rotationDegrees(-signal.getBlockState().getValue(LineSignalBlock.HORIZONTAL_FACING).toYRot() + 180));
            pose.translate(-0.5, 0, -0.5);
            var halo = buffers.getBuffer(RenderType.eyes(ResourceLocation.fromNamespaceAndPath("powergrid_catenary", "textures/block/signal_glow_" + colour + ".png")));
            double cy = (bottom + 3) / 16;
            quad(halo, pose, 0.5, cy, 5.5 / 16, 14 / 16.0, overlay);
            pose.popPose();
        }

        /** A square facing north, centred on x and y, its side in blocks. */
        private static void quad(com.mojang.blaze3d.vertex.VertexConsumer buffer, PoseStack pose, double x, double y, double z, double side, int overlay) {
            var last = pose.last();
            float h = (float) side / 2, fx = (float) x, fy = (float) y, fz = (float) z;
            float[][] corners = {{fx + h, fy - h, 1, 1}, {fx - h, fy - h, 0, 1}, {fx - h, fy + h, 0, 0}, {fx + h, fy + h, 1, 0}};
            for (float[] c : corners)
                buffer.addVertex(last, c[0], c[1], fz).setColor(255, 255, 255, 255).setUv(c[2], c[3]).setOverlay(overlay)
                        .setLight(FULL_BRIGHT).setNormal(last, 0, 0, -1);
        }

        /** The lamps are seen from as far as the chunks are. */
        @Override
        public int getViewDistance() {
            return 256;
        }

        @Override
        public boolean shouldRenderOffScreen(LineSignalBlockEntity signal) {
            return true;
        }
    }

    /** A pair of Eurobalises on the sleepers, where the balise was aimed: yellow boxes on a grey clamp. */
    /** The mark on the track that a switch machine is aimed at, and the blades of its switch. */
    public static class Targets implements BlockEntityRenderer<com.clau.catenary.interlocking.PointMachineBlockEntity> {
        public Targets(BlockEntityRendererProvider.Context context) {
        }

        @Override
        public void render(com.clau.catenary.interlocking.PointMachineBlockEntity machine, float partialTicks, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            var level = machine.getLevel();
            var target = machine.edgePoint;
            Blades.draw(machine, partialTicks, pose, buffers);
            if (level == null || target == null || !target.hasValidTrack())
                return;
            BlockPos track = target.getGlobalPosition(), from = machine.getBlockPos();
            pose.pushPose();
            pose.translate(track.getX() - from.getX(), track.getY() - from.getY(), track.getZ() - from.getZ());
            TrackTargetingBehaviour.render(level, track, target.getTargetDirection(), target.getTargetBezier(), pose, buffers, light, overlay,
                    TrackTargetingBehaviour.RenderedTrackOverlayType.OBSERVER, 1);
            pose.popPose();
        }

        @Override
        public boolean shouldRenderOffScreen(com.clau.catenary.interlocking.PointMachineBlockEntity machine) {
            return true;
        }

        /**
         * The blades lie on the track, blocks away from the machine. The game only draws what is in view by this box,
         * and with the box of the machine alone the blades were gone whenever the machine itself was off the screen.
         */
        @Override
        public net.minecraft.world.phys.AABB getRenderBoundingBox(com.clau.catenary.interlocking.PointMachineBlockEntity machine) {
            return machine.reach();
        }

        /** As far as the track itself is still seen well. */
        @Override
        public int getViewDistance() {
            return 128;
        }
    }

    public static class Balises implements BlockEntityRenderer<BaliseBlockEntity> {
        public Balises(BlockEntityRendererProvider.Context context) {
        }

        @Override
        public void render(BaliseBlockEntity balise, float partialTicks, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            var target = balise.edgePoint;
            var level = balise.getLevel();
            if (target == null || level == null || !target.hasValidTrack())
                return;
            BlockPos track = target.getGlobalPosition();
            var state = level.getBlockState(track);
            if (!(state.getBlock() instanceof ITrackBlock block))
                return;
            pose.pushPose();
            BlockPos from = balise.getBlockPos();
            pose.translate(track.getX() - from.getX(), track.getY() - from.getY(), track.getZ() - from.getZ());
            block.prepareTrackOverlay(TransformStack.of(pose), level, track, state, target.getTargetBezier(), target.getTargetDirection(),
                    TrackTargetingBehaviour.RenderedTrackOverlayType.OBSERVER);
            int lit = LevelRenderer.getLightColor(level, track.above());
            var yellow = brush(pose, buffers, "minecraft:block/yellow_concrete", lit, overlay);
            var top = brush(pose, buffers, "minecraft:block/yellow_concrete_powder", lit, overlay);
            var clamp = brush(pose, buffers, "minecraft:block/smooth_stone", lit, overlay);
            // One behind the other: the train learns which way it goes from which it meets first.
            for (double z : new double[]{1.5, 9.5}) {
                box(clamp, 3, 2.2, z + 1.5, 13, 2.8, z + 3.5);
                box(yellow, 4.5, 2.8, z, 11.5, 3.9, z + 5);
                box(top, 5.2, 3.9, z + 0.7, 10.8, 4.3, z + 4.3);
            }
            pose.popPose();
        }

        @Override
        public boolean shouldRenderOffScreen(BaliseBlockEntity balise) {
            return true;
        }
    }
}
