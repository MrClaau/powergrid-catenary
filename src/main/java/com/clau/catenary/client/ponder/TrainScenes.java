package com.clau.catenary.client.ponder;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.interlocking.CabinetBlock;
import com.clau.catenary.interlocking.CabinetTopBlock;
import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import com.clau.catenary.signal.Aspect;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.element.ElementLink;
import net.createmod.ponder.api.element.WorldSectionElement;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.patryk3211.powergrid.collections.ModdedItems;

/** The scenes of what a train carries, and of what it needs beside the track: the equipment that obeys the signals, the radio, and the overhead line. */
final class TrainScenes {
    private TrainScenes() {
    }

    static void onboard(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("onboard", "Fitting a train to obey the signals");
        scene.configureBasePlate(0, 0, 9);
        scene.scaleSceneView(.75f);
        scene.setSceneOffsetY(-1.5f);
        // A little from the west: the display of the cab looks at its driver.
        Kit.turn(scene, 130);
        BlockPos dmi = util.grid().at(3, 4, 4), antenna = util.grid().at(4, 2, 4), evc = util.grid().at(5, 4, 4), radio = util.grid().at(7, 4, 4);
        Vec3 under = util.vector().of(4.5, 2.9, 4.5), display = util.vector().blockSurface(dmi, Direction.WEST);
        // The floor over the antenna comes last: until then it is seen from above.
        Selection lid = util.select().position(4, 3, 4);
        scene.showBasePlate();
        scene.idle(5);
        Kit.lay(scene, util, 0, 8, 4);
        scene.idle(5);
        scene.world().showSection(util.select().fromTo(1, 2, 4, 7, 3, 4).substract(util.select().position(antenna)).substract(lid), Direction.DOWN);
        scene.idle(20);

        scene.world().showSection(util.select().position(evc), Direction.DOWN);
        scene.idle(15);
        Kit.chapter(scene, util.vector().topOf(evc), "The EVC is the computer of the train. It keeps what the balises say and brakes if the driver does not");

        scene.world().showSection(util.select().position(antenna), Direction.DOWN);
        scene.idle(15);
        Kit.chapter(scene, under, "The Balise Antenna goes under the floor, at most 3.5 blocks above the rails");
        Kit.click(scene, under, Pointing.DOWN, PowerGridCatenary.LINKER, 25);
        scene.idle(30);
        Kit.click(scene, util.vector().topOf(evc), Pointing.DOWN, PowerGridCatenary.LINKER, 25);
        scene.overlay().showLine(PonderPalette.GREEN, under, util.vector().centerOf(evc), 110);
        scene.idle(15);
        Kit.say(scene, under, "Nothing here is wired: join each piece to the EVC with the Signal Linker");
        scene.world().showSection(lid, Direction.DOWN);
        scene.idle(15);

        scene.world().showSection(util.select().position(dmi), Direction.DOWN);
        scene.idle(12);
        scene.overlay().showLine(PonderPalette.GREEN, util.vector().centerOf(dmi), util.vector().centerOf(evc), 110);
        Kit.tell(scene, evc, TrainScenes::running);
        scene.idle(10);
        Kit.chapter(scene, display, "The DMI is the cab display: speed and speed allowed, the next signal and turnout, and the braking curve");

        scene.world().showSection(util.select().position(radio), Direction.DOWN);
        scene.idle(12);
        scene.overlay().showLine(PonderPalette.GREEN, util.vector().centerOf(radio), util.vector().centerOf(evc), 110);
        scene.idle(10);
        Kit.chapter(scene, util.vector().topOf(radio), "The Train Radio Antenna tells Track Radio Antennas within 128 blocks how fast the train is running");
        Kit.chapter(scene, util.vector().topOf(evc), "To brake, the EVC gives a redstone signal on every side: stand it beside the handbrake");
        scene.overlay().showControls(util.vector().topOf(evc), Pointing.DOWN, 60).rightClick();
        scene.idle(10);
        Kit.say(scene, util.vector().topOf(evc), "Hold right-click on it to isolate the signal protection or the speed control");
        scene.markAsFinished();
    }

