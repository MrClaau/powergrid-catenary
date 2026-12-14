package com.clau.catenary.client;

import com.clau.catenary.thirdrail.ShoeBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.phys.Vec3;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;

import java.util.function.Function;

/**
 * Draws all but the bracket, after the gear on the bogies of real trains: a long beam between the wheels, with a block in
 * front of it that slides out to the rail, and a heavy cast shoe that hangs from that on two links.
 */
public class ShoeRenderer extends SafeBlockEntityRenderer<ShoeBlockEntity> {
    /** Where the hangers come down from the bracket in the model of the block. */
    private static final double PLATE = 0.36, BACK = -0.12;
    /** Half the length of the beam along the train, with and without room for it beside the block. */
    private static final double LONG = 1.38, SHORT = 0.5;
    private static final double ABOVE = 0.46, HIGH = 0.2, DEEP = 0.16;
    /** How far the beam stays behind the rail. */
    private static final double BEHIND = 0.5, NEAREST = 0.3;
    private static final double HALF = 0.28, TIP = 0.17, THICK = 0.11, WIDE = 0.24;
    /** Half a link, from its pin to its elbow. */
    private static final double LINK = 0.2;

    public ShoeRenderer(BlockEntityRendererProvider.Context context) {
    }

    private static Vec3 v(double x, double y, double z) {
        return new Vec3(x, y, z);
    }

    /** A bar along the train, in lengths of a block so that its texture is not stretched. */
    private static void beam(Brush brush, double from, double to, double y, double z, double high, double deep) {
        for (double x = from; x < to - 1e-6; x += 1)
            brush.bar(v(x, y, z), v(Math.min(to, x + 1), y, z), high, deep);
    }

    private static void line(Brush brush, double thick, Vec3... points) {
        for (int i = 0; i + 1 < points.length; i++) {
            // A little longer than it is, to close the gap on the outside of the corner.
            Vec3 more = points[i + 1].subtract(points[i]).normalize().scale(thick * 0.2);
            brush.bar(points[i].subtract(more), points[i + 1].add(more), thick, thick);
        }
    }

    @Override
    protected void renderSafe(ShoeBlockEntity be, float partialTicks, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        var atlas = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS);
        var buffer = buffers.getBuffer(RenderType.solid());
        Direction facing = be.getBlockState().getValue(HorizontalElectricBlock.HORIZONTAL_FACING);
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        // z points out from the train, x along it.
        pose.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
        Function<String, Brush> of = name -> new Brush(pose, buffer, atlas.apply(ResourceLocation.withDefaultNamespace("block/" + name)), light, overlay);
        Brush steel = of.apply("gray_concrete"), frame = of.apply("polished_deepslate"), bright = of.apply("iron_block"), cast = of.apply("anvil"),
                red = of.apply("red_concrete"), hose = of.apply("light_gray_concrete"), green = of.apply("weathered_copper"), wood = of.apply("acacia_planks");

        double out = be.out(partialTicks), bottom = be.height(partialTicks), lug = bottom + THICK + 0.02;
        // The beam stays where it is, while the block in front of it goes in and out and the shoe up and down.
        double y = Math.min(be.usualHeight() + ABOVE, lug + 0.45);
        double z = Math.min(Math.clamp(be.usualOut() - BEHIND, -0.6, 0.2), out - NEAREST), face = z + DEEP / 2;

