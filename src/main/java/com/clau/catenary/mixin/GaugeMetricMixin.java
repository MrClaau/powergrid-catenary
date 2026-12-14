package com.clau.catenary.mixin;

import com.clau.catenary.contact.Readout;
import com.clau.catenary.contact.Metered;
import com.clau.catenary.transformer.RoofTransformerBlockEntity;
import com.lycoris.loconautics.content.controls.panelgauge.GaugeMetric;
import net.minecraft.ChatFormatting;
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
import java.util.function.Function;

/** What a Loconautics gauge can show of a pantograph or a roof transformer. The names are saved with the gauges, so they must not change. */
@Mixin(value = GaugeMetric.class, remap = false)
public abstract class GaugeMetricMixin {
    @Shadow
    @Final
    @Mutable
    private static GaugeMetric[] $VALUES;

    @Invoker("<init>")
    private static GaugeMetric powergrid_catenary$create(String name, int ordinal, GaugeMetric.Group group,
                                                         Function<BlockEntity, String> reader, Function<BlockEntity, Float> normalizer,
                                                         ChatFormatting colour, int background) {
        throw new AssertionError();
    }

    @Inject(method = "<clinit>", at = @At(value = "FIELD", opcode = Opcodes.PUTSTATIC, shift = At.Shift.AFTER,
            target = "Lcom/lycoris/loconautics/content/controls/panelgauge/GaugeMetric;$VALUES:[Lcom/lycoris/loconautics/content/controls/panelgauge/GaugeMetric;"))
    private static void powergrid_catenary$addCatenary(CallbackInfo ci) {
        var group = GaugeMetric.Group.valueOf("POWERGRID_CATENARY");
        int next = $VALUES.length;
        var all = Arrays.copyOf($VALUES, next + 7);
        all[next] = powergrid_catenary$create("CATENARY_VOLTAGE", next, group,
                powergrid_catenary$of(Readout::voltageText), powergrid_catenary$of(Readout::voltageFraction), ChatFormatting.AQUA, 9);
        all[next + 1] = powergrid_catenary$create("CATENARY_CURRENT", next + 1, group,
                powergrid_catenary$of(Readout::currentText), powergrid_catenary$of(Readout::currentFraction), ChatFormatting.GOLD, 22);
        all[next + 2] = powergrid_catenary$create("CATENARY_POWER", next + 2, group,
                powergrid_catenary$of(Readout::powerText), powergrid_catenary$of(Readout::powerFraction), ChatFormatting.GREEN, 17);
        var transformer = GaugeMetric.Group.valueOf("POWERGRID_TRANSFORMER");
        all[next + 3] = powergrid_catenary$create("TRANSFORMER_VOLTAGE", next + 3, transformer,
                powergrid_catenary$of(Readout::voltageText), powergrid_catenary$of(Readout::voltageFraction), ChatFormatting.AQUA, 9);
        all[next + 4] = powergrid_catenary$create("TRANSFORMER_CURRENT", next + 4, transformer,
                powergrid_catenary$of(Readout::currentText), powergrid_catenary$of(Readout::currentFraction), ChatFormatting.GOLD, 22);
        all[next + 5] = powergrid_catenary$create("TRANSFORMER_POWER", next + 5, transformer,
                powergrid_catenary$of(Readout::powerText), powergrid_catenary$of(Readout::powerFraction), ChatFormatting.GREEN, 17);
        all[next + 6] = powergrid_catenary$create("TRANSFORMER_TEMPERATURE", next + 6, transformer,
                be -> be instanceof RoofTransformerBlockEntity roof ? roof.temperatureText() : null,
                be -> be instanceof RoofTransformerBlockEntity roof ? roof.temperatureFraction() : null, ChatFormatting.RED, 27);
        $VALUES = all;
    }

    private static <T> Function<BlockEntity, T> powergrid_catenary$of(Function<Readout, T> value) {
        return be -> be instanceof Metered source ? value.apply(source.readout()) : null;
    }
}