    /** What an EVC tells its clients on a line with ETCS, at 72 km/h under a limit of 80 and with a green signal ahead. */
    private static void running(CompoundTag tag) {
        tag.putBoolean("Etcs", true);
        tag.putInt("Limit", 80);
        tag.putBoolean("LimitActs", true);
        tag.putDouble("Speed", 72);
        tag.putInt("Permitted", 80);
        tag.putInt("Line", 80);
        tag.putInt("Enforced", 80);
        CompoundTag shown = new CompoundTag();
        shown.putIntArray("I", new int[]{-1, 60, 2, 0});
        shown.putIntArray("D", new int[]{-1, 240, 120, 180});
        tag.put("Shown", shown);
    }

    static void radio(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("radio", "Seeing how fast trains run, by radio");
        scene.configureBasePlate(0, 0, 11);
        scene.scaleSceneView(.65f);
        scene.setSceneOffsetY(-1.5f);
        BlockPos foot = util.grid().at(5, 3, 7), cabinet = util.grid().at(2, 1, 8), source = util.grid().at(8, 1, 9), bogey = util.grid().at(1, 2, 4);
        Vec3 panels = util.vector().blockSurface(foot.above(), Direction.NORTH), post = util.vector().blockSurface(util.grid().at(5, 2, 7), Direction.NORTH);
        scene.showBasePlate();
        scene.idle(5);
        Kit.lay(scene, util, 0, 10, 4);
        scene.idle(10);
        scene.world().showSection(util.select().fromTo(5, 1, 7, 5, 2, 7), Direction.DOWN);
        scene.idle(10);
        scene.world().showSection(util.select().fromTo(4, 3, 7, 6, 4, 7), Direction.DOWN);
        scene.idle(20);
        Kit.chapter(scene, panels, "The Track Radio Antenna is a mast with a panel to each side: three blocks wide and two tall");
        Kit.say(scene, post, "Stand it on a post of girders, with its long side along the track");

        scene.world().showSection(util.select().position(source), Direction.DOWN);
        scene.world().showSection(util.select().fromTo(cabinet, cabinet.above()), Direction.DOWN);
        scene.idle(12);
        Kit.power(scene, source, foot);
        Kit.power(scene, source, cabinet);
        scene.idle(18);
        scene.world().modifyBlock(cabinet, state -> state.setValue(CabinetBlock.LIT, true), false);
        scene.world().modifyBlock(cabinet.above(), state -> state.setValue(CabinetTopBlock.LIT, true), false);
        Kit.powered(scene, foot, true);
        Kit.wire(scene, foot, 2, cabinet, 2, PowerGridCatenary.CONTROL_CABLE);
        scene.idle(18);
        Kit.chapter(scene, util.vector().centerOf(foot), "It works on 120 V, and Control Cable joins its yellow terminal to that of the Signal Manager, like a signal");

        ElementLink<WorldSectionElement> train = scene.world().showIndependentSection(util.select().fromTo(0, 2, 4, 2, 4, 4), Direction.DOWN);
        scene.idle(15);
        Kit.run(scene, train, 5, 100, bogey);
        scene.idle(20);
        scene.overlay().showLine(PonderPalette.GREEN, util.vector().of(3.5, 4.8, 4.5), panels, 150);
        Kit.chapter(scene, panels, "It hears the Train Radio Antenna of every train within 128 blocks, whichever way");
        Kit.say(scene, panels, "While it does, the plan shows the speed of that train, its limit and what its EVC is doing");
        Kit.run(scene, train, 7, 60, bogey);
        scene.idle(40);
        scene.world().hideIndependentSection(train, Direction.EAST);
        scene.idle(20);
        Kit.say(scene, panels, "One every 250 blocks covers a line; 128 apart they also talk to each other. Out of reach, the plan still shows the block");
        scene.overlay().showControls(util.vector().of(2.5, 2.5, 5.5), Pointing.DOWN, 150).withItem(new ItemStack(PowerGridCatenary.COVERAGE_METER.get()));
        scene.idle(10);
        Kit.chapter(scene, util.vector().of(2.5, 3, 5.5), "Carry a Coverage Meter to learn whether the radio reaches where you stand, and from which antenna");
        Kit.say(scene, panels, "Look at an antenna with it to see how that one is doing");
        scene.markAsFinished();
    }

