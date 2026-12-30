package com.clau.catenary.client;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.jumper.JumperBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import dev.ryanhcode.sable.companion.SableCompanion;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;

/** The cable between two carriages, hanging in a deep U. Each end draws its own half, so both show the same curve. */
public class JumperRenderer extends SafeBlockEntityRenderer<JumperBlockEntity> {
    private static final ResourceLocation HOSE = ResourceLocation.fromNamespaceAndPath(PowerGridCatenary.ID, "block/hose");
    private static final ResourceLocation PLUG = ResourceLocation.withDefaultNamespace("block/netherite_block");
    private static final double THICK = 0.075, PLUG_THICK = 0.135, PLUG_LENGTH = 0.2;
    private static final int BEND = 4, SEGMENTS = 14, SIDES = 8;

    public JumperRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    protected void renderSafe(JumperBlockEntity be, float partialTicks, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        BlockPos partner = be.partner();
        if (partner == null || !(be.getLevel().getBlockEntity(partner) instanceof JumperBlockEntity other))
            return;
        Vec3 ahead = ahead(be), start = socket(be);
        // In a scene of Ponder there are no carriages: the two stand in the same place and nothing moves.
        if (be.isVirtual()) {
            curve(pose, buffers.getBuffer(RenderType.solid()), start.subtract(Vec3.atLowerCornerOf(be.getBlockPos())), ahead,
                    socket(other).subtract(Vec3.atLowerCornerOf(be.getBlockPos())), ahead(other), new Vec3(0, -1, 0), light, overlay);
            return;
        }
        var here = SableCompanion.INSTANCE.getContainingClient(be.getBlockPos());
        var there = SableCompanion.INSTANCE.getContainingClient(partner);
        if (here == null || there == null)
            return;
        // Everything as seen from this carriage, where the other one moves.
        Vector3d end = there.renderPose().transformPosition(vector(socket(other)));
        here.renderPose().transformPositionInverse(end);
        Vector3d back = there.renderPose().transformNormal(vector(ahead(other)));
        here.renderPose().transformNormalInverse(back);
        Vector3d fall = here.renderPose().transformNormalInverse(new Vector3d(0, -1, 0));
        Vec3 origin = Vec3.atLowerCornerOf(be.getBlockPos());
        curve(pose, buffers.getBuffer(RenderType.solid()), start.subtract(origin), ahead, vec(end).subtract(origin), vec(back), vec(fall), light, overlay);
    }

