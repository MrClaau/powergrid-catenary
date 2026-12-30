package com.clau.catenary.track;

import com.clau.catenary.PowerGridCatenary;
import com.simibubi.create.content.trains.track.TrackMaterial;
import com.simibubi.create.content.trains.track.TrackMaterialFactory;
import net.minecraft.resources.ResourceLocation;

/**
 * The track of this mod. To Create it is one more kind of its own track, as the wooden ones of Steam 'n' Rails are: the
 * same block class, the same block entity and the same graph, so trains, stations, signals and everything that asks
 * "is this a track" treat it as theirs, and it joins the track of Create end to end. Only how it looks is ours: rails
 * with a foot, a web and a head, and sleepers that are whole boxes, so that they can take the face of another block.
 */
public final class Railway {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(PowerGridCatenary.ID, "railway");
    /** What a sleeper looks like while nobody has chosen a block for it. */
    public static final ResourceLocation SLEEPER = ResourceLocation.fromNamespaceAndPath(PowerGridCatenary.ID, "block/track/railway_sleeper");

    /**
     * Made when the mod is, before anything is registered: Create lists the blocks of every kind of track when it
     * registers the block entity they share. The models of its curves are looked for where Create expects them, in
     * block/track/railway/, and only on a client.
     */
    public static final TrackMaterial TRACK = TrackMaterialFactory.make(ID)
            .lang("Railway")
            .block(() -> () -> PowerGridCatenary.RAILWAY_TRACK.get())
            .particle(SLEEPER)
            .noRecipeGen()
            .trackType(TrackMaterial.TrackType.STANDARD)
            .standardModels()
            .build();

    /**
     * How far apart the two ends of a stretch laid in one go may be, in blocks: Create allows 32 unless it is set
     * otherwise, and never more than this.
     */
    public static final int REACH = 128;

    private Railway() {
    }

    /** Whether it is a piece of our track where two tracks cross on the level. */
    public static boolean crossing(net.minecraft.world.level.block.state.BlockState state) {
        return state != null && state.getBlock() instanceof RailwayTrackBlock && state.hasProperty(com.simibubi.create.content.trains.track.TrackBlock.SHAPE)
                && state.getValue(com.simibubi.create.content.trains.track.TrackBlock.SHAPE).getAxes().size() == 2;
    }

    /** Whether this is our track in the hand. */
    public static boolean is(net.minecraft.world.item.ItemStack stack) {
        return stack != null && stack.getItem() instanceof net.minecraft.world.item.BlockItem item && item.getBlock() instanceof RailwayTrackBlock;
    }

    /** Only to have the class loaded, and with it the kind of track made. */
    public static void init() {
    }
}
