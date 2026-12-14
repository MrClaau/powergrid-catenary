package com.clau.catenary.mixin;

import com.clau.catenary.light.ShaderLights;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.irisshaders.iris.shaderpack.materialmap.BlockEntry;
import net.irisshaders.iris.shaderpack.materialmap.BlockMaterialMapping;
import net.irisshaders.iris.shaderpack.materialmap.TagEntry;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/** Shader packs know the colour of a light by a list of blocks, and ours are in none. */
@Mixin(value = BlockMaterialMapping.class, remap = false)
public class ShaderMaterialMixin {
    @Inject(method = "createBlockStateIdMap", at = @At("RETURN"), require = 0)
    private static void powergrid_catenary$addLights(Int2ObjectLinkedOpenHashMap<List<BlockEntry>> blocks,
                                                     Int2ObjectLinkedOpenHashMap<List<TagEntry>> tags,
                                                     CallbackInfoReturnable<Object2IntMap<BlockState>> result) {
        ShaderLights.add(name -> {
            for (var entry : blocks.int2ObjectEntrySet())
                for (BlockEntry block : entry.getValue())
                    if (name.equals(block.id().getNamespace() + ":" + block.id().getName()))
                        return entry.getIntKey();
            return -1;
        }, result.getReturnValue());
    }
}
