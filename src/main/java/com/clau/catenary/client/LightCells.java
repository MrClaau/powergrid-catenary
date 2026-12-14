package com.clau.catenary.client;

import net.caffeinemc.mods.sodium.client.model.quad.properties.ModelQuadFacing;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.ChunkBuildBuffers;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.material.DefaultMaterials;
import net.caffeinemc.mods.sodium.client.render.chunk.vertex.format.ChunkVertexEncoder;
import net.irisshaders.iris.shaderpack.materialmap.WorldRenderingSettings;
import net.irisshaders.iris.vertices.sodium.terrain.ChunkVertexExtension;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;

/**
 * Shader packs with coloured light let the colours spread from the blocks that they find in the chunks. A beam has no
 * blocks, so it leaves quads without any size where it passes and where it ends, which only those packs notice.
 * Iris does the same for the light block of the game.
 */
public final class LightCells {
    private static final ThreadLocal<ChunkVertexEncoder.Vertex[]> QUAD = ThreadLocal.withInitial(ChunkVertexEncoder.Vertex::uninitializedQuad);

    private LightCells() {
    }

    /** On the threads that build the chunks. */
    public static void add(ChunkBuildBuffers buffers, SectionPos section) {
        if (LightSource.ALL.isEmpty())
            return;
        var numbers = WorldRenderingSettings.INSTANCE.getBlockStateIds();
        if (numbers == null)
            return;
        for (LightSource source : LightSource.ALL) {
            int number = numbers.getInt(source.looks());
            if (number < 0)
                continue;
            for (BlockPos cell : source.cells())
                if (cell.getX() >> 4 == section.x() && cell.getY() >> 4 == section.y() && cell.getZ() >> 4 == section.z())
                    add(buffers, cell.getX() & 15, cell.getY() & 15, cell.getZ() & 15, number, (byte) source.looks().getLightEmission());
        }
    }

    private static void add(ChunkBuildBuffers buffers, int x, int y, int z, int number, byte emission) {
        var quad = QUAD.get();
        for (var vertex : quad) {
            var extra = (ChunkVertexExtension) vertex;
            extra.iris$ignoresMidBlock(true);
            extra.iris$setData(emission, (byte) 0, number, x, y, z);
            vertex.x = x + 0.25f;
            vertex.y = y + 0.25f;
            vertex.z = z + 0.25f;
            vertex.u = vertex.v = 0;
            vertex.color = 0;
            vertex.light = emission << 4 | emission << 20;
        }
        var material = DefaultMaterials.CUTOUT_MIPPED;
        buffers.get(material).getVertexBuffer(ModelQuadFacing.UNASSIGNED).push(quad, material);
    }
}
