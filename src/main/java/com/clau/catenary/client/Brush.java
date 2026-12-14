package com.clau.catenary.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.phys.Vec3;

/** Draws square bars between two points. */
record Brush(PoseStack pose, VertexConsumer buffer, TextureAtlasSprite sprite, int light, int overlay) {
    Brush with(TextureAtlasSprite other) {
        return new Brush(pose, buffer, other, light, overlay);
    }

    void bar(Vec3 from, Vec3 to, double height, double width) {
        Vec3 direction = to.subtract(from);
        double length = direction.length();
        if (length < 1e-4)
            return;
        direction = direction.scale(1 / length);
        // Bars across the train have their width along it, the others have it across.
        Vec3 across = Math.abs(direction.x) > 0.9 ? new Vec3(0, 0, 1) : new Vec3(1, 0, 0);
        Vec3 up = across.cross(direction).normalize();
        across = direction.cross(up).normalize();
        Vec3 h = up.scale(height / 2), w = across.scale(width / 2);
        Vec3[] a = {from.add(h).add(w), from.add(h).subtract(w), from.subtract(h).subtract(w), from.subtract(h).add(w)};
        Vec3[] b = new Vec3[4];
        for (int i = 0; i < 4; i++)
            b[i] = a[i].add(to.subtract(from));
        Vec3[] normals = {up, across.scale(-1), up.scale(-1), across};
        double[] sizes = {width, height, width, height};
        for (int i = 0; i < 4; i++) {
            int j = (i + 1) % 4;
            quad(normals[i], length, sizes[i], a[i], a[j], b[j], b[i]);
        }
        quad(direction.scale(-1), width, height, a[3], a[2], a[1], a[0]);
        quad(direction, width, height, b[0], b[1], b[2], b[3]);
    }

    /** Corners in order around the face, the first two along its short side. */
    void quad(Vec3 normal, double length, double width, Vec3... corners) {
        // The two sides of a face are told apart by the order of its corners.
        Vec3 winding = corners[1].subtract(corners[0]).cross(corners[2].subtract(corners[1]));
        boolean flip = winding.dot(normal) < 0;
        float u = sprite.getU((float) Math.min(1, length)), v = sprite.getV((float) Math.min(1, width));
        float[] us = {sprite.getU0(), sprite.getU0(), u, u};
        float[] vs = {sprite.getV0(), v, v, sprite.getV0()};
        for (int k = 0; k < 4; k++) {
            int i = flip ? 3 - k : k;
            buffer.addVertex(pose.last(), (float) corners[i].x, (float) corners[i].y, (float) corners[i].z)
                    .setColor(0xFFFFFFFF).setUv(us[i], vs[i]).setOverlay(overlay).setLight(light)
                    .setNormal(pose.last(), (float) normal.x, (float) normal.y, (float) normal.z);
        }
    }
}
