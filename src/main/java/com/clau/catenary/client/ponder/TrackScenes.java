package com.clau.catenary.client.ponder;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.interlocking.Route;
import com.clau.catenary.interlocking.RouteIndicatorBlock;
import com.simibubi.create.content.trains.track.TrackBlockEntity;
import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.element.ElementLink;
import net.createmod.ponder.api.element.WorldSectionElement;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** The scenes of the track of this mod and of its turnouts. Both are played on the turnout that the tests laid. */
final class TrackScenes {
    /** The trunk runs east along this z; the branch leaves it at the fork and ends four blocks to the north. */
    private static final int TRUNK = 7;

    private TrackScenes() {
    }

    static void railwayTrack(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("railway_track", "Laying Railway Track");
        scene.configureBasePlate(0, 0, 15);
        scene.scaleSceneView(.6f);
        BlockPos fork = util.grid().at(2, 1, TRUNK), far = util.grid().at(14, 1, 3);
        Vec3 trunk = util.vector().of(7.5, 1.3, TRUNK + .5), curve = util.vector().of(8.5, 1.3, 5.5);
        // The curve is kept by the pieces at its two ends: without it until it is laid.
        Selection ends = util.select().position(fork).add(util.select().position(far));
        scene.world().modifyBlockEntityNBT(ends, TrackBlockEntity.class, tag -> tag.remove("Connections"), true);
        scene.showBasePlate();
        scene.idle(5);
        Kit.lay(scene, util, 0, 11, TRUNK);
        scene.idle(10);
        Kit.chapter(scene, trunk, "Railway Track is Create's track with another look: rails shaped like real ones, and sleepers you can dress");

        Kit.lay(scene, util, 12, 14, TRUNK);
        scene.idle(10);
        Kit.say(scene, util.vector().of(12, 1.3, TRUNK + .5),
                "To Create it is one more of its tracks: everything works on it, and it joins Create's own track end to end");

        // A curve from click to click.
        Kit.click(scene, util.vector().of(2.5, 1.3, TRUNK + .5), Pointing.DOWN, PowerGridCatenary.RAILWAY_TRACK, 30);
        scene.idle(20);
        scene.world().showSection(util.select().position(far), Direction.DOWN);
        scene.idle(10);
        Kit.click(scene, util.vector().of(14.5, 1.3, 3.5), Pointing.DOWN, PowerGridCatenary.RAILWAY_TRACK, 30);
        scene.idle(15);
        scene.world().restoreBlocks(ends);
        scene.idle(20);
        Kit.chapter(scene, curve, "Curves and slopes go from click to click, and use all the room between the two: up to 128 blocks");
        Kit.say(scene, curve, "Hold Sprint while placing for the tight curves of Create");

        // Sleepers dressed with a block.
        List<BlockPos> dressed = new ArrayList<>();
        for (int x = 4; x <= 11; x++)
            dressed.add(util.grid().at(x, 1, TRUNK));
        Kit.click(scene, trunk, Pointing.DOWN, Blocks.SPRUCE_PLANKS, 40);
        scene.idle(12);
        Kit.sleepers(scene, dressed, Blocks.SPRUCE_PLANKS.defaultBlockState());
        scene.idle(10);
        Kit.chapter(scene, trunk, "Right-click the laid track with any full block and its sleepers take that look");
        Kit.say(scene, trunk, "Click again to carry the look along the line. An Axe gives the sleepers back their own");
        Kit.say(scene, util.vector().of(3.5, 1.3, TRUNK + .5), "Where it forks, a Switch Machine turns the two tracks into a real turnout");
        scene.markAsFinished();
    }