    private static void curve(PoseStack pose, VertexConsumer buffer, Vec3 a, Vec3 outA, Vec3 b, Vec3 outB, Vec3 down, int light, int overlay) {
        var atlas = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS);
        double plug = Math.min(PLUG_LENGTH, a.distanceTo(b) * 0.2);
        Vec3 tipA = a.add(outA.scale(plug)), tipB = b.add(outB.scale(plug));
        double gap = tipA.distanceTo(tipB);
        // It is always the same cable: the closer the carriages, the deeper it hangs.
        double depth = Math.max(0.65, 1.3 - 0.2 * gap);
        // Across the U, so that the rings never twist.
        Vec3 across = outA.cross(down).normalize();
        tube(pose, buffer, atlas.apply(PLUG), new Vec3[]{a, tipA}, new Vec3[]{outA, outA}, across, PLUG_THICK, light, overlay);
        lid(pose, buffer, atlas.apply(PLUG), tipA, outA, across, PLUG_THICK, light, overlay);
        Vec3[] line = new Vec3[SEGMENTS + 1], along = new Vec3[SEGMENTS + 1];
        Vec3 over = tipB.subtract(tipA).normalize();
        for (int i = 0; i <= SEGMENTS; i++) {
            double[] at = u(i, gap, depth);
            line[i] = tipA.add(over.scale(at[0])).add(down.scale(at[1]));
        }
        for (int i = 0; i <= SEGMENTS; i++)
            along[i] = i == 0 ? outA : i == SEGMENTS ? over : line[i + 1].subtract(line[i - 1]).normalize();
        tube(pose, buffer, atlas.apply(HOSE), line, along, across, THICK, light, overlay);
    }

    /** One half of the U: it bends down out of the plug, falls straight and turns round to the middle. Gives how far over and how far down. */
    private static double[] u(int step, double gap, double depth) {
        double bend = Math.min(0.14, gap * 0.2), half = gap / 2 - bend, round = Math.min(half, depth * 0.6);
        if (step <= BEND) {
            double angle = Math.PI / 2 * step / BEND;
            return new double[]{bend * Math.sin(angle), bend * (1 - Math.cos(angle))};
        }
        double angle = Math.PI / 2 * (step - BEND - 1) / (SEGMENTS - BEND - 1);
        return new double[]{bend + half * (1 - Math.cos(angle)), depth - round + round * Math.sin(angle)};
    }

    private static Vec3 around(Vec3 along, Vec3 across, int side) {
        Vec3 right = across.subtract(along.scale(across.dot(along))).normalize(), up = along.cross(right);
        double angle = 2 * Math.PI * side / SIDES;
        return right.scale(Math.cos(angle)).add(up.scale(Math.sin(angle)));
    }

    private static void tube(PoseStack pose, VertexConsumer buffer, TextureAtlasSprite sprite, Vec3[] line, Vec3[] along, Vec3 across,
                             double radius, int light, int overlay) {
        for (int i = 0; i + 1 < line.length; i++)
            for (int side = 0; side < SIDES; side++) {
                Vec3 a0 = around(along[i], across, side), a1 = around(along[i], across, side + 1);
                Vec3 b0 = around(along[i + 1], across, side), b1 = around(along[i + 1], across, side + 1);
                float u0 = sprite.getU((float) side / SIDES), u1 = sprite.getU((side + 1f) / SIDES);
                // The ribs of the texture, at about the same distance on every piece.
                float v0 = sprite.getV0(), v1 = sprite.getV((float) Math.min(1, line[i].distanceTo(line[i + 1]) * 4));
                vertex(pose, buffer, line[i].add(a0.scale(radius)), a0, u0, v0, light, overlay);
                vertex(pose, buffer, line[i].add(a1.scale(radius)), a1, u1, v0, light, overlay);
                vertex(pose, buffer, line[i + 1].add(b1.scale(radius)), b1, u1, v1, light, overlay);
                vertex(pose, buffer, line[i + 1].add(b0.scale(radius)), b0, u0, v1, light, overlay);
            }
    }

    private static void lid(PoseStack pose, VertexConsumer buffer, TextureAtlasSprite sprite, Vec3 at, Vec3 along, Vec3 across,
                            double radius, int light, int overlay) {
        for (int side = 0; side < SIDES; side += 2)
            for (int corner : new int[]{-1, side, side + 1, side + 2}) {
                Vec3 to = corner < 0 ? at : at.add(around(along, across, corner).scale(radius));
                vertex(pose, buffer, to, along, sprite.getU(corner < 0 ? 0.5f : 0.2f * (corner - side)), sprite.getV(corner < 0 ? 0.5f : 0), light, overlay);
            }
    }

    private static void vertex(PoseStack pose, VertexConsumer buffer, Vec3 at, Vec3 normal, float u, float v, int light, int overlay) {
        buffer.addVertex(pose.last(), (float) at.x, (float) at.y, (float) at.z).setColor(0xFFFFFFFF).setUv(u, v).setOverlay(overlay)
                .setLight(light).setNormal(pose.last(), (float) normal.x, (float) normal.y, (float) normal.z);
    }

    private static Vec3 ahead(JumperBlockEntity be) {
        return Vec3.atLowerCornerOf(be.getBlockState().getValue(HorizontalElectricBlock.HORIZONTAL_FACING).getNormal());
    }

    private static Vec3 socket(JumperBlockEntity be) {
        return be.getBlockPos().getCenter().add(ahead(be).scale(JumperBlockEntity.SOCKET));
    }

    private static Vector3d vector(Vec3 v) {
        return new Vector3d(v.x, v.y, v.z);
    }

    private static Vec3 vec(Vector3d v) {
        return new Vec3(v.x, v.y, v.z);
    }

    @Override
    public AABB getRenderBoundingBox(JumperBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(JumperBlockEntity.STRETCH);
    }

    @Override
    public boolean shouldRenderOffScreen(JumperBlockEntity be) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 128;
    }
}
