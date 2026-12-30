package com.clau.catenary.client.ponder;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.light.LightBulb;
import com.clau.catenary.light.TrainLightBlock;
import com.clau.catenary.transformer.RoofTransformerBlock;
import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.patryk3211.powergrid.collections.ModdedItems;

/** The scenes of the other ways to feed a train, and of what carries the current along it: third rail, rigid catenary, transformer, jumpers and lights. */
final class PowerScenes {
    private PowerScenes() {
    }

    static void thirdRail(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("third_rail", "Feeding trains from a Third Rail");
        scene.configureBasePlate(0, 0, 11);
        scene.scaleSceneView(.7f);
        BlockPos first = util.grid().at(1, 1, 3), last = util.grid().at(9, 1, 3), source = util.grid().at(5, 1, 1), shoe = util.grid().at(5, 2, 4),
                motor = util.grid().at(5, 4, 5), contact = util.grid().at(5, 2, 5);
        // The top of the rail, as the game lays it beside a track whose middle is at z 5.5.
        Vec3 start = util.vector().of(1.5, 1.45, 3.85), end = util.vector().of(9.5, 1.45, 3.85), rail = util.vector().of(7.5, 1.5, 3.85);
        scene.showBasePlate();
        scene.idle(5);
        Kit.lay(scene, util, 0, 10, 5);
        scene.idle(10);

        Kit.click(scene, start, Pointing.DOWN, PowerGridCatenary.THIRD_RAIL, 25);
        scene.idle(30);
        Kit.click(scene, end, Pointing.DOWN, PowerGridCatenary.THIRD_RAIL, 25);
        scene.idle(12);
        scene.world().showSection(util.select().position(first), Direction.DOWN);
        scene.world().showSection(util.select().position(last), Direction.DOWN);
        scene.idle(6);
        Kit.thirdRail(scene, first, last, start, end);
        scene.idle(25);
        Kit.chapter(scene, rail, "With Third Rail in hand, click the ground beside the track where it begins, and again where it ends");
        Kit.say(scene, rail, "It follows the track by itself through bends, slopes and turnouts, up to 128 blocks at a time");
        Kit.say(scene, util.vector().topOf(last), "A post goes up every 20 blocks. To go on with a line, begin at its last post");

        scene.world().showSection(util.select().position(source), Direction.DOWN);
        scene.idle(10);
        Kit.wire(scene, source, 0, first, 0, ModdedItems.WIRE.get());
        scene.idle(20);
        Kit.chapter(scene, util.vector().topOf(source), "Wire the positive of the substation to any post. The running rails are the way back, as under a catenary");

        scene.world().showSection(util.select().fromTo(3, 2, 4, 7, 4, 6), Direction.DOWN);
        scene.idle(20);
        Kit.chapter(scene, util.vector().blockSurface(shoe, Direction.NORTH), "The Third Rail Shoe goes low on the side of the train, by its bogies, looking outwards");
        Kit.tell(scene, shoe, tag -> tag.putBoolean("Raised", true));
        scene.idle(30);
        Kit.say(scene, util.vector().of(5.5, 1.6, 3.85), "Its arm reaches out to the rail, and a spring presses the shoe down on it");
        Kit.wire(scene, shoe, 0, motor, 0, ModdedItems.WIRE.get());
        scene.idle(8);
        Kit.wire(scene, motor, 1, contact, 0, ModdedItems.WIRE.get());
        scene.idle(20);
        Kit.chapter(scene, util.vector().topOf(motor), "Wire it as you would a pantograph: to the motor, and the motor to a Rail Return Contact");
        Kit.say(scene, util.vector().blockSurface(shoe, Direction.NORTH), "Fit one on each side: where a turnout cuts the rail on one side, the other shoe still has it");
        Kit.warn(scene, rail, "Mind your feet: the rail is bare. If the substation is earthed, stepping on it gives a shock");
        scene.markAsFinished();
    }

