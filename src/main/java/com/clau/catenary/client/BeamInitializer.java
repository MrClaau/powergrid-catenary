package com.clau.catenary.client;

import com.clau.catenary.light.TrainLightBlockEntity;
import dev.lambdaurora.lambdynlights.api.DynamicLightsContext;
import dev.lambdaurora.lambdynlights.api.DynamicLightsInitializer;
import dev.lambdaurora.lambdynlights.api.behavior.DynamicLightBehaviorManager;
import dev.lambdaurora.lambdynlights.api.item.ItemLightSourceManager;

/** LambDynamicLights calls this, so nothing of it is loaded without that mod. It is named in neoforge.mods.toml. */
public class BeamInitializer implements DynamicLightsInitializer {
    @Override
    public void onInitializeDynamicLights(DynamicLightsContext context) {
        DynamicLightBehaviorManager manager = context.dynamicLightBehaviorManager();
        TrainLightBlockEntity.beams = light -> {
            if (light.glow() == 0) {
                light.beam = null;
            } else if (light.beam instanceof Beam beam && !beam.isRemoved()) {
                beam.update(false);
            } else {
                Beam beam = Beam.of(light);
                light.beam = beam;
                manager.add(beam);
                LightSource.ALL.add(beam);
            }
        };
    }

    @Override
    public void onInitializeDynamicLights(ItemLightSourceManager items) {
    }
}
