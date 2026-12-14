package com.clau.catenary.mixin;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.pantograph.PantographBlockEntity;
import com.clau.catenary.thirdrail.ShoeBlockEntity;
import com.clau.catenary.transformer.RoofTransformerBlockEntity;
import com.lycoris.loconautics.content.controls.panelgauge.GaugeMetric;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;

/** Loconautics keeps the blocks its gauges can read in an enum, this adds the pantograph, the third rail shoe and the roof transformer to it. */
@Mixin(value = GaugeMetric.Group.class, remap = false)
public abstract class GaugeGroupMixin {
    @Shadow
    @Final
    @Mutable
    private static GaugeMetric.Group[] $VALUES;

    @Invoker("<init>")
    private static GaugeMetric.Group powergrid_catenary$create(String name, int ordinal, String modId, String modName, String blockName,
                                                               Supplier<List<Class<? extends BlockEntity>>> sources) {
        throw new AssertionError();
    }

    @Inject(method = "<clinit>", at = @At(value = "FIELD", opcode = Opcodes.PUTSTATIC, shift = At.Shift.AFTER,
            target = "Lcom/lycoris/loconautics/content/controls/panelgauge/GaugeMetric$Group;$VALUES:[Lcom/lycoris/loconautics/content/controls/panelgauge/GaugeMetric$Group;"))
    private static void powergrid_catenary$addPantograph(CallbackInfo ci) {
        var all = Arrays.copyOf($VALUES, $VALUES.length + 2);
        all[all.length - 2] = powergrid_catenary$create("POWERGRID_CATENARY", all.length - 2, PowerGridCatenary.ID,
                "Create: Power Grid Catenary", "Pantograph", () -> List.of(PantographBlockEntity.class, ShoeBlockEntity.class));
        all[all.length - 1] = powergrid_catenary$create("POWERGRID_TRANSFORMER", all.length - 1, PowerGridCatenary.ID,
                "Create: Power Grid Catenary", "Roof Transformer", () -> List.of(RoofTransformerBlockEntity.class));
        $VALUES = all;
    }
}