    static void radioLink(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("radio_link", "Running far signals over the radio");
        scene.configureBasePlate(0, 0, 13);
        // Smaller and lower than the others: the two antennas stand at the back, and the far one would be under the title.
        scene.scaleSceneView(.52f);
        scene.setSceneOffsetY(-2.75f);
        BlockPos first = util.grid().at(1, 2, 6), second = util.grid().at(5, 2, 6), box = util.grid().at(4, 1, 8), near = util.grid().at(2, 3, 10),
                far = util.grid().at(10, 3, 10), cabinet = util.grid().at(10, 1, 7), source = util.grid().at(6, 1, 11);
        Vec3 lid = util.vector().topOf(box), set = util.vector().of(2.5, 3.85, 10.2), other = util.vector().of(10.5, 3.85, 10.2),
                door = util.vector().blockSurface(cabinet.above(), Direction.NORTH);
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
        scene.idle(10);

        scene.world().showSection(util.select().position(box), Direction.DOWN);
        scene.idle(15);
        Kit.chapter(scene, lid, "The Signal Concentrator: four terminals at each side and one on top, all joined");
        Kit.wire(scene, first, 4, box, 1, PowerGridCatenary.CONTROL_CABLE);
        scene.idle(12);
        Kit.wire(scene, second, 4, box, 5, PowerGridCatenary.CONTROL_CABLE);
        scene.idle(18);
        Kit.say(scene, lid, "Cable the yellow terminal of the signals nearby to its sides. It needs no power");

        scene.world().showSection(util.select().fromTo(2, 1, 10, 2, 2, 10), Direction.DOWN);
        scene.idle(8);
        scene.world().showSection(util.select().fromTo(1, 3, 10, 3, 4, 10), Direction.DOWN);
        scene.idle(15);
        Kit.power(scene, source, near);
        scene.idle(18);
        Kit.powered(scene, near, true);
        Kit.wire(scene, box, 0, near, 2, PowerGridCatenary.CONTROL_CABLE);
        scene.idle(18);
        Kit.chapter(scene, lid, "One cable goes on from its top: to a manager, another concentrator or a Track Radio Antenna");

        scene.world().showSection(util.select().fromTo(10, 1, 10, 10, 2, 10), Direction.DOWN);
        scene.world().showSection(util.select().fromTo(cabinet, cabinet.above()), Direction.DOWN);
        scene.idle(8);
        scene.world().showSection(util.select().fromTo(9, 3, 10, 11, 4, 10), Direction.DOWN);
        scene.idle(15);
        Kit.power(scene, source, far);
        Kit.power(scene, source, cabinet);
        scene.idle(18);
        Kit.powered(scene, far, true);
        scene.world().modifyBlock(cabinet, state -> state.setValue(CabinetBlock.LIT, true), false);
        scene.world().modifyBlock(cabinet.above(), state -> state.setValue(CabinetTopBlock.LIT, true), false);
        Kit.wire(scene, far, 2, cabinet, 2, PowerGridCatenary.CONTROL_CABLE);
        scene.idle(18);
        Kit.say(scene, door, "The Signal Manager stands far away, cabled to an antenna of its own");

        scene.overlay().showControls(set, Pointing.DOWN, 40).rightClick().withItem(new ItemStack(net.minecraft.world.item.Items.IRON_INGOT));
        scene.idle(10);
        Kit.tune(scene, near, net.minecraft.world.item.Items.IRON_INGOT, null);
        scene.idle(40);
        scene.overlay().showControls(set, Pointing.DOWN, 40).rightClick().withItem(new ItemStack(net.minecraft.world.item.Items.REDSTONE));
        scene.idle(10);
        Kit.tune(scene, near, net.minecraft.world.item.Items.IRON_INGOT, net.minecraft.world.item.Items.REDSTONE);
        scene.idle(30);
        Kit.tune(scene, far, net.minecraft.world.item.Items.IRON_INGOT, net.minecraft.world.item.Items.REDSTONE);
        Kit.chapter(scene, set, "Put the same two items in the two boxes of both antennas: their frequency, as on a Redstone Link");
        scene.overlay().showLine(PonderPalette.GREEN, util.vector().of(2.5, 5.2, 10.5), util.vector().of(10.5, 5.2, 10.5), 230);
        Kit.say(scene, util.vector().of(6.5, 5.2, 10.5), "Antennas on one frequency talk up to 128 blocks apart, and each passes it on to the next");
        scene.effects().indicateSuccess(cabinet.above());
        Kit.chapter(scene, door, "The manager now has those signals as if cabled to it, and its plan draws the whole zone");
        Kit.warn(scene, other, "Both antennas need power. With both boxes empty, an antenna talks to no other");
        scene.markAsFinished();
    }

