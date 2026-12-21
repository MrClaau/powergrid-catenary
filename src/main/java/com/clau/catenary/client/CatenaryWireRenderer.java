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
import net.minecraft.resources.ResourceLocation;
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
        return PowerGridCatenary.isCatenaryWire(wire.getItem());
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
        if (wire.getItem() == PowerGridCatenary.RIGID_CATENARY.get()) {
            if (!wire.isOverheated())
                rigid(wire, pose, buffers);
            return;
        }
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
        int colour = wire.getColor() | 0xFF000000;

        double startHeight = messengerHeight(level, wire.getEndpoint1());
        double endHeight = messengerHeight(level, wire.getEndpoint2());
        // An anchored end brings the messenger wire down to the contact wires, and then it is pulled straight.
        double sag = Math.min(MAX_SAG, SAG * span * span) * Math.min(startHeight, endHeight) / CantileverBlock.SYSTEM_HEIGHT;

        var camera = entityRenderDispatcher.camera.getPosition();
        boolean far = wire.getBoundingBox().distanceToSqr(camera) > FAR * FAR;
        int segments = Math.max(4, (int) Math.round(span / (far ? 4 : 1)));
        boolean messenger = startHeight > 0 || endHeight > 0;
        Vec3[] contacts = new Vec3[segments + 1], tops = new Vec3[segments + 1];
        for (int i = 0; i <= segments; i++) {
            double t = (double) i / segments;
            contacts[i] = contact(wire, t, span, along);
            tops[i] = contacts[i].add(0, height(t, startHeight, endHeight, sag), 0);
        }
        // One texture at a time: asking for the next buffer can close the one before. The iron line has a black
        // messenger, and contact wires and droppers of bare steel, polished by the pantographs.
        ResourceLocation texture = getTextureLocation(wire);
        if (messenger) {
            var top = new Brush(level, origin, pose, buffers.getBuffer(RenderType.entityCutoutNoCull(texture)), colour);
            for (int i = 1; i <= segments; i++)
                top.line(tops[i - 1], tops[i], MESSENGER);
        }
        ResourceLocation lower = wire.getItem() == PowerGridCatenary.IRON_CATENARY_WIRE.get() ? STEEL : texture;
        var brush = new Brush(level, origin, pose, buffers.getBuffer(RenderType.entityCutoutNoCull(lower)), colour);
        for (int i = 1; i <= segments; i++) {
            brush.line(contacts[i - 1].add(side), contacts[i].add(side), CONTACT);
            brush.line(contacts[i - 1].subtract(side), contacts[i].subtract(side), CONTACT);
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

    private static final ResourceLocation STEEL = ResourceLocation.fromNamespaceAndPath(PowerGridCatenary.ID, "textures/special/steel_contact_wire.png");
    private static final ResourceLocation POLISHED = ResourceLocation.withDefaultNamespace("textures/block/iron_block.png");

    /**
     * A rigid catenary: a black steel beam shaped like a rail upside down, straight from mount to mount. Its flange is
     * held by the clamps and the pantograph runs on the head, which it polishes bright.
     */
    private void rigid(HangingWireEntity wire, PoseStack pose, MultiBufferSource buffers) {
        if (wire.terminalPos1 == null || wire.terminalPos2 == null)
            return;
        Level level = wire.level();
        Vec3 origin = wire.position();
        Vec3 a = wire.terminalPos1.subtract(origin), b = wire.terminalPos2.subtract(origin);
        Vec3 along = b.subtract(a).multiply(1, 0, 1).normalize();
        Vec3 across = new Vec3(-along.z, 0, along.x);
        int pieces = Math.max(1, (int) Math.ceil(a.distanceTo(b)));
        var beam = new Brush(level, origin, pose, buffers.getBuffer(RenderType.entityCutoutNoCull(getTextureLocation(wire))), 0xFFFFFFFF);
        // Head at the bottom, web, and the wide flange on top: {height of the middle, offset across, size}.
        double[][] parts = {{0.035, -0.035, 0.07}, {0.035, 0.035, 0.07}, {0.095, 0, 0.055}, {0.135, 0, 0.055},
                {0.18, -0.07, 0.05}, {0.18, 0, 0.05}, {0.18, 0.07, 0.05}};
        for (int i = 0; i < pieces; i++) {
            Vec3 from = a.lerp(b, (double) i / pieces), to = a.lerp(b, (double) (i + 1) / pieces);
            for (double[] part : parts) {
                Vec3 shift = across.scale(part[1]).add(0, part[0], 0);
                beam.line(from.add(shift), to.add(shift), (float) part[2]);
            }
        }
        var shine = new Brush(level, origin, pose, buffers.getBuffer(RenderType.entityCutoutNoCull(POLISHED)), 0xFFFFFFFF);
        for (int i = 0; i < pieces; i++)
            shine.line(a.lerp(b, (double) i / pieces).add(0, 0.008, 0), a.lerp(b, (double) (i + 1) / pieces).add(0, 0.008, 0), 0.03f);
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