        for (int side = -1; side <= 1; side += 2) {
            // Local x runs against the turn of the block.
            var beside = be.getBlockPos().relative(side > 0 ? facing.getCounterClockWise() : facing.getClockWise());
            boolean room = be.getLevel() == null || be.getLevel().getBlockState(beside).isAir();
            double end = room ? LONG : SHORT;
            beam(frame, Math.min(0, side * end), Math.max(0, side * end), y, z, HIGH, DEEP);
            steel.bar(v(side * PLATE, 0.1, BACK), v(side * PLATE, y - 0.08, BACK), 0.1, 0.16);
            steel.bar(v(side * PLATE, y, Math.min(BACK, z) - 0.08), v(side * PLATE, y, Math.max(BACK, z)), 0.16, 0.12);
            if (!room)
                continue;
            // The end of the beam: a clamp with two bolts, and a strut to the bracket.
            cast.bar(v(side * (LONG - 0.36), y, z), v(side * (LONG - 0.04), y, z), HIGH + 0.12, DEEP + 0.1);
            for (int bolt = 0; bolt < 2; bolt++)
                bright.bar(v(side * (LONG - 0.28 + bolt * 0.16), y, face), v(side * (LONG - 0.28 + bolt * 0.16), y, face + 0.1), 0.08, 0.08);
            line(steel, 0.09, v(side * (LONG - 0.2), y + 0.1, z - 0.03), v(side * 0.46, 0.82, BACK));
            // The red spring over the beam, and a hose that comes down to it.
            line(red, 0.07, v(side * (LONG - 0.2), y + 0.27, face), v(side * 0.8, y + 0.2, face), v(side * 0.4, y + 0.165, face), v(0, y + 0.155, face));
            cast.bar(v(side * (LONG - 0.2), y + 0.1, face), v(side * (LONG - 0.2), y + 0.32, face), 0.1, 0.1);
            line(hose, 0.085, v(side * 0.26, 0.5, 0.12), v(side * 0.5, 0.52, 0.2), v(side * 0.7, 0.4, face + 0.08), v(side * 0.8, 0.2, face + 0.09), v(side * 0.78, y + 0.08, face + 0.07), v(side * 0.62, y, face + 0.06), v(side * 0.34, y, face + 0.06));
            bright.bar(v(side * 0.5, y, face + 0.06), v(side * 0.56, y, face + 0.06), 0.11, 0.11);
        }

        // The block, on two guides in front of the beam, with its insulating strips.
        double front = out - 0.02;
        for (int side = -1; side <= 1; side += 2)
            bright.bar(v(side * 0.17, y - 0.02, z), v(side * 0.17, y - 0.02, front - 0.05), 0.1, 0.1);
        steel.bar(v(-0.36, y, face + 0.03), v(0.36, y, face + 0.03), 0.3, 0.06);
        cast.bar(v(-0.27, y, front - 0.07), v(0.27, y, front - 0.07), 0.26, 0.14);
        green.bar(v(-0.33, y + 0.11, front - 0.02), v(0.33, y + 0.11, front - 0.02), 0.08, 0.16);
        wood.bar(v(-0.33, y - 0.05, front - 0.02), v(0.33, y - 0.05, front - 0.02), 0.09, 0.16);
        for (int side = -1; side <= 1; side += 2)
            bright.bar(v(side * 0.12, y + 0.03, front), v(side * 0.12, y + 0.03, front + 0.03), 0.05, 0.05);

        // Its links, that fold outwards as the shoe comes up, and the spring that presses it down.
        double pin = y - 0.1, half = (pin - lug) / 2, elbow = Math.sqrt(Math.max(LINK * LINK - half * half, 0.0004));
        for (int side = -1; side <= 1; side += 2)
            for (double at : new double[]{out - 0.08, out + 0.06}) {
                Vec3 top = v(side * 0.22, pin, at), middle = v(side * (0.23 + elbow), pin - half, at), low = v(side * 0.24, lug, at);
                line(cast, 0.095, top, middle, low);
                if (at > out)
                    for (Vec3 joint : new Vec3[]{top, middle, low})
                        bright.bar(joint.add(0, 0, 0.03), joint.add(0, 0, 0.065), 0.05, 0.05);
            }
        double gap = y - 0.1 - lug + 0.04;
        for (int i = 0; i < 4; i++)
            red.bar(v(0, lug - 0.04 + gap * (i + 0.1) / 4, out), v(0, lug - 0.04 + gap * (i + 0.65) / 4, out), 0.14, 0.14);
        bright.bar(v(0, lug - 0.04, out), v(0, y - 0.1, out), 0.07, 0.07);

        // The shoe, with a sole worn bright, and turned up at its ends to climb onto the next rail.
        double body = bottom + 0.03 + (THICK - 0.03) / 2;
        cast.bar(v(-HALF, body, out), v(HALF, body, out), THICK - 0.03, WIDE);
        cast.bar(v(-HALF + 0.04, lug, out), v(HALF - 0.04, lug, out), 0.06, 0.1);
        bright.bar(v(-HALF, bottom + 0.015, out), v(HALF, bottom + 0.015, out), 0.03, WIDE - 0.02);
        for (int side = -1; side <= 1; side += 2) {
            cast.bar(v(side * (HALF - 0.015), body, out), v(side * (HALF + TIP), body + 0.08, out), THICK - 0.03, WIDE);
            bright.bar(v(side * (HALF - 0.005), bottom + 0.016, out), v(side * (HALF + TIP - 0.01), bottom + 0.092, out), 0.025, WIDE - 0.02);
        }
        pose.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen(ShoeBlockEntity be) {
        return true;
    }
}
