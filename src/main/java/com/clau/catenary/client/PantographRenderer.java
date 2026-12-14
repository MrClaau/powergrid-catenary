package com.clau.catenary.client;

import com.clau.catenary.contact.ContactWire;
import com.clau.catenary.pantograph.PantographBlock;
import com.clau.catenary.pantograph.PantographBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.phys.Vec3;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;

/**
 * Draws the moving part of a single arm pantograph like the ones on Renfe's Civia trains: one thick lower arm, a forked
 * upper arm, the thin rods that keep them in step and a head with two carbon strips and horns that bend down.
 */
public class PantographRenderer extends SafeBlockEntityRenderer<PantographBlockEntity> {
    private static final ResourceLocation STEEL = ResourceLocation.withDefaultNamespace("block/gray_concrete");
    private static final ResourceLocation CARBON = ResourceLocation.withDefaultNamespace("block/black_concrete");

    // Distances in blocks, with the arm bending towards positive z and x across the train.
    private static final double LOWER_ARM = 1.75, UPPER_ARM = 2.0;
    /** The head turns on this bar, below the strips. */
    private static final double HEAD_DROP = 0.13;
    private static final double STRIP_APART = 0.2, STRIP_THICKNESS = 0.07;
    /**
     * With the head in the middle of the block, this is where the pivot has to be for both arms to lie flat when folded.
     * If it were higher than the folded head, the arms would have to bend the other way round to reach it.
     */
    private static final double PIVOT_HEIGHT = PantographBlockEntity.FOLDED - STRIP_THICKNESS - HEAD_DROP, PIVOT_Z = UPPER_ARM - LOWER_ARM;
    /** The strips are flat for as long as they can touch a wire, and only then come the horns. */
    private static final double STRIP_HALF = ContactWire.HALF_WIDTH;
    /** Where the springs are that carry the strips. */
    private static final double SPRING = 0.62;
    /** From the end of the strip outwards: how far out and how far down each piece of the horn ends. */
    private static final double[][] HORN = {{0.13, 0.04}, {0.25, 0.13}, {0.33, 0.28}};

    public PantographRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    protected void renderSafe(PantographBlockEntity be, float partialTicks, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        var atlas = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS);
        VertexConsumer buffer = buffers.getBuffer(RenderType.solid());

        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        // The arm bends towards the front, its terminal is at the back.
        pose.mulPose(Axis.YP.rotationDegrees(-be.getBlockState().getValue(HorizontalElectricBlock.HORIZONTAL_FACING).toYRot()));
        var paint = new Brush(pose, buffer, atlas.apply(ResourceLocation.withDefaultNamespace("block/" + be.getBlockState().getValue(PantographBlock.COLOR).getName() + "_concrete")), light, overlay);
        var carbon = paint.with(atlas.apply(CARBON));
        var steel = paint.with(atlas.apply(STEEL));

