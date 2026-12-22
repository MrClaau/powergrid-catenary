package com.clau.catenary.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.phys.Vec3;

/**
 * Draws square bars between two points.
 * @param shaded whether it darkens each face by the way it looks, as the faces of a block are. The layers of blocks do
 *               not do that by themselves, and without it a thing made of bars is as flat as paper; the layers of
 *               entities do, and there it has to be left alone.
 * @param tubes  whether its picture is one of tubes: a band for each thickness of bar, with a light edge and a dark
 *               one, that runs the whole length of the bar whatever that is. Otherwise each face takes as much of the
 *               picture as it is big.
 */
record Brush(PoseStack pose, VertexConsumer buffer, TextureAtlasSprite sprite, int light, int overlay, boolean shaded, boolean tubes) {
    Brush(PoseStack pose, VertexConsumer buffer, TextureAtlasSprite sprite, int light, int overlay) {
        this(pose, buffer, sprite, light, overlay, false, false);
    }

    Brush with(TextureAtlasSprite other) {
        return new Brush(pose, buffer, other, light, overlay, shaded, tubes);
    }

    /** The same brush where the light is another. */
    Brush lit(int other) {
        return other == light ? this : new Brush(pose, buffer, sprite, other, overlay, shaded, tubes);
    }

    /** The same brush, darkening each face by the way it looks. */
    Brush shade() {
        return new Brush(pose, buffer, sprite, light, overlay, true, tubes);
    }

    /** The same brush, for a picture of tubes. */
    Brush tube() {
        return new Brush(pose, buffer, sprite, light, overlay, shaded, true);
    }

    /** In a picture of tubes, the row where the band starts for a bar that many pixels across, from one to four. */
    private static final int[] BAND = {0, 0, 2, 5, 9};

    /** How bright a face that looks that way is, as the game has it for the faces of blocks: 1 above, 0.5 below. */
    private int tone(Vec3 normal) {
        if (!shaded)
            return 0xFFFFFFFF;
        var n = pose.last().transformNormal((float) normal.x, (float) normal.y, (float) normal.z, new org.joml.Vector3f());
        float bright = Math.min(n.x * n.x * 0.6f + n.y * n.y * ((3 + n.y) / 4) + n.z * n.z * 0.8f, 1);
        int grey = Math.round(bright * 255);
        return 0xFF000000 | grey << 16 | grey << 8 | grey;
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
            // The light edge of a tube is the upper one on both sides.
            if (tubes && i == 3)
                quad(normals[i], length, sizes[i], a[j], a[i], b[i], b[j]);
            else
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
        float u = sprite.getU((float) Math.min(1, length)), v0 = sprite.getV0(), v = sprite.getV((float) Math.min(1, width));
        if (tubes) {
            int across = Math.clamp(Math.round(width * 16), 1, 4);
            u = sprite.getU1();
            v0 = sprite.getV(BAND[across] / 16f);
            v = sprite.getV((BAND[across] + across) / 16f);
        }
        float[] us = {sprite.getU0(), sprite.getU0(), u, u};
        float[] vs = {v0, v, v, v0};
        int tone = tone(normal);
        for (int k = 0; k < 4; k++) {
            int i = flip ? 3 - k : k;
            buffer.addVertex(pose.last(), (float) corners[i].x, (float) corners[i].y, (float) corners[i].z)
                    .setColor(tone).setUv(us[i], vs[i]).setOverlay(overlay).setLight(light)
                    .setNormal(pose.last(), (float) normal.x, (float) normal.y, (float) normal.z);
        }
    }
}