    static void catenary(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("catenary", "Stringing the overhead line");
        scene.configureBasePlate(0, 0, 13);
        scene.scaleSceneView(.6f);
        scene.setSceneOffsetY(-1.5f);
        BlockPos near = util.grid().at(1, 5, 6), far = util.grid().at(11, 5, 6), source = util.grid().at(5, 1, 9), bond = util.grid().at(4, 1, 6);
        Vec3 wire = util.vector().of(6.5, 5.4, 4.5), side = util.vector().blockSurface(util.grid().at(1, 5, 7), Direction.NORTH);
        scene.showBasePlate();
        scene.idle(5);
        Kit.lay(scene, util, 0, 12, 4);
        scene.idle(10);
        scene.world().showSection(util.select().fromTo(1, 1, 7, 1, 6, 7), Direction.DOWN);
        scene.idle(6);
        scene.world().showSection(util.select().fromTo(11, 1, 7, 11, 6, 7), Direction.DOWN);
        scene.idle(20);
        Kit.chapter(scene, util.vector().blockSurface(util.grid().at(1, 3, 7), Direction.NORTH),
                "Stand posts beside the track, at most 3.5 blocks from it: one every 20 blocks or so, never more than 48 apart");

        Kit.click(scene, side, Pointing.RIGHT, PowerGridCatenary.CANTILEVER, 35);
        scene.idle(15);
        scene.world().showSection(util.select().position(near), Direction.SOUTH);
        scene.idle(8);
        scene.world().showSection(util.select().position(far), Direction.SOUTH);
        scene.idle(20);
        Kit.chapter(scene, util.vector().centerOf(near), "Click the side of the post that looks at the track with a Catenary Cantilever");
        Kit.say(scene, util.vector().centerOf(near), "It finds the track and sets its own reach and turn. Hold right-click on it to correct them");

        Kit.click(scene, util.vector().centerOf(near), Pointing.DOWN, PowerGridCatenary.CATENARY_WIRE, 25);
        scene.idle(30);
        Kit.click(scene, util.vector().centerOf(far), Pointing.DOWN, PowerGridCatenary.CATENARY_WIRE, 25);
        scene.idle(12);
        Kit.wire(scene, near, 0, far, 0, PowerGridCatenary.CATENARY_WIRE);
        scene.idle(25);
        Kit.chapter(scene, wire, "With Catenary Wire, click one cantilever and then the next");
        Kit.say(scene, wire, "It hangs the messenger wire, the droppers and the two contact wires that the pantograph rubs");
        Kit.say(scene, wire, "The arms pull the wire to one side and then the other: the zigzag that spreads the wear on the pantograph");

        scene.world().showSection(util.select().position(source), Direction.DOWN);
        scene.world().showSection(util.select().position(bond), Direction.DOWN);
        scene.idle(12);
        Kit.wire(scene, source, 0, near, 0, ModdedItems.WIRE.get());
        scene.idle(8);
        Kit.wire(scene, source, 1, bond, 0, ModdedItems.WIRE.get());
        scene.idle(20);
        Kit.chapter(scene, util.vector().topOf(source), "Feed it from a substation: positive to any cantilever, negative to a Rail Bond beside the track");
        Kit.say(scene, util.vector().topOf(bond), "The running rails are the way back");
        scene.markAsFinished();
    }

