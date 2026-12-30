package com.clau.catenary.client.ponder;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.interlocking.CabinetBlock;
import com.clau.catenary.interlocking.CabinetTopBlock;
import com.clau.catenary.signal.Aspect;
import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.element.ElementLink;
import net.createmod.ponder.api.element.WorldSectionElement;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The scenes of the signals beside the track. In all of them the trains run east and the signals look west, and the
 * scene is seen from the west, as a driver comes to them.
 */
final class SignalScenes {
    private SignalScenes() {
    }

    static void lineSignal(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("line_signal", "Protecting the track with Light Signals");
        scene.configureBasePlate(0, 0, 11);
        scene.scaleSceneView(.7f);
        Kit.fromTheWest(scene);
        BlockPos first = util.grid().at(3, 2, 7), second = util.grid().at(8, 2, 7), source = util.grid().at(6, 1, 9), lever = util.grid().at(8, 2, 8),
                bogey = util.grid().at(1, 2, 5);
        Vec3 lamps = util.vector().blockSurface(first.above(), Direction.WEST);
        scene.showBasePlate();
        scene.idle(5);
        Kit.lay(scene, util, 0, 10, 5);
        scene.idle(10);

        // Where it goes: a click on the track, a girder for a post, and the signal on it.
        Kit.click(scene, util.vector().of(3.5, 1.3, 5.5), Pointing.DOWN, PowerGridCatenary.LINE_SIGNAL, 40);
        scene.idle(6);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, first, new AABB(3, 1, 5, 4, 1.25, 6), 60);
        scene.idle(30);
        scene.world().showSection(util.select().fromTo(4, 1, 7, 4, 3, 7), Direction.DOWN);
        scene.idle(10);
        scene.world().showSection(util.select().fromTo(first, first.above()), Direction.EAST);
        scene.idle(15);
        Kit.chapter(scene, lamps, "Light Signals are placed like Create's Train Signals: click the track with one, then the spot beside it");
        Kit.say(scene, util.vector().blockSurface(util.grid().at(4, 1, 7), Direction.WEST),
                "It has no post of its own. Stand a Metal Girder behind it and its two brackets grip it, at any height");

        // Its supply.
        scene.world().showSection(util.select().position(source), Direction.DOWN);
        scene.idle(10);
        Kit.power(scene, source, first);
        scene.idle(18);
        Kit.aspect(scene, first, Aspect.CLEAR);
        Kit.chapter(scene, lamps, "It works on 120 V between its red and blue terminals. Without power it is dark, and a dark signal means stop");

        // A train goes past it.
        ElementLink<WorldSectionElement> train = scene.world().showIndependentSection(util.select().fromTo(0, 2, 5, 2, 3, 5), Direction.DOWN);
        scene.idle(15);
        Kit.run(scene, train, 5, 50, bogey);
        scene.idle(12);
        Kit.aspect(scene, first, Aspect.STOP);
        scene.idle(38);
        Kit.warn(scene, lamps, "It shows red while a train is in the block beyond it, and holds the next train there");
        Kit.run(scene, train, 7, 50, bogey);
        scene.idle(30);
        scene.world().hideIndependentSection(train, Direction.EAST);
        scene.idle(20);
        Kit.aspect(scene, first, Aspect.CLEAR);
        scene.idle(20);

