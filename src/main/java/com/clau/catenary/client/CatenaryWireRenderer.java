package com.clau.catenary.client;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.support.CantileverBlock;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;
import org.patryk3211.powergrid.electricity.wire.HangingWireEntity;
import org.patryk3211.powergrid.electricity.wire.HangingWireRenderer;
import org.patryk3211.powergrid.electricity.wire.IWireEndpoint;

/**
 * Power Grid's own renderer, except for catenary spans: those are a messenger wire in a deep curve
 * with two level contact wires hanging from it on droppers.
 */
public class CatenaryWireRenderer extends HangingWireRenderer {
    private static final float CONTACT = 0.045f, MESSENGER = 0.055f, DROPPER = 0.022f;
    /** Half the distance between the two contact wires. */
    private static final double APART = 0.07;
    private static final double DROPPER_SPACING = 2.5;
    /** Sag of the messenger wire per square block of span, and the most there is room for. */
    private static final double SAG = 0.0012, MAX_SAG = 0.85;
    private static final double FAR = 48;

    public CatenaryWireRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    private static boolean isCatenary(HangingWireEntity wire) {
        return wire.getItem() == PowerGridCatenary.CATENARY_WIRE.get();
    }

    @Override
    public boolean shouldRender(HangingWireEntity wire, Frustum frustum, double x, double y, double z) {
        return super.shouldRender(wire, frustum, x, y, z)
                // The messenger wire is above the box of the entity.
                || isCatenary(wire) && wire.shouldRender(x, y, z)
                && frustum.isVisible(wire.getBoundingBox().expandTowards(0, CantileverBlock.SYSTEM_HEIGHT, 0).inflate(0.5));
    }

    @Override
    public void render(HangingWireEntity wire, float yaw, float partialTicks, PoseStack pose, MultiBufferSource buffers, int light) {
        var curve = wire.curveParams;
        if (!isCatenary(wire) || curve == null || curve.isVertical() || !curve.valid) {
            super.render(wire, yaw, partialTicks, pose, buffers, light);
            return;
        }
        if (wire.isOverheated())
            return;

        Level level = wire.level();
        Vec3 origin = wire.position();
        double span = curve.getCurveSpan();
        Vec3 along = curve.getNormal();
        Vec3 side = new Vec3(-along.z, 0, along.x).scale(APART);
        var brush = new Brush(level, origin, pose,
                buffers.getBuffer(RenderType.entityCutoutNoCull(getTextureLocation(wire))), wire.getColor() | 0xFF000000);

        double startHeight = messengerHeight(level, wire.getEndpoint1());
        double endHeight = messengerHeight(level, wire.getEndpoint2());
        // An anchored end brings the messenger wire down to the contact wires, and then it is pulled straight.
        double sag = Math.min(MAX_SAG, SAG * span * span) * Math.min(startHeight, endHeight) / CantileverBlock.SYSTEM_HEIGHT;

        var camera = entityRenderDispatcher.camera.getPosition();
        boolean far = wire.getBoundingBox().distanceToSqr(camera) > FAR * FAR;
        int segments = Math.max(4, (int) Math.round(span / (far ? 4 : 1)));
        Vec3 lastContact = null, lastMessenger = null;
        boolean messenger = startHeight > 0 || endHeight > 0;
        for (int i = 0; i <= segments; i++) {
            double t = (double) i / segments;
            Vec3 contact = contact(wire, t, span, along);
            Vec3 top = contact.add(0, height(t, startHeight, endHeight, sag), 0);
            if (i > 0) {
                brush.line(lastContact.add(side), contact.add(side), CONTACT);
                brush.line(lastContact.subtract(side), contact.subtract(side), CONTACT);
                if (messenger)
                    brush.line(lastMessenger, top, MESSENGER);
            }
            lastContact = contact;
            lastMessenger = top;
        }
        if (!messenger || far)
            return;
        int droppers = Math.max(1, (int) Math.round(span / DROPPER_SPACING));
        for (int i = 0; i < droppers; i++) {
            double t = (i + 0.5) / droppers;
            Vec3 contact = contact(wire, t, span, along);
            double height = height(t, startHeight, endHeight, sag);
            if (height > 0.1)
                // They hold the two contact wires by turns.
                brush.line(contact.add(i % 2 == 0 ? side : side.scale(-1)), contact.add(0, height, 0), DROPPER);
        }
    }

    private static Vec3 contact(HangingWireEntity wire, double t, double span, Vec3 along) {
        double x = (t - 0.5) * span;
        return new Vec3(along.x * x, wire.curveParams.apply(x), along.z * x);
    }

    private static double height(double t, double start, double end, double sag) {
        return start + (end - start) * t - 4 * sag * t * (1 - t);
    }

    private static double messengerHeight(Level level, IWireEndpoint end) {
        return end instanceof BlockWireEndpoint block && level.getBlockState(block.getPos()).getBlock() instanceof CantileverBlock
                ? CantileverBlock.SYSTEM_HEIGHT : 0;
    }

    /** Draws straight pieces of wire with a square section, lit by the block they are in. */
    private record Brush(Level level, Vec3 origin, PoseStack pose, VertexConsumer buffer, int colour) {
        void line(Vec3 a, Vec3 b, float thickness) {
            Vec3 direction = b.subtract(a);
            Vec3 helper = Math.abs(direction.y) > 0.7 * direction.length() ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
            Vec3 across = direction.cross(helper).normalize();
            Vec3 over = across.cross(direction).normalize();
            double half = thickness / 2 * Math.sqrt(2);
            BlockPos at = BlockPos.containing(a.add(b).scale(0.5).add(origin));
            int light = LightTexture.pack(level.getBrightness(LightLayer.BLOCK, at), level.getBrightness(LightLayer.SKY, at));
            renderSegment(pose, buffer, a.x, a.y, a.z, b.x, b.y, b.z,
                    across.add(over).normalize().scale(half), across.subtract(over).normalize().scale(half),
                    light, colour, thickness, 0, (float) direction.length(), 0, false);
        }
    }
}