    static void pantograph(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("pantograph", "Collecting current with a Pantograph");
        scene.configureBasePlate(0, 0, 13);
        scene.scaleSceneView(.6f);
        scene.setSceneOffsetY(-1.5f);
        BlockPos near = util.grid().at(1, 5, 6), far = util.grid().at(11, 5, 6), pantograph = util.grid().at(6, 4, 4), motor = util.grid().at(5, 4, 4),
                contact = util.grid().at(6, 2, 4);
        Vec3 head = util.vector().of(6.5, 5.3, 4.5), base = util.vector().topOf(pantograph);
        scene.showBasePlate();
        scene.world().showSection(util.select().fromTo(0, 1, 4, 12, 1, 4), Direction.DOWN);
        scene.world().showSection(util.select().fromTo(1, 1, 7, 1, 6, 7), Direction.DOWN);
        scene.world().showSection(util.select().fromTo(11, 1, 7, 11, 6, 7), Direction.DOWN);
        scene.world().showSection(util.select().position(near), Direction.DOWN);
        scene.world().showSection(util.select().position(far), Direction.DOWN);
        scene.idle(15);
        Kit.wire(scene, near, 0, far, 0, PowerGridCatenary.CATENARY_WIRE);
        scene.idle(20);
        scene.world().showSection(util.select().fromTo(4, 2, 4, 8, 3, 4).substract(util.select().position(contact)), Direction.DOWN);
        scene.idle(15);
        scene.world().showSection(util.select().position(pantograph), Direction.DOWN);
        scene.idle(20);
        Kit.chapter(scene, base, "The Pantograph goes on the roof, looking the way the train runs");
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.RED, pantograph, new net.minecraft.world.phys.AABB(7, 4, 4, 9, 5, 5), 80);
        Kit.say(scene, util.vector().of(8, 4.5, 4.5), "Its elbow folds forwards: leave the two blocks ahead of it clear");
        Kit.tell(scene, pantograph, tag -> tag.putBoolean("Raised", true));
        scene.idle(50);
        Kit.chapter(scene, head, "On an assembled train it rises by itself until it meets the contact wire, 0.75 to 3.75 blocks above its base");

        scene.world().showSection(util.select().position(motor), Direction.DOWN);
        scene.world().showSection(util.select().position(contact), Direction.SOUTH);
        scene.idle(15);
        Kit.wire(scene, pantograph, 0, motor, 0, ModdedItems.WIRE.get());
        scene.idle(8);
        Kit.wire(scene, motor, 1, contact, 0, ModdedItems.WIRE.get());
        scene.idle(20);
        Kit.chapter(scene, util.vector().blockSurface(contact, Direction.NORTH), "Wire it to the motor, and the motor to a Rail Return Contact under the train");
        Kit.say(scene, head, "The current comes down from the wire and goes back through the rails");

        scene.overlay().showControls(base, Pointing.DOWN, 40).rightClick();
        scene.idle(10);
        Kit.tell(scene, pantograph, tag -> tag.putBoolean("Raised", false));
        scene.idle(50);
        Kit.tell(scene, pantograph, tag -> tag.putBoolean("Raised", true));
        scene.idle(20);
        Kit.chapter(scene, base, "Right-click with an empty hand lowers or raises it, and a redstone signal keeps it down");
        Kit.say(scene, base, "Hold right-click to choose what the signal does");
        scene.markAsFinished();
    }
}