        // The next signal, and what the first one learns from it.
        scene.world().showSection(util.select().fromTo(9, 1, 7, 9, 3, 7), Direction.DOWN);
        scene.idle(5);
        scene.world().showSection(util.select().fromTo(second, second.above()), Direction.EAST);
        scene.idle(10);
        Kit.power(scene, source, second);
        scene.idle(18);
        Kit.aspect(scene, second, Aspect.CLEAR);
        scene.idle(20);
        scene.world().showSection(util.select().fromTo(8, 1, 8, 8, 2, 8), Direction.NORTH);
        scene.idle(20);
        scene.world().toggleRedstonePower(util.select().position(lever));
        scene.effects().indicateRedstone(lever);
        Kit.aspect(scene, second, Aspect.STOP);
        scene.idle(10);
        Kit.warn(scene, util.vector().blockSurface(second.above(), Direction.WEST), "A redstone signal holds it at red, to keep a train waiting");
        Kit.wire(scene, second, 3, first, 2, PowerGridCatenary.CONTROL_CABLE);
        scene.idle(18);
        Kit.aspect(scene, first, Aspect.CAUTION);
        scene.idle(10);
        Kit.chapter(scene, lamps,
                "Join its green terminal to the grey one of the signal ahead with Control Cable: it shows yellow while that one is red");
        scene.world().toggleRedstonePower(util.select().position(lever));
        Kit.aspect(scene, second, Aspect.CLEAR);
        scene.idle(6);
        Kit.aspect(scene, first, Aspect.CLEAR);
        scene.idle(30);
        scene.markAsFinished();
    }

    static void balises(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("balises", "Telling trains what the signals show with Balises");
        scene.configureBasePlate(0, 0, 11);
        scene.scaleSceneView(.7f);
        Kit.fromTheWest(scene);
        BlockPos fixed = util.grid().at(2, 1, 7), switchable = util.grid().at(5, 1, 7), leu = util.grid().at(5, 1, 8),
                signal = util.grid().at(8, 2, 7), source = util.grid().at(7, 1, 9), bogey = util.grid().at(1, 2, 5);
        Vec3 boxes = util.vector().of(2.5, 1.3, 5.5);
        scene.showBasePlate();
        scene.idle(5);
        Kit.lay(scene, util, 0, 10, 5);
        scene.idle(10);

        Kit.click(scene, boxes, Pointing.DOWN, PowerGridCatenary.FIXED_BALISE, 40);
        scene.idle(6);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, fixed, new AABB(2, 1, 5, 3, 1.25, 6), 60);
        scene.idle(30);
        scene.world().showSection(util.select().position(fixed), Direction.DOWN);
        scene.idle(15);
        Kit.chapter(scene, boxes, "Balises are placed like signals: click the track, then beside it. Two yellow boxes appear on the sleepers");
        Kit.say(scene, boxes, "A train knows which way it runs by the box it passes first");
        Kit.say(scene, util.vector().topOf(fixed),
                "A Fixed Balise always says the same: a speed limit, or where ETCS begins or ends. Set it with a Wrench");

        // The signal, and the balise that repeats it.
        scene.world().showSection(util.select().fromTo(9, 1, 7, 9, 3, 7), Direction.DOWN);
        scene.idle(5);
        scene.world().showSection(util.select().fromTo(signal, signal.above()), Direction.EAST);
        scene.world().showSection(util.select().position(source), Direction.DOWN);
        scene.idle(10);
        Kit.power(scene, source, signal);
        scene.idle(18);
        Kit.aspect(scene, signal, Aspect.CLEAR);
        scene.world().showSection(util.select().position(switchable), Direction.DOWN);
        scene.idle(8);
        scene.world().showSection(util.select().position(leu), Direction.DOWN);
        scene.idle(10);
        Kit.power(scene, source, leu);
        Kit.powered(scene, leu, true);
        scene.idle(15);
        Kit.chapter(scene, util.vector().topOf(leu), "A Switchable Balise says what a LEU sends it, and the LEU reads a Light Signal");
        Kit.wire(scene, signal, 3, leu, 2, PowerGridCatenary.CONTROL_CABLE);
        scene.idle(10);
        Kit.wire(scene, leu, 2, switchable, 0, PowerGridCatenary.CONTROL_CABLE);
        scene.idle(18);
        Kit.say(scene, util.vector().topOf(leu), "Control Cable goes from the grey terminal of the signal to the LEU, and from the LEU to the balise");
        Kit.say(scene, util.vector().topOf(switchable), "With no cable, or with the LEU out of power, it says stop: the safe side, as a real one does");

        // A train that reads them.
        Kit.aspect(scene, signal, Aspect.STOP);
        scene.idle(10);
        ElementLink<WorldSectionElement> train = scene.world().showIndependentSection(util.select().fromTo(0, 2, 5, 2, 4, 5), Direction.DOWN);
        scene.idle(15);
        Kit.run(scene, train, 2.5, 30, bogey);
        scene.idle(30);
        scene.effects().indicateSuccess(switchable);
        Kit.run(scene, train, 1.5, 40, bogey);
        scene.idle(45);
        Kit.chapter(scene, util.vector().of(5.5, 4.5, 5.5),
                "A train with a Balise Antenna and an EVC reads each balise it runs over, and brakes for the red signal by itself");
        Kit.aspect(scene, signal, Aspect.CLEAR);
        scene.idle(15);
        Kit.run(scene, train, 8, 50, bogey);
        scene.idle(35);
        scene.world().hideIndependentSection(train, Direction.EAST);
        scene.idle(25);
        scene.markAsFinished();
    }

    static void speedSigns(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("speed_signs", "Speed Signs that trains can read");
        scene.configureBasePlate(0, 0, 11);
        scene.scaleSceneView(.7f);
        Kit.fromTheWest(scene);
        BlockPos sign = util.grid().at(2, 3, 7), balise = util.grid().at(2, 1, 7), dynamic = util.grid().at(6, 3, 7), second = util.grid().at(6, 1, 7),
                signal = util.grid().at(9, 2, 7), source = util.grid().at(8, 1, 9);
        Vec3 face = util.vector().blockSurface(sign, Direction.WEST), screen = util.vector().blockSurface(dynamic, Direction.WEST);
        scene.showBasePlate();
        scene.idle(5);
        Kit.lay(scene, util, 0, 10, 5);
        scene.idle(10);

        scene.world().showSection(util.select().fromTo(3, 1, 7, 3, 3, 7), Direction.DOWN);
        scene.idle(8);
        scene.world().showSection(util.select().position(sign), Direction.EAST);
        scene.idle(15);
        Kit.chapter(scene, face, "Speed Signs hang from a girder, as signals do. By themselves they only tell the driver, not the train");
        scene.world().showSection(util.select().position(balise), Direction.DOWN);
        scene.idle(15);
        Kit.click(scene, util.vector().topOf(balise), Pointing.DOWN, PowerGridCatenary.LINKER, 25);
        scene.idle(30);
        Kit.click(scene, face, Pointing.RIGHT, PowerGridCatenary.LINKER, 25);
        scene.idle(10);
        scene.overlay().showLine(PonderPalette.GREEN, util.vector().centerOf(balise), util.vector().centerOf(sign), 180);
        scene.idle(15);
        Kit.chapter(scene, util.vector().topOf(balise),
                "Put a Fixed Balise on the track and link the two with the Signal Linker: click the balise, then the sign");
        Kit.say(scene, util.vector().topOf(balise), "Now the balise gives every train the speed of the sign");
        Kit.say(scene, face, "A Wrench sets the number on the sign, and whether its balise only informs or acts");
        Kit.say(scene, face, "Inform shows it on the cab display. Act has the EVC make the train keep to it");

        // The sign that changes.
        scene.world().showSection(util.select().fromTo(7, 1, 7, 7, 3, 7), Direction.DOWN);
        scene.idle(8);
        scene.world().showSection(util.select().position(dynamic), Direction.EAST);
        scene.world().showSection(util.select().position(second), Direction.DOWN);
        scene.world().showSection(util.select().position(source), Direction.DOWN);
        scene.idle(10);
        Kit.power(scene, source, dynamic);
        scene.idle(18);
        Kit.powered(scene, dynamic, true);
        scene.idle(10);
        Kit.chapter(scene, screen, "The Dynamic Speed Sign is a screen that works on 120 V and keeps two speeds: the usual one, and a reduced one");
        scene.world().showSection(util.select().fromTo(10, 1, 7, 10, 3, 7), Direction.DOWN);
        scene.idle(5);
        scene.world().showSection(util.select().fromTo(signal, signal.above()), Direction.EAST);
        scene.idle(10);
        Kit.power(scene, source, signal);
        scene.idle(18);
        Kit.aspect(scene, signal, Aspect.CLEAR);
        scene.idle(10);
        scene.overlay().showLine(PonderPalette.GREEN, util.vector().centerOf(dynamic), util.vector().centerOf(signal.above()), 60);
        scene.idle(30);
        Kit.aspect(scene, signal, Aspect.STOP);
        Kit.tell(scene, dynamic, tag -> tag.putBoolean("Reduced", true));
        scene.idle(15);
        Kit.chapter(scene, screen,
                "Linked to signals and Switch Machines, it shows the reduced speed while a signal is red or a turnout lies reversed");
        Kit.aspect(scene, signal, Aspect.CLEAR);
        Kit.tell(scene, dynamic, tag -> tag.putBoolean("Reduced", false));
        scene.idle(30);
        scene.markAsFinished();
    }

    static void signalManager(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("signal_manager", "Running a section from the Signal Manager");
        scene.configureBasePlate(0, 0, 13);
        scene.scaleSceneView(.65f);
        Kit.fromTheWest(scene);
        BlockPos first = util.grid().at(2, 2, 6), second = util.grid().at(9, 2, 6), cabinet = util.grid().at(6, 1, 9), desk = util.grid().at(6, 1, 11),
                source = util.grid().at(3, 1, 10), bogey = util.grid().at(1, 2, 4);
        Vec3 door = util.vector().blockSurface(cabinet.above(), Direction.WEST), console = util.vector().topOf(desk);
        scene.showBasePlate();
        scene.idle(5);
        Kit.lay(scene, util, 0, 12, 4);
        scene.idle(5);
        for (BlockPos signal : new BlockPos[]{first, second}) {
            scene.world().showSection(util.select().fromTo(signal.getX() + 1, 1, 6, signal.getX() + 1, 3, 6), Direction.DOWN);
            scene.world().showSection(util.select().fromTo(signal, signal.above()), Direction.EAST);
            scene.idle(5);
        }
        scene.world().showSection(util.select().position(source), Direction.DOWN);
        scene.idle(10);
        Kit.power(scene, source, first);
        Kit.power(scene, source, second);
        scene.idle(18);
        Kit.aspect(scene, first, Aspect.CLEAR);
        Kit.aspect(scene, second, Aspect.CLEAR);
        scene.idle(15);

        scene.world().showSection(util.select().fromTo(cabinet, cabinet.above()), Direction.DOWN);
        scene.idle(12);
        Kit.power(scene, source, cabinet);
        scene.idle(18);
        scene.world().modifyBlock(cabinet, state -> state.setValue(CabinetBlock.LIT, true), false);
        scene.world().modifyBlock(cabinet.above(), state -> state.setValue(CabinetTopBlock.LIT, true), false);
        Kit.powered(scene, cabinet, true);
        scene.idle(10);
        Kit.chapter(scene, door, "The Signal Manager is the interlocking of a section of line: a cabinet two blocks tall that works on 120 V");
        Kit.wire(scene, first, 4, cabinet, 2, PowerGridCatenary.CONTROL_CABLE);
        scene.idle(12);
        Kit.wire(scene, second, 4, cabinet, 2, PowerGridCatenary.CONTROL_CABLE);
        scene.idle(18);
        Kit.chapter(scene, door, "Join the yellow terminal of each signal of the section to its yellow terminal, with Control Cable");
        Kit.say(scene, door, "The cable may go on from signal to signal, 64 blocks a span. One manager takes 24 signals");
        Kit.say(scene, util.vector().of(6, 1.3, 4.5), "Switch Machines need no cable: it finds those between its signals. Nothing to link, no channel to choose");
        scene.overlay().showControls(door, Pointing.RIGHT, 50).rightClick();
        scene.idle(10);
        Kit.chapter(scene, door, "Right-click it for the plan of its section. Click a signal, then where the train is to go");
        Kit.say(scene, door, "It throws the points, locks them, and opens the signal only if the way is clear");

        scene.world().showSection(util.select().position(desk), Direction.DOWN);
        scene.idle(12);
        Kit.power(scene, source, desk);
        scene.idle(18);
        Kit.powered(scene, desk, true);
        Kit.chapter(scene, console, "The Control Desk shows that plan live on its screen");
        Kit.wire(scene, desk, 2, cabinet, 3, PowerGridCatenary.CONTROL_CABLE);
        scene.idle(18);
        Kit.say(scene, console, "Join its grey terminal to the grey terminal of each manager: it shows and works the whole line");

        // A train through the section.
        ElementLink<WorldSectionElement> train = scene.world().showIndependentSection(util.select().fromTo(0, 2, 4, 2, 3, 4), Direction.DOWN);
        scene.idle(15);
        Kit.run(scene, train, 13, 130, bogey);
        scene.idle(8);
        Kit.aspect(scene, first, Aspect.STOP);
        scene.idle(62);
        Kit.aspect(scene, second, Aspect.STOP);
        scene.overlay().showText(100)
                .text("On the plan each train sits in the block it occupies. A signal opens by itself, or waits for you to give the way")
                .pointAt(console).placeNearTarget();
        scene.idle(10);
        Kit.aspect(scene, first, Aspect.CAUTION);
        scene.idle(35);
        scene.world().hideIndependentSection(train, Direction.EAST);
        scene.idle(20);
        Kit.aspect(scene, second, Aspect.CLEAR);
        Kit.aspect(scene, first, Aspect.CLEAR);
        scene.idle(50);
        scene.markAsFinished();
    }
}
