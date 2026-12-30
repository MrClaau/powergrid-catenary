package com.clau.catenary.client.ponder;

import com.clau.catenary.PowerGridCatenary;
import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.createmod.ponder.api.registration.PonderTagRegistrationHelper;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ItemLike;

/**
 * The scenes that the game plays while the ponder key is held over an item of this mod, as Create does with its own.
 * Each one is played on a small scenario of {@code assets/powergrid_catenary/ponder}, written by
 * {@code tools/ponder/sets.py}.
 */
public class CatenaryPonder implements PonderPlugin {
    /** Everything of this mod, in the index of Create. */
    public static final ResourceLocation RAILWAY = ResourceLocation.fromNamespaceAndPath(PowerGridCatenary.ID, "railway");

    @Override
    public String getModId() {
        return PowerGridCatenary.ID;
    }

    @Override
    public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        PonderSceneRegistrationHelper<ItemLike> items = helper.withKeyFunction(item -> BuiltInRegistries.ITEM.getKey(item.asItem()));
        items.forComponents(PowerGridCatenary.RAILWAY_TRACK).addStoryBoard("railway_track", TrackScenes::railwayTrack, RAILWAY);
        items.forComponents(PowerGridCatenary.POINT_MACHINE, PowerGridCatenary.ROUTE_INDICATOR).addStoryBoard("point_machine", TrackScenes::pointMachine, RAILWAY);
        items.forComponents(PowerGridCatenary.LINE_SIGNAL).addStoryBoard("line_signal", SignalScenes::lineSignal, RAILWAY);
        items.forComponents(PowerGridCatenary.FIXED_BALISE, PowerGridCatenary.SWITCHABLE_BALISE, PowerGridCatenary.LEU)
                .addStoryBoard("balises", SignalScenes::balises, RAILWAY);
        items.forComponents(PowerGridCatenary.SPEED_SIGN, PowerGridCatenary.DYNAMIC_SPEED_SIGN, PowerGridCatenary.LINKER)
                .addStoryBoard("speed_signs", SignalScenes::speedSigns, RAILWAY);
        items.forComponents(PowerGridCatenary.CABINET, PowerGridCatenary.CONTROL_DESK, PowerGridCatenary.CONTROL_CABLE)
                .addStoryBoard("signal_manager", SignalScenes::signalManager, RAILWAY);
        items.forComponents(PowerGridCatenary.EVC, PowerGridCatenary.DMI, PowerGridCatenary.BALISE_ANTENNA, PowerGridCatenary.TRAIN_RADIO)
                .addStoryBoard("onboard", TrainScenes::onboard, RAILWAY);
        items.forComponents(PowerGridCatenary.TRACK_ANTENNA, PowerGridCatenary.COVERAGE_METER, PowerGridCatenary.TRAIN_RADIO)
                .addStoryBoard("radio", TrainScenes::radio, RAILWAY);
        items.forComponents(PowerGridCatenary.TRACK_ANTENNA, PowerGridCatenary.CONCENTRATOR).addStoryBoard("radio_link", TrainScenes::radioLink, RAILWAY);
        items.forComponents(PowerGridCatenary.CANTILEVER, PowerGridCatenary.DARK_CANTILEVER, PowerGridCatenary.CATENARY_WIRE, PowerGridCatenary.IRON_CATENARY_WIRE,
                PowerGridCatenary.CONTACT_WIRE, PowerGridCatenary.RAIL_BOND).addStoryBoard("catenary", TrainScenes::catenary, RAILWAY);
        items.forComponents(PowerGridCatenary.RIGID_MOUNT, PowerGridCatenary.RIGID_CATENARY).addStoryBoard("rigid_catenary", PowerScenes::rigidCatenary, RAILWAY);
        items.forComponents(PowerGridCatenary.THIRD_RAIL, PowerGridCatenary.SHOE).addStoryBoard("third_rail", PowerScenes::thirdRail, RAILWAY);
        items.forComponents(PowerGridCatenary.ROOF_TRANSFORMER).addStoryBoard("roof_transformer", PowerScenes::roofTransformer, RAILWAY);
        items.forComponents(PowerGridCatenary.JUMPER, PowerGridCatenary.MARKER_LIGHT, PowerGridCatenary.HEADLIGHT)
                .addStoryBoard("carriages", PowerScenes::carriages, RAILWAY);
        items.forComponents(PowerGridCatenary.PANTOGRAPH, PowerGridCatenary.DIAMOND_PANTOGRAPH, PowerGridCatenary.RAIL_CONTACT)
                .addStoryBoard("pantograph", TrainScenes::pantograph, RAILWAY);
    }

    /** A scene starts anew: nothing of the last one is left in what the track keeps by place. */
    @Override
    public void onPonderLevelRestore(net.createmod.ponder.api.level.PonderLevel level) {
        Kit.release();
    }

    @Override
    public void registerTags(PonderTagRegistrationHelper<ResourceLocation> helper) {
        PonderTagRegistrationHelper<ItemLike> items = helper.withKeyFunction(item -> BuiltInRegistries.ITEM.getKey(item.asItem()));
        helper.registerTag(RAILWAY)
                .addToIndex()
                .item(PowerGridCatenary.LINE_SIGNAL, true, false)
                .title("Railway Electrification and Signalling")
                .description("Overhead line, track, signals and the equipment that trains carry to obey them")
                .register();
        var all = items.addToTag(RAILWAY);
        for (ItemLike item : new ItemLike[]{PowerGridCatenary.RAILWAY_TRACK, PowerGridCatenary.POINT_MACHINE, PowerGridCatenary.ROUTE_INDICATOR,
                PowerGridCatenary.LINE_SIGNAL, PowerGridCatenary.FIXED_BALISE, PowerGridCatenary.SWITCHABLE_BALISE, PowerGridCatenary.LEU,
                PowerGridCatenary.SPEED_SIGN, PowerGridCatenary.DYNAMIC_SPEED_SIGN, PowerGridCatenary.LINKER, PowerGridCatenary.CABINET,
                PowerGridCatenary.CONTROL_DESK, PowerGridCatenary.CONCENTRATOR, PowerGridCatenary.CONTROL_CABLE, PowerGridCatenary.EVC, PowerGridCatenary.DMI,
                PowerGridCatenary.BALISE_ANTENNA, PowerGridCatenary.TRAIN_RADIO, PowerGridCatenary.TRACK_ANTENNA, PowerGridCatenary.COVERAGE_METER,
                PowerGridCatenary.CANTILEVER, PowerGridCatenary.DARK_CANTILEVER, PowerGridCatenary.CATENARY_WIRE, PowerGridCatenary.IRON_CATENARY_WIRE,
                PowerGridCatenary.CONTACT_WIRE, PowerGridCatenary.RAIL_BOND, PowerGridCatenary.PANTOGRAPH, PowerGridCatenary.DIAMOND_PANTOGRAPH,
                PowerGridCatenary.RAIL_CONTACT, PowerGridCatenary.RIGID_MOUNT, PowerGridCatenary.RIGID_CATENARY, PowerGridCatenary.THIRD_RAIL, PowerGridCatenary.SHOE,
                PowerGridCatenary.ROOF_TRANSFORMER, PowerGridCatenary.JUMPER, PowerGridCatenary.MARKER_LIGHT, PowerGridCatenary.HEADLIGHT})
            all.add(item);
        // And the ones that a builder of railways looks for among the trains of Create.
        var trains = items.addToTag(com.simibubi.create.infrastructure.ponder.AllCreatePonderTags.TRAIN_RELATED);
        for (ItemLike item : new ItemLike[]{PowerGridCatenary.RAILWAY_TRACK, PowerGridCatenary.POINT_MACHINE, PowerGridCatenary.LINE_SIGNAL,
                PowerGridCatenary.CABINET, PowerGridCatenary.PANTOGRAPH})
            trains.add(item);
    }
}