        double top = be.height(partialTicks);
        Vec3 pivot = new Vec3(0, PIVOT_HEIGHT, PIVOT_Z);
        Vec3 head = new Vec3(0, top - STRIP_THICKNESS - HEAD_DROP, 0);
        Vec3 elbow = elbow(pivot, head);
        arms(paint, steel, pivot, elbow, head);
        head(paint, steel, carbon, head, top);
        pose.popPose();
    }

    /** Where two arms of these lengths meet, on the side of positive z. */
    private static Vec3 elbow(Vec3 pivot, Vec3 head) {
        Vec3 line = head.subtract(pivot);
        double distance = Math.min(line.length(), LOWER_ARM + UPPER_ARM - 0.001);
        double along = (LOWER_ARM * LOWER_ARM - UPPER_ARM * UPPER_ARM + distance * distance) / (2 * distance);
        double away = Math.sqrt(Math.max(0, LOWER_ARM * LOWER_ARM - along * along));
        Vec3 direction = line.normalize();
        Vec3 back = new Vec3(0, -direction.z, direction.y);
        return pivot.add(direction.scale(along)).add(back.scale(away));
    }

    private static void arms(Brush paint, Brush steel, Vec3 pivot, Vec3 elbow, Vec3 head) {
        Vec3 lower = elbow.subtract(pivot).normalize();
        Vec3 below = new Vec3(0, -lower.z, lower.y).scale(0.15);
        // The bearings at both ends of the lower arm.
        steel.bar(pivot.add(-0.3, 0, 0), pivot.add(0.3, 0, 0), 0.13, 0.13);
        paint.bar(pivot.add(-0.17, 0, 0), pivot.add(0.17, 0, 0), 0.2, 0.2);
        paint.bar(pivot, elbow, 0.19, 0.17);
        paint.bar(elbow.add(-0.17, 0, 0), elbow.add(0.17, 0, 0), 0.16, 0.16);
        steel.bar(elbow.add(-0.22, 0, 0), elbow.add(0.22, 0, 0), 0.1, 0.1);
        // The coupling rod runs along the lower arm and turns the upper one.
        steel.bar(pivot.add(0.15, -0.07, -0.2), elbow.add(0.15, 0, 0).add(below), 0.055, 0.055);
        steel.bar(elbow.add(0.15, 0, 0), elbow.add(0.15, 0, 0).add(below.scale(1.2)), 0.08, 0.08);
        // The upper arm splits into two tubes towards the head, with a stay across.
        for (int side = -1; side <= 1; side += 2)
            paint.bar(elbow.add(side * 0.1, 0, 0), head.add(side * 0.42, 0, 0), 0.09, 0.09);
        Vec3 middle = elbow.lerp(head, 0.55);
        paint.bar(middle.add(-0.28, 0, 0), middle.add(0.28, 0, 0), 0.06, 0.06);
        // The rod that keeps the head level.
        steel.bar(elbow.add(0, 0.09, 0), head.add(0, 0.03, 0.1), 0.04, 0.04);
    }

    private static void head(Brush paint, Brush steel, Brush carbon, Vec3 head, double top) {
        paint.bar(head.add(-SPRING, 0, 0), head.add(SPRING, 0, 0), 0.1, 0.1);
        double under = top - STRIP_THICKNESS;
        for (int side = -1; side <= 1; side += 2) {
            // The springs the strips rest on.
            steel.bar(head.add(side * SPRING, -0.05, 0), new Vec3(side * SPRING, under - 0.02, 0), 0.11, 0.11);
            paint.bar(new Vec3(side * SPRING, under - 0.035, -STRIP_APART), new Vec3(side * SPRING, under - 0.035, STRIP_APART), 0.05, 0.08);
        }
        for (int row = -1; row <= 1; row += 2) {
            double z = row * STRIP_APART, y = top - STRIP_THICKNESS / 2;
            carbon.bar(new Vec3(-STRIP_HALF, y, z), new Vec3(STRIP_HALF, y, z), STRIP_THICKNESS, 0.11);
            paint.bar(new Vec3(-STRIP_HALF, under - 0.015, z), new Vec3(STRIP_HALF, under - 0.015, z), 0.04, 0.13);
            for (int side = -1; side <= 1; side += 2) {
                Vec3 from = new Vec3(side * (STRIP_HALF - 0.01), y - 0.01, z);
                for (double[] piece : HORN) {
                    // The two horns of a side lean towards each other.
                    Vec3 to = new Vec3(side * (STRIP_HALF + piece[0]), y - piece[1], z * (1 - piece[1]));
                    paint.bar(from, to, 0.065, 0.08);
                    from = to;
                }
            }
        }
        for (int side = -1; side <= 1; side += 2) {
            double[] tip = HORN[HORN.length - 1];
            double x = side * (STRIP_HALF + tip[0]), y = top - STRIP_THICKNESS / 2 - tip[1], z = STRIP_APART * (1 - tip[1]);
            paint.bar(new Vec3(x, y, -z), new Vec3(x, y, z), 0.065, 0.065);
        }
    }

    @Override
    public boolean shouldRenderOffScreen(PantographBlockEntity be) {
        return true;
    }
}
