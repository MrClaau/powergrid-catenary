package com.clau.catenary.client;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.light.TrainLightItem;
import com.clau.catenary.pantograph.PantographItem;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ItemLike;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.patryk3211.powergrid.collections.ModdedEntities;

@EventBusSubscriber(modid = PowerGridCatenary.ID, value = Dist.CLIENT)
public final class CatenaryClient {
    private CatenaryClient() {
    }

    /** Breaking a track of ours shows on the whole of its curves, as it does on a track of Create. */
    @SubscribeEvent
    static void trackEffects(net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent event) {
        event.registerBlock(new com.simibubi.create.content.trains.track.TrackBlock.RenderProperties(), PowerGridCatenary.RAILWAY_TRACK.get());
    }

    @SubscribeEvent
    static void chunkGone(net.neoforged.neoforge.event.level.ChunkEvent.Unload event) {
        if (event.getLevel().isClientSide())
            TrackLooks.forget(event.getChunk().getPos().toLong());
    }

    @SubscribeEvent
    static void left(net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut event) {
        TrackLooks.clear();
    }

    @SubscribeEvent
    static void baked(net.neoforged.neoforge.client.event.ModelEvent.BakingCompleted event) {
        TrackLooks.baked();
    }

    @SubscribeEvent
    static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(PowerGridCatenary.PANTOGRAPH_BE.get(), PantographRenderer::new);
        event.registerBlockEntityRenderer(PowerGridCatenary.SHOE_BE.get(), ShoeRenderer::new);
        event.registerEntityRenderer(PowerGridCatenary.THIRD_RAIL_ENTITY.get(), ThirdRailRenderer::new);
        event.registerBlockEntityRenderer(PowerGridCatenary.TRAIN_LIGHT_BE.get(), TrainLightRenderer::new);
        event.registerBlockEntityRenderer(PowerGridCatenary.JUMPER_BE.get(), JumperRenderer::new);
        event.registerBlockEntityRenderer(PowerGridCatenary.LINE_SIGNAL_BE.get(), SignalRenderers.Lamps::new);
        event.registerBlockEntityRenderer(PowerGridCatenary.BALISE_BE.get(), SignalRenderers.Balises::new);
        event.registerBlockEntityRenderer(PowerGridCatenary.SPEED_SIGN_BE.get(), BoardRenderers.Signs::new);
        event.registerBlockEntityRenderer(PowerGridCatenary.DYNAMIC_SPEED_SIGN_BE.get(), BoardRenderers.Signs::new);
        event.registerBlockEntityRenderer(PowerGridCatenary.DMI_BE.get(), BoardRenderers.Dmi::new);
        event.registerBlockEntityRenderer(PowerGridCatenary.CONTROL_DESK_BE.get(), DeskRenderer::new);
        event.registerBlockEntityRenderer(PowerGridCatenary.POINT_MACHINE_BE.get(), SignalRenderers.Targets::new);
        // Only the two items of its frequency, in their boxes, as Create draws them on a redstone link.
        event.registerBlockEntityRenderer(PowerGridCatenary.TRACK_ANTENNA_BE.get(), com.simibubi.create.foundation.blockEntity.renderer.SmartBlockEntityRenderer::new);
    }

    @SubscribeEvent
    static void itemModels(FMLClientSetupEvent event) {
        com.clau.catenary.interlocking.PlanPackets.receiver = Plan::tell;
        net.createmod.ponder.foundation.PonderIndex.addPlugin(new com.clau.catenary.client.ponder.CatenaryPonder());
        // The speed unit can be chosen from the list of mods, as well as in the file of options.
        net.neoforged.fml.ModList.get().getModContainerById(PowerGridCatenary.ID).ifPresent(container ->
                container.registerExtensionPoint(net.neoforged.neoforge.client.gui.IConfigScreenFactory.class,
                        net.neoforged.neoforge.client.gui.ConfigurationScreen::new));
        event.enqueueWork(() -> {
            for (var pantograph : new ItemLike[]{PowerGridCatenary.PANTOGRAPH, PowerGridCatenary.DIAMOND_PANTOGRAPH})
                ItemProperties.register(pantograph.asItem(), ResourceLocation.fromNamespaceAndPath(PowerGridCatenary.ID, "color"),
                        (stack, level, entity, seed) -> PantographItem.color(stack).getId() / 16f);
            for (var light : new ItemLike[]{PowerGridCatenary.MARKER_LIGHT, PowerGridCatenary.HEADLIGHT})
                ItemProperties.register(light.asItem(), ResourceLocation.fromNamespaceAndPath(PowerGridCatenary.ID, "color"),
                        (stack, level, entity, seed) -> TrainLightItem.color(stack).ordinal() / 10f);
        });
    }

    /** Last, because it takes the place of the renderer that Power Grid registers for the same entity. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void replaceWireRenderer(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModdedEntities.HANGING_WIRE.get(), CatenaryWireRenderer::new);
    }
}
