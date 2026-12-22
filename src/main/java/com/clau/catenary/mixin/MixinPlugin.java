package com.clau.catenary.mixin;

import net.neoforged.fml.loading.LoadingModList;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

/** The gauges are only there when Loconautics is, the shader packs when Iris is, and the switch stands when Steam 'n' Rails is. */
public class MixinPlugin implements IMixinConfigPlugin {
    @Override
    public boolean shouldApplyMixin(String target, String mixin) {
        return switch (mixin.substring(mixin.lastIndexOf('.') + 1)) {
            case "ShaderMaterialMixin" -> isLoaded("iris");
            case "ChunkMeshMixin" -> isLoaded("iris") && isLoaded("sodium");
            case "SwitchStandMixin", "SwitchStandRendererMixin" -> isLoaded("railways");
            case "CordUnloadMixin", "GirderMixin", "TrackEdgeMixin", "CurveVisualMixin", "CurveRendererMixin", "TrackPlacementMixin", "CrossingRedrawMixin", "CurveShapeMixin", "CurveOwnerMixin" -> true;
            default -> isLoaded("loconautics");
        };
    }

    private static boolean isLoaded(String mod) {
        return LoadingModList.get().getModFileById(mod) != null;
    }

    @Override
    public void onLoad(String mixinPackage) {
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public void acceptTargets(Set<String> mine, Set<String> others) {
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {
    }

    @Override
    public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {
    }
}