    static void rigidCatenary(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("rigid_catenary", "A Rigid Catenary for tunnels");
        scene.configureBasePlate(0, 0, 11);
        scene.scaleSceneView(.6f);
        scene.setSceneOffsetY(-1.5f);
        BlockPos near = util.grid().at(2, 5, 4), far = util.grid().at(8, 5, 4), pantograph = util.grid().at(5, 4, 4), source = util.grid().at(9, 1, 1);
        Vec3 bar = util.vector().of(5.5, 5.05, 4.5);
        scene.showBasePlate();
        scene.idle(5);
        Kit.lay(scene, util, 0, 10, 4);
        scene.idle(5);
        scene.world().showSection(util.select().fromTo(0, 1, 6, 10, 5, 6), Direction.NORTH);
        scene.idle(8);
        scene.world().showSection(util.select().fromTo(0, 6, 4, 10, 6, 6), Direction.DOWN);
        scene.idle(20);
        Kit.chapter(scene, util.vector().of(5.5, 6, 4), "In a tunnel there is no room for a hanging wire. There the contact wire is a rigid bar under the roof");

        Kit.click(scene, util.vector().of(2.5, 5.2, 4.5), Pointing.UP, PowerGridCatenary.RIGID_MOUNT, 30);
        scene.idle(15);
        scene.world().showSection(util.select().position(near), Direction.UP);
        scene.idle(6);
        scene.world().showSection(util.select().position(far), Direction.UP);
        scene.idle(20);
        Kit.chapter(scene, util.vector().centerOf(near), "Hang a Rigid Catenary Mount under the roof, over the track, looking along it. One every 12 blocks at most");

        Kit.click(scene, util.vector().centerOf(near), Pointing.UP, PowerGridCatenary.RIGID_CATENARY, 25);
        scene.idle(30);
        Kit.click(scene, util.vector().centerOf(far), Pointing.UP, PowerGridCatenary.RIGID_CATENARY, 25);
        scene.idle(12);
        Kit.wire(scene, near, 0, far, 0, PowerGridCatenary.RIGID_CATENARY);
        scene.idle(25);
        Kit.chapter(scene, bar, "With Rigid Catenary, click one mount and then the next. It does not sag: it runs straight");

        scene.world().showSection(util.select().fromTo(3, 2, 4, 7, 4, 4), Direction.EAST);
        scene.idle(25);
        Kit.tell(scene, pantograph, tag -> tag.putBoolean("Raised", true));
        scene.idle(45);
        Kit.chapter(scene, bar, "The pantograph rubs its underside. Keep the foot of the mount 0.75 to 3.75 blocks above the pantograph");

        scene.world().showSection(util.select().position(source), Direction.DOWN);
        scene.idle(10);
        Kit.wire(scene, source, 0, far, 0, ModdedItems.WIRE.get());
        scene.idle(20);
        Kit.chapter(scene, util.vector().centerOf(far), "Feed any mount with a wire, as you would a cantilever. The bar stands 1500 A");
        Kit.say(scene, util.vector().centerOf(far), "At the mouth of the tunnel, a wire from the last cantilever to the first mount joins the two lines");
        scene.markAsFinished();
    }

    static void roofTransformer(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("roof_transformer", "Stepping the line down with a Roof Transformer");
        scene.configureBasePlate(0, 0, 11);
        scene.scaleSceneView(.7f);
        scene.setSceneOffsetY(-1.5f);
        BlockPos pantograph = util.grid().at(8, 4, 4), rear = util.grid().at(4, 4, 4), middle = util.grid().at(5, 4, 4), front = util.grid().at(6, 4, 4),
                motor = util.grid().at(2, 4, 4), contact = util.grid().at(5, 2, 4);
        Vec3 body = util.vector().topOf(middle);
        scene.showBasePlate();
        scene.idle(5);
        Kit.lay(scene, util, 0, 10, 4);
        scene.idle(5);
        scene.world().showSection(util.select().fromTo(1, 2, 4, 9, 3, 4), Direction.DOWN);
        scene.world().showSection(util.select().position(pantograph), Direction.DOWN);
        scene.world().showSection(util.select().position(motor), Direction.DOWN);
        scene.idle(20);
        Kit.chapter(scene, util.vector().topOf(pantograph), "A real overhead line carries far more voltage than a motor stands. The train brings it down itself");

        Kit.click(scene, util.vector().topOf(5, 3, 4), Pointing.DOWN, PowerGridCatenary.ROOF_TRANSFORMER, 30);
        scene.idle(15);
        scene.world().showSection(util.select().fromTo(rear, front), Direction.DOWN);
        scene.idle(20);
        Kit.chapter(scene, body, "The Roof Transformer is three blocks long. It lies along the way you look, its tall insulators at the far end");

        Kit.wire(scene, pantograph, 0, front, 0, ModdedItems.WIRE.get());
        scene.idle(8);
        Kit.wire(scene, front, 1, contact, 0, ModdedItems.WIRE.get());
        scene.idle(20);
        Kit.chapter(scene, util.vector().topOf(front), "The tall insulators are the high side: one to the pantograph, the other to the Rail Return Contact");
        Kit.wire(scene, rear, 2, motor, 0, ModdedItems.WIRE.get());
        scene.idle(8);
        Kit.wire(scene, rear, 3, motor, 1, ModdedItems.WIRE.get());
        scene.idle(20);
        Kit.chapter(scene, util.vector().topOf(rear), "The low side comes out twice, on top at the rear and under the middle: for the motor, lights and jumpers");

        scene.overlay().showControls(body, Pointing.DOWN, 60).rightClick().withItem(new ItemStack(ModdedItems.WIRE.get()));
        scene.idle(10);
        Kit.chapter(scene, body, "Wind it like a transformer of Power Grid: with wire, click an insulator, then the body, and choose the turns");
        Kit.say(scene, body, "Turns of the high side ÷ turns of the low side = line voltage ÷ motor voltage. 120 and 20 make 250 V of 1500 V");
        for (BlockPos part : new BlockPos[]{rear, middle, front})
            scene.world().modifyBlock(part, state -> state.setValue(RoofTransformerBlock.SPINNING, true), false);
        scene.idle(10);
        Kit.say(scene, body, "Its fans turn while it is live. The low side stands 160 A, some 40 kW");
        scene.markAsFinished();
    }