    static void pointMachine(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("point_machine", "Throwing a turnout with a Switch Machine");
        scene.configureBasePlate(0, 0, 15);
        scene.scaleSceneView(.6f);
        // From the south west: the fork is at the left, the machine in front of the track, and the trains run to the right.
        // So the words have the width of the screen to the right of what they are about.
        Kit.turn(scene, 35);
        BlockPos machine = util.grid().at(1, 1, 9), lever = util.grid().at(1, 1, 10), source = util.grid().at(5, 1, 11),
                indicator = util.grid().at(3, 3, 9), bogey = util.grid().at(1, 2, TRUNK);
        Vec3 blades = util.vector().of(4.5, 1.3, TRUNK + .3), frog = util.vector().of(8.5, 1.3, TRUNK - .2),
                screen = util.vector().blockSurface(indicator, Direction.WEST);
        scene.showBasePlate();
        scene.idle(5);
        Kit.lay(scene, util, 0, 14, TRUNK);
        scene.world().showSection(util.select().position(14, 1, 3), Direction.DOWN);
        scene.idle(15);
        Kit.chapter(scene, util.vector().of(3, 1.3, TRUNK + .5),
                "Where a track forks, something has to say which way the trains go. Left alone, both ways are open");

        // Where it goes.
        Kit.click(scene, util.vector().of(1.5, 1.3, TRUNK + .5), Pointing.DOWN, PowerGridCatenary.POINT_MACHINE, 40);
        scene.idle(6);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, machine, new AABB(1, 1, TRUNK, 2, 1.25, TRUNK + 1), 60);
        scene.idle(30);
        scene.world().showSection(util.select().position(machine), Direction.DOWN);
        Kit.machine(scene, machine, false, false);
        scene.idle(20);
        Kit.chapter(scene, util.vector().topOf(machine),
                "Click the track with a Switch Machine before the fork, then place it beside the track");
        Kit.say(scene, util.vector().of(2.5, 1.3, TRUNK + .5), "It finds the fork by itself, up to 48 blocks ahead");
        Kit.chapter(scene, blades, "On Railway Track it draws a real turnout: two blades joined by stretcher bars, which move with it");
        Kit.say(scene, frog, "And the frog where the inner rails cross, the check rails and the long sleepers");

        // Its supply, and what throws it.
        scene.world().showSection(util.select().position(source), Direction.DOWN);
        scene.idle(10);
        Kit.power(scene, source, machine);
        scene.idle(18);
        Kit.machine(scene, machine, false, true);
        scene.world().showSection(util.select().position(lever), Direction.DOWN);
        scene.idle(15);
        Kit.chapter(scene, util.vector().topOf(machine),
                "It works on 120 V. Redstone, a Wrench, a Control Cable or a Signal Manager throws it");
        scene.world().toggleRedstonePower(util.select().position(lever));
        scene.effects().indicateRedstone(lever);
        Kit.machine(scene, machine, true, true);
        scene.idle(45);
        Kit.say(scene, blades, "It takes a second and a half, and closes the other way to every train, driven by hand or on a schedule");

        // The indicator that drivers see.
        scene.world().showSection(util.select().fromTo(4, 1, 9, 4, 3, 9), Direction.DOWN);
        scene.idle(8);
        scene.world().showSection(util.select().position(indicator), Direction.EAST);
        scene.idle(12);
        Kit.power(scene, source, indicator);
        scene.idle(18);
        Kit.click(scene, util.vector().topOf(machine), Pointing.DOWN, PowerGridCatenary.LINKER, 25);
        scene.idle(30);
        Kit.click(scene, screen, Pointing.RIGHT, PowerGridCatenary.LINKER, 25);
        scene.idle(15);
        scene.world().modifyBlock(indicator, state -> state.setValue(RouteIndicatorBlock.ROUTE, Route.LEFT), false);
        scene.idle(15);
        Kit.chapter(scene, screen, "Link a Route Indicator to it with the Signal Linker, and it shows drivers which way the points lie");

        // It does not move under a train.
        scene.world().toggleRedstonePower(util.select().position(lever));
        scene.world().modifyBlock(indicator, state -> state.setValue(RouteIndicatorBlock.ROUTE, Route.OFF), false);
        Kit.machine(scene, machine, false, true);
        scene.idle(32);
        scene.world().modifyBlock(indicator, state -> state.setValue(RouteIndicatorBlock.ROUTE, Route.STRAIGHT), false);
        scene.idle(10);
        ElementLink<WorldSectionElement> train = scene.world().showIndependentSection(util.select().fromTo(0, 2, TRUNK, 2, 3, TRUNK), Direction.DOWN);
        scene.idle(15);
        Kit.run(scene, train, 4, 40, bogey);
        scene.idle(42);
        scene.world().toggleRedstonePower(util.select().position(lever));
        scene.effects().indicateRedstone(lever);
        scene.idle(10);
        Kit.warn(scene, blades, "It is interlocked: it will not move with a train within 4 blocks of the points, or with a route set over them");
        Kit.run(scene, train, 9, 60, bogey);
        scene.idle(48);
        scene.world().hideIndependentSection(train, Direction.EAST);
        scene.idle(15);
        scene.world().modifyBlock(indicator, state -> state.setValue(RouteIndicatorBlock.ROUTE, Route.OFF), false);
        Kit.machine(scene, machine, true, true);
        scene.idle(32);
        scene.world().modifyBlock(indicator, state -> state.setValue(RouteIndicatorBlock.ROUTE, Route.LEFT), false);
        scene.idle(30);
        scene.markAsFinished();
    }
}