    static void carriages(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("carriages", "Power and lights along the train");
        scene.configureBasePlate(0, 0, 13);
        scene.scaleSceneView(.65f);
        BlockPos source = util.grid().at(3, 4, 4), here = util.grid().at(5, 3, 4), there = util.grid().at(7, 3, 4), headlight = util.grid().at(1, 3, 4),
                first = util.grid().at(8, 3, 3), second = util.grid().at(10, 3, 3);
        Vec3 cable = util.vector().of(6.5, 3.3, 4.5), lamp = util.vector().blockSurface(first, Direction.NORTH);
        scene.showBasePlate();
        scene.idle(5);
        Kit.lay(scene, util, 0, 12, 4);
        scene.idle(5);
        scene.world().showSection(util.select().fromTo(2, 2, 4, 4, 4, 4), Direction.DOWN);
        scene.world().showSection(util.select().fromTo(8, 2, 4, 10, 3, 4), Direction.DOWN);
        scene.idle(20);

        Kit.click(scene, util.vector().centerOf(here), Pointing.DOWN, PowerGridCatenary.JUMPER, 30);
        scene.idle(15);
        scene.world().showSection(util.select().position(here), Direction.WEST);
        scene.world().showSection(util.select().position(there), Direction.EAST);
        scene.idle(20);
        Kit.chapter(scene, util.vector().topOf(here), "A Carriage Jumper carries current to the next carriage. Put one on the end wall of each, facing the other");
        Kit.power(scene, source, here);
        scene.idle(20);
        Kit.say(scene, util.vector().topOf(here), "In the locomotive, wire it to the supply of the train: red is +, blue is −");
        Kit.tell(scene, here, tag -> tag.putLong("Partner", there.asLong()));
        Kit.tell(scene, there, tag -> tag.putLong("Partner", here.asLong()));
        scene.idle(15);
        Kit.chapter(scene, cable, "Couple the two carriages and the cable plugs in by itself. Uncouple them and it comes off");
        Kit.say(scene, cable, "So only the locomotive needs a pantograph, a transformer and a Rail Return Contact");

        scene.world().showSection(util.select().position(first), Direction.SOUTH);
        scene.world().showSection(util.select().position(second), Direction.SOUTH);
        scene.idle(20);
        scene.overlay().showControls(lamp, Pointing.RIGHT, 40).rightClick().withItem(new ItemStack(ModdedItems.LIGHT_BULB.get()));
        scene.idle(25);
        for (BlockPos light : new BlockPos[]{first, second}) {
            Kit.tell(scene, light, tag -> tag.putString("Bulb", LightBulb.GOOD.name()));
            scene.world().modifyBlock(light, state -> state.setValue(TrainLightBlock.BULB, LightBulb.GOOD), false);
        }
        scene.idle(10);
        Kit.chapter(scene, lamp, "Train lights come without a bulb. Right-click them with a Light Bulb of Power Grid");
        Kit.wire(scene, there, 0, first, 0, ModdedItems.WIRE.get());
        scene.idle(6);
        Kit.wire(scene, first, 1, second, 0, ModdedItems.WIRE.get());
        scene.idle(6);
        Kit.wire(scene, second, 1, there, 1, ModdedItems.WIRE.get());
        scene.idle(20);
        for (BlockPos light : new BlockPos[]{first, second})
            scene.world().modifyBlock(light, state -> state.setValue(TrainLightBlock.GLOW, 2), false);
        scene.idle(10);
        Kit.chapter(scene, lamp, "A Marker Light works on 120 V: wire two in series across the 250 V of the train");

        scene.world().showSection(util.select().position(headlight), Direction.EAST);
        scene.idle(15);
        Kit.power(scene, source, headlight);
        scene.idle(20);
        scene.world().modifyBlock(headlight, state -> state.setValue(TrainLightBlock.GLOW, 2), false);
        scene.idle(10);
        Kit.chapter(scene, util.vector().topOf(source), "The Train Headlight works on 240 V and throws a beam 32 blocks ahead");
        Kit.say(scene, cable, "Dye a light to change its colour. Hold right-click on it to tilt a headlight, or to choose what redstone does");
        scene.markAsFinished();
    }
}
