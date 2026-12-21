package com.clau.catenary.test;

import com.lycoris.loconautics.content.controls.panel.PanelTarget;
import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.light.HeadlightBlock;
import com.clau.catenary.light.LightColor;
import com.clau.catenary.light.TrainLightBlock;
import com.clau.catenary.light.TrainLightBlockEntity;
import com.clau.catenary.light.TrainLightItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.patryk3211.powergrid.collections.ModdedBlocks;
import org.patryk3211.powergrid.collections.ModdedItems;
import org.patryk3211.powergrid.electricity.creative.CreativeSourceBlockEntity;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;
import org.patryk3211.powergrid.electricity.wire.HangingWireEntity;
import org.patryk3211.powergrid.electricity.wire.powercord.CordEntity;
import org.patryk3211.powergrid.electricity.wire.powercord.IAcceptCord;
import org.patryk3211.powergrid.electricity.wire.powercord.SplitCordEndpoint;

import java.util.List;

@GameTestHolder(PowerGridCatenary.ID)
@PrefixGameTestTemplate(false)
public class LightTests {
    private static BlockPos source(GameTestHelper t, int x, float volts) {
        var pos = new BlockPos(x, 1, 1);
        t.setBlock(pos, ModdedBlocks.CREATIVE_VOLTAGE_SOURCE.get());
        ((CreativeSourceBlockEntity) t.getBlockEntity(pos)).setValue(volts);
        return pos;
    }

    private static void wire(GameTestHelper t, BlockPos a, int ta, BlockPos b, int tb) {
        t.getLevel().addFreshEntity(HangingWireEntity.create(t.getLevel(), new BlockWireEndpoint(t.absolutePos(a), ta),
                new BlockWireEndpoint(t.absolutePos(b), tb), new ItemStack(ModdedItems.WIRE.get(), 2), null));
    }

    private static BlockPos light(GameTestHelper t, int x, TrainLightBlock block) {
        var pos = new BlockPos(x, 1, 4);
        t.setBlock(pos, block.defaultBlockState().setValue(TrainLightBlock.FACING, Direction.UP));
        return pos;
    }

    private static TrainLightBlockEntity be(GameTestHelper t, BlockPos pos) {
        return t.getBlockEntity(pos);
    }

    private static void expect(GameTestHelper t, BlockPos pos, double volts, int glow, int level, String what) {
        var light = be(t, pos);
        int emission = t.getBlockState(pos).getLightEmission(t.getLevel(), t.absolutePos(pos));
        System.out.printf("LIGHT %s: %.2f V, glow %d, level %d, burnt %s%n", what, light.voltage(), light.glow(), emission, light.bulb());
        t.assertTrue(Math.abs(light.voltage() - volts) < Math.max(0.5, volts * 0.01), what + " has " + light.voltage() + " V");
        t.assertTrue(light.glow() == glow && emission == level, what + " glows " + light.glow() + " at level " + emission);
    }

    @GameTest(template = "line", timeoutTicks = 200, batch = "lights")
    public static void lights(GameTestHelper t) {
        var level = t.getLevel();
        TrainLightBlock marker = PowerGridCatenary.MARKER_LIGHT.get(), headlight = PowerGridCatenary.HEADLIGHT.get();
        for (int x = 0; x < 46; x++)
            for (int z = 0; z < 9; z++)
                t.setBlock(x, 0, z, Blocks.STONE);
        // On two wires.
        BlockPos grid = source(t, 1, 240), front = light(t, 1, headlight);
        wire(t, grid, 0, front, 0);
        wire(t, grid, 1, front, 1);
        // On a cord, the way the item connects it.
        BlockPos house = source(t, 6, 120), corded = light(t, 6, marker), at = t.absolutePos(corded);
        Player player = t.makeMockPlayer(GameType.SURVIVAL);
        var click = new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(at.getBottomCenter().add(0, 0.2, 0), Direction.UP, at, false));
        var end = new IAcceptCord.Handler().place(level.getBlockState(at), click).getObject();
        t.assertTrue(end != null && end.isValid(level), "it does not take cords");
        level.addFreshEntity(CordEntity.create(level, new SplitCordEndpoint(new BlockWireEndpoint(t.absolutePos(house), 0),
                new BlockWireEndpoint(t.absolutePos(house), 1)), end, new ItemStack(ModdedItems.CORD.get(), 2), null));
        // Two in series on the voltage of a train.
        BlockPos train = source(t, 12, 250), left = light(t, 11, marker), right = light(t, 14, marker);
        wire(t, train, 0, left, 0);
        wire(t, left, 1, right, 0);
        wire(t, right, 1, train, 1);
        BlockPos weak = source(t, 20, 60), dim = light(t, 20, marker);
        wire(t, weak, 0, dim, 0);
        wire(t, weak, 1, dim, 1);
        BlockPos weaker = source(t, 25, 100), low = light(t, 25, headlight);
        wire(t, weaker, 1, low, 0);
        wire(t, weaker, 0, low, 1);
        BlockPos none = source(t, 30, 60), dark = light(t, 30, headlight);
        wire(t, none, 0, dark, 0);
        wire(t, none, 1, dark, 1);
        BlockPos strong = source(t, 35, 250), broken = light(t, 35, marker);
        wire(t, strong, 0, broken, 0);
        wire(t, strong, 1, broken, 1);

        t.runAtTickTime(60, () -> {
            expect(t, front, 240, 2, 8, "headlight on wires");
            expect(t, corded, 120, 2, 4, "marker on a cord");
            expect(t, left, 125, 2, 4, "first in series");
            expect(t, right, 125, 2, 4, "second in series");
            expect(t, dim, 60, 1, 2, "marker at half");
            expect(t, low, 100, 1, 4, "headlight at 100 V");
            expect(t, dark, 60, 0, 0, "headlight at 60 V");
            expect(t, broken, 0, 0, 0, "marker at 250 V");
            t.assertTrue(be(t, broken).bulb() == com.clau.catenary.light.LightBulb.BURNT, "it should have burnt out");
            t.assertTrue(t.getBlockState(broken).getValue(TrainLightBlock.BULB) == com.clau.catenary.light.LightBulb.BURNT, "the model still shows a good bulb");
            t.assertTrue(Block.getDrops(t.getBlockState(broken), level, t.absolutePos(broken), null).size() == 1, "a burnt bulb drops");
            // A new lamp on a voltage it stands, and red glass, without taking the cables off.
            ((CreativeSourceBlockEntity) t.getBlockEntity(strong)).setValue(120);
            use(t, player, broken, new ItemStack(ModdedItems.LIGHT_BULB.get()));
            use(t, player, front, new ItemStack(net.minecraft.world.item.Items.RED_DYE));
        });
        t.runAtTickTime(90, () -> {
            expect(t, broken, 120, 2, 4, "repaired marker");
            expect(t, front, 240, 2, 8, "dyed headlight");
            t.assertTrue(t.getBlockState(front).getValue(TrainLightBlock.COLOR) == LightColor.RED, "it is not red");
            var drops = Block.getDrops(t.getBlockState(front), level, t.absolutePos(front), null);
            t.assertTrue(drops.size() == 2 && TrainLightItem.color(drops.getFirst()) == LightColor.RED && drops.get(1).is(ModdedItems.LIGHT_BULB.get()), "dropped " + drops);
            t.assertTrue(ItemStack.isSameItemSameComponents(headlight.stack(LightColor.WHITE), new ItemStack(headlight)), "white ones do not stack");
            ((CreativeSourceBlockEntity) t.getBlockEntity(house)).setValue(0);
        });
        t.runAtTickTime(110, () -> {
            expect(t, corded, 0, 0, 0, "marker switched off");
            t.succeed();
        });
    }

    /**
     * A light comes from the crafting table without a bulb and stays dark. One put in by hand lights it, an empty hand takes it
     * back out, and a good one comes out with the light when it is broken or taken with the wrench.
     */
    @GameTest(template = "line", timeoutTicks = 200, batch = "lights")
    public static void bulbs(GameTestHelper t) {
        var level = t.getLevel();
        var LightBulb_GOOD = com.clau.catenary.light.LightBulb.GOOD;
        var LightBulb_NONE = com.clau.catenary.light.LightBulb.NONE;
        for (int x = 0; x < 12; x++)
            for (int z = 0; z < 9; z++)
                t.setBlock(x, 0, z, Blocks.STONE);
        Player player = t.makeMockPlayer(GameType.SURVIVAL);
        BlockPos grid = source(t, 1, 240), lamp = new BlockPos(1, 1, 4), at = t.absolutePos(lamp);
        // As the item places it.
        var stack = new ItemStack(PowerGridCatenary.HEADLIGHT.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        var placed = stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(at.below().getCenter().add(0, 0.5, 0), Direction.UP, at.below(), false)));
        t.assertTrue(placed.consumesAction(), "it was not placed: " + placed);
        t.assertTrue(t.getBlockState(lamp).getValue(TrainLightBlock.BULB) == LightBulb_NONE && be(t, lamp).bulb() == LightBulb_NONE, "it was placed with " + t.getBlockState(lamp));
        wire(t, grid, 0, lamp, 0);
        wire(t, grid, 1, lamp, 1);
        t.runAtTickTime(30, () -> {
            expect(t, lamp, 0, 0, 0, "without a bulb");
            t.assertTrue(Block.getDrops(t.getBlockState(lamp), level, at, null).size() == 1, "an empty one drops a bulb");
            use(t, player, lamp, new ItemStack(ModdedItems.LIGHT_BULB.get()));
            t.assertTrue(t.getBlockState(lamp).getValue(TrainLightBlock.BULB) == LightBulb_GOOD, "the bulb does not show");
        });
        t.runAtTickTime(60, () -> {
            expect(t, lamp, 240, 2, 8, "with a bulb");
            // With an empty hand.
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.getInventory().clearContent();
            var result = t.getBlockState(lamp).useWithoutItem(level, player, new BlockHitResult(at.getCenter(), Direction.UP, at, false));
            t.assertTrue(result.consumesAction(), "the hand did nothing: " + result);
            t.assertTrue(player.getInventory().countItem(ModdedItems.LIGHT_BULB.get()) == 1, "the bulb did not come back");
            t.assertTrue(be(t, lamp).bulb() == LightBulb_NONE && t.getBlockState(lamp).getValue(TrainLightBlock.BULB) == LightBulb_NONE, "it is still in");
        });
        t.runAtTickTime(80, () -> {
            expect(t, lamp, 0, 0, 0, "bulb taken out");
            use(t, player, lamp, new ItemStack(ModdedItems.LIGHT_BULB.get()));
        });
        t.runAtTickTime(100, () -> {
            expect(t, lamp, 240, 2, 8, "bulb put back");
            // What the wrench of Create gives, and what breaking it gives.
            var drops = Block.getDrops(t.getBlockState(lamp), (net.minecraft.server.level.ServerLevel) level, at, t.getBlockEntity(lamp), player, new ItemStack(com.simibubi.create.AllItems.WRENCH.get()));
            t.assertTrue(drops.size() == 2 && drops.get(1).is(ModdedItems.LIGHT_BULB.get()), "the wrench gives " + drops);
            // Saved and loaded, it still has it; and one from before this keeps its bulb.
            var registries = level.registryAccess();
            var saved = be(t, lamp).saveWithFullMetadata(registries);
            t.assertTrue(saved.getString("Bulb").equals("GOOD"), "saved " + saved);
            saved.remove("Bulb");
            var old = (TrainLightBlockEntity) net.minecraft.world.level.block.entity.BlockEntity.loadStatic(at, t.getBlockState(lamp).setValue(TrainLightBlock.BULB, LightBulb_NONE), saved, registries);
            t.assertTrue(old.bulb() == LightBulb_GOOD, "an old one lost its bulb");
            t.succeed();
        });
    }

    /**
     * The iron catenary, the dark arm and the rigid catenary are crafted, Power Grid knows how to hang the wires, and a
     * pantograph under a rigid catenary in a tunnel takes current from it.
     */
    @GameTest(template = "line", timeoutTicks = 120, batch = "signals")
    public static void tunnel(GameTestHelper t) {
        var level = t.getLevel();
        ItemStack sheet = com.simibubi.create.AllItems.IRON_SHEET.asStack(), nugget = new ItemStack(net.minecraft.world.item.Items.IRON_NUGGET), none = ItemStack.EMPTY;
        var iron = craft(t, 3, 3, List.of(sheet, sheet, sheet, none, nugget, none, sheet, sheet, sheet));
        t.assertTrue(iron.is(PowerGridCatenary.IRON_CATENARY_WIRE.get()) && iron.getCount() == 3, "iron catenary: " + iron);
        var dark = craft(t, 2, 1, List.of(new ItemStack(PowerGridCatenary.CANTILEVER.get()), new ItemStack(DyeItem.byColor(net.minecraft.world.item.DyeColor.BLACK))));
        t.assertTrue(dark.is(PowerGridCatenary.DARK_CANTILEVER.get().asItem()), "dark arm: " + dark);
        var contact = new ItemStack(PowerGridCatenary.CONTACT_WIRE.get());
        var rigid = craft(t, 3, 2, List.of(sheet, sheet, sheet, contact, contact, contact));
        t.assertTrue(rigid.is(PowerGridCatenary.RIGID_CATENARY.get()) && rigid.getCount() == 3, "rigid catenary: " + rigid);
        for (Item item : List.<Item>of(PowerGridCatenary.IRON_CATENARY_WIRE.get(), PowerGridCatenary.RIGID_CATENARY.get()))
            t.assertTrue(com.clau.catenary.contact.ContactWire.isContactWire(item), item + " is not a contact wire");

        for (int x = 0; x < 16; x++)
            for (int z = 0; z < 7; z++) {
                t.setBlock(x, 0, z, Blocks.STONE);
                if (x >= 2 && x <= 14 && z >= 3)
                    t.setBlock(x, 5, z, Blocks.STONE);
            }
        BlockPos grid = source(t, 1, 100), west = new BlockPos(3, 4, 4), east = new BlockPos(13, 4, 4), panto = new BlockPos(8, 1, 4), load = new BlockPos(8, 1, 1);
        var mount = PowerGridCatenary.RIGID_MOUNT.get().defaultBlockState().setValue(org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock.HORIZONTAL_FACING, Direction.EAST);
        t.setBlock(west, mount);
        t.setBlock(east, mount);
        t.assertTrue(!mount.canSurvive(level, t.absolutePos(new BlockPos(20, 3, 4))), "it stands without a roof");
        var bar = HangingWireEntity.create(level, new BlockWireEndpoint(t.absolutePos(west), 0), new BlockWireEndpoint(t.absolutePos(east), 0),
                new ItemStack(PowerGridCatenary.RIGID_CATENARY.get(), 10), null);
        level.addFreshEntity(bar);
        t.assertTrue(bar.getWireEntry().resistancePerItem() < 0.0003f, "the bar conducts like " + bar.getWireEntry());
        wire(t, grid, 0, west, 0);
        t.setBlock(panto, PowerGridCatenary.PANTOGRAPH.get().defaultBlockState().setValue(org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock.HORIZONTAL_FACING, Direction.EAST));
        t.setBlock(load, ModdedBlocks.CREATIVE_RESISTOR.get());
        ((org.patryk3211.powergrid.electricity.resistor.ResistorBlockEntity) t.getBlockEntity(load)).setValue(10);
        wire(t, panto, 0, load, 0);
        wire(t, load, 1, grid, 1);
        t.runAtTickTime(100, () -> {
            com.clau.catenary.pantograph.PantographBlockEntity be = t.getBlockEntity(panto);
            System.out.printf("TUNNEL height %.3f, current %.3f A, connected %s%n", be.height(1), be.current(), be.isConnected());
            t.assertTrue(be.isConnected() && Math.abs(be.height(1) - 3.04) < 0.08, "it does not reach the bar: " + be.height(1));
            t.assertTrue(be.current() > 8 && be.current() < 10.5, "current " + be.current());
            t.succeed();
        });
    }

    /** The box to click on lies where the model is, whichever way the lamp faces. */
    /** Every colour of pantograph can be crafted, is placed and dropped in that colour, and takes a dye where it stands. */
    @GameTest(template = "line", batch = "signals")
    public static void pantographColours(GameTestHelper t) {
        var level = t.getLevel();
        var at = new BlockPos(30, 3, 4);
        for (var block : List.of(PowerGridCatenary.PANTOGRAPH.get(), PowerGridCatenary.DIAMOND_PANTOGRAPH.get())) {
        Player player = t.makeMockPlayer(GameType.SURVIVAL);
        t.assertTrue(ItemStack.isSameItemSameComponents(new ItemStack(block), block.stack(net.minecraft.world.item.DyeColor.WHITE)), "a new one is not white");
        for (var color : net.minecraft.world.item.DyeColor.values()) {
            var dye = new ItemStack(net.minecraft.world.item.DyeItem.byColor(color));
            var input = net.minecraft.world.item.crafting.CraftingInput.of(2, 1, List.of(new ItemStack(block), dye));
            var recipe = level.getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, input, level);
            t.assertTrue(recipe.isPresent(), "no recipe for " + color);
            var made = recipe.get().value().assemble(input, level.registryAccess());
            t.assertTrue(ItemStack.isSameItemSameComponents(made, block.stack(color)), color + " makes " + made.getComponents());
            t.setBlock(at, block.defaultBlockState());
            var state = t.getBlockState(at);
            if (color != net.minecraft.world.item.DyeColor.WHITE) {
                player.setItemInHand(InteractionHand.MAIN_HAND, dye);
                var pos = t.absolutePos(at);
                t.assertTrue(state.useItemOn(dye, level, player, InteractionHand.MAIN_HAND, new BlockHitResult(pos.getCenter(), Direction.UP, pos, false)).consumesAction(), "it does not take " + color);
                t.assertTrue(dye.isEmpty(), "the dye is still there");
            }
            state = t.getBlockState(at);
            t.assertTrue(state.getValue(com.clau.catenary.pantograph.PantographBlock.COLOR) == color, "it turned " + state);
            var drops = net.minecraft.world.level.block.Block.getDrops(state, level, t.absolutePos(at), null);
            t.assertTrue(drops.size() == 1 && ItemStack.isSameItemSameComponents(drops.getFirst(), made), color + " drops " + drops);
        }
        }
        t.setBlock(at, Blocks.AIR);
        t.succeed();
    }

    @GameTest(template = "line", batch = "signals")
    public static void shapes(GameTestHelper t) {
        var at = new BlockPos(40, 3, 4);
        for (TrainLightBlock block : List.of(PowerGridCatenary.MARKER_LIGHT.get(), PowerGridCatenary.HEADLIGHT.get()))
            for (Direction facing : Direction.values()) {
                var state = block.defaultBlockState().setValue(TrainLightBlock.FACING, facing);
                t.setBlock(at, state);
                boolean marker = block.kind == com.clau.catenary.light.LightKind.MARKER;
                double wide = marker ? 11 : 15, high = marker ? 6.5 : 10, deep = marker ? 4 : 7;
                for (var shape : List.of(state.getShape(t.getLevel(), t.absolutePos(at)), state.getCollisionShape(t.getLevel(), t.absolutePos(at)))) {
                    var box = shape.bounds();
                    // The terminals are to the left and right: along x, except on a wall to the east or west.
                    double x = facing.getAxis() == Direction.Axis.X ? deep : wide, y = facing.getAxis() == Direction.Axis.Y ? deep : high,
                            z = facing.getAxis() == Direction.Axis.Z ? deep : facing.getAxis() == Direction.Axis.X ? wide : high;
                    double back = facing.getAxisDirection() == Direction.AxisDirection.POSITIVE ? box.min(facing.getAxis()) : 1 - box.max(facing.getAxis());
                    System.out.println("LIGHT shape " + block + " " + facing + " " + box);
                    t.assertTrue(Math.abs(box.getXsize() * 16 - x) < 0.01 && Math.abs(box.getYsize() * 16 - y) < 0.01 && Math.abs(box.getZsize() * 16 - z) < 0.01
                            && Math.abs(back) < 1e-6, block + " facing " + facing + " takes up " + box);
                }
            }
        t.succeed();
    }

    /** What one of the menus of a block sends when it closes. */
    private static void menu(GameTestHelper t, Player player, BlockPos pos, int id, int value) {
        com.simibubi.create.foundation.blockEntity.SmartBlockEntity be = t.getBlockEntity(pos);
        for (var behaviour : be.getAllBehaviours())
            if (behaviour instanceof com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBehaviour menu && menu.netId() == id && menu.isActive()) {
                menu.setValueSettings(player, new com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBehaviour.ValueSettings(0, value), false);
                t.assertTrue(menu.getValueSettings().value() == value, "menu " + id + " is at " + menu.getValueSettings());
                return;
            }
        t.fail("no menu " + id);
    }

    /** The angle by hand, and redstone from a block, from a switch and from a lever on a panel. */
    @GameTest(template = "line", timeoutTicks = 200, batch = "signals")
    public static void signals(GameTestHelper t) {
        for (int x = 0; x < 46; x++)
            for (int z = 0; z < 9; z++)
                t.setBlock(x, 0, z, Blocks.STONE);
        Player player = t.makeMockPlayer(GameType.SURVIVAL);
        TrainLightBlock headlight = PowerGridCatenary.HEADLIGHT.get();
        BlockPos[] lights = new BlockPos[4];
        for (int i = 0; i < lights.length; i++) {
            BlockPos grid = source(t, 1 + 8 * i, 240);
            lights[i] = new BlockPos(1 + 8 * i, 2, 4);
            t.setBlock(lights[i], headlight.defaultBlockState().setValue(TrainLightBlock.FACING, Direction.SOUTH));
            wire(t, grid, 0, lights[i], 0);
            wire(t, grid, 1, lights[i], 1);
        }
        BlockPos beside = lights[0], switched = lights[1], levered = lights[2], aimed = lights[3];
        var panel = new BlockPos(13, 1, 7);
        t.setBlock(panel, net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.parse("loconautics:locomotive_gauge")));
        menu(t, player, aimed, 1, 10);
        menu(t, player, aimed, 0, 2);
        t.runAtTickTime(20, () -> {
            expect(t, beside, 240, 2, 8, "without redstone");
            t.assertTrue(t.getBlockState(aimed).getValue(HeadlightBlock.TILT) == 0, "high beam is not straight");
            t.setBlock(beside.above(), Blocks.REDSTONE_BLOCK);
            t.setBlock(aimed.above(), Blocks.REDSTONE_BLOCK);
            panel(t, panel, switched, levered, 15, 3);
        });
        t.runAtTickTime(40, () -> {
            expect(t, beside, 240, 2, 8, "beside a redstone block");
            expect(t, switched, 240, 2, 8, "switched on");
            expect(t, levered, 240, 1, 4, "lever at 3");
            t.assertTrue(t.getBlockState(aimed).getValue(HeadlightBlock.TILT) == 10, "low beam is " + t.getBlockState(aimed));
            double down = HeadlightBlock.ahead(t.getBlockState(aimed)).y;
            t.assertTrue(Math.abs(down + 0.5) < 1e-6, "30 degrees go down " + down);
            t.setBlock(beside.above(), Blocks.AIR);
            panel(t, panel, switched, levered, 0, 15);
        });
        t.runAtTickTime(60, () -> {
            expectGlow(t, beside, 0, "redstone taken away");
            expectGlow(t, switched, 0, "switched off");
            expectGlow(t, levered, 2, "lever at 15");
            menu(t, player, beside, 0, 1);
        });
        t.runAtTickTime(80, () -> {
            expectGlow(t, beside, 2, "inverted without redstone");
            // What was set by hand is still there after loading the world.
            var registries = t.getLevel().registryAccess();
            var saved = be(t, aimed).saveWithFullMetadata(registries);
            var loaded = net.minecraft.world.level.block.entity.BlockEntity.loadStatic(t.absolutePos(aimed), t.getBlockState(aimed), saved, registries);
            var again = loaded.saveWithFullMetadata(registries);
            t.assertTrue(saved.getInt("Aim") == 10 && saved.getString("SignalMode").equals("LOWERS") && again.equals(saved), "saved " + saved + ", loaded " + again);
            t.succeed();
        });
    }

    private static void expectGlow(GameTestHelper t, BlockPos pos, int glow, String what) {
        System.out.println("LIGHT " + what + ": glow " + be(t, pos).glow() + " at " + be(t, pos).voltage() + " V");
        t.assertTrue(be(t, pos).glow() == glow, what + " glows " + be(t, pos).glow());
    }

    private static void panel(GameTestHelper t, BlockPos pos, BlockPos switched, BlockPos levered, int on, int level) {
        com.lycoris.loconautics.content.controls.panel.PanelBlockEntity panel = t.getBlockEntity(pos);
        var slots = com.lycoris.loconautics.content.quadrant.QuadrantSlot.values();
        panel.removePart(slots[0]);
        panel.removePart(slots[1]);
        boolean put = panel.putPart(slots[0], new com.lycoris.loconautics.content.controls.panelswitch.SwitchPart(on, List.of(new PanelTarget(t.absolutePos(switched))), 0, 0, 0, 0))
                & panel.putPart(slots[1], new com.lycoris.loconautics.content.controls.panellever.LeverPart(level, List.of(new PanelTarget(t.absolutePos(levered))), 0, 0, 0, 0));
        t.assertTrue(put, "the panel does not take the switch and the lever");
    }

    private static void use(GameTestHelper t, Player player, BlockPos pos, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos at = t.absolutePos(pos);
        var result = t.getBlockState(pos).useItemOn(stack, t.getLevel(), player, InteractionHand.MAIN_HAND,
                new BlockHitResult(at.getCenter(), Direction.UP, at, false));
        t.assertTrue(result.consumesAction() && stack.isEmpty(), "using it did nothing: " + result);
    }

    /** Every colour from every other one, and the two lights themselves. */
    @GameTest(template = "line", batch = "lights")
    public static void crafting(GameTestHelper t) {
        for (TrainLightBlock block : List.of(PowerGridCatenary.MARKER_LIGHT.get(), PowerGridCatenary.HEADLIGHT.get()))
            for (LightColor from : LightColor.values())
                for (LightColor to : LightColor.values()) {
                    var made = craft(t, 2, 1, List.of(block.stack(from), new ItemStack(DyeItem.byColor(to.dye))));
                    t.assertTrue(made.is(block.asItem()) && TrainLightItem.color(made) == to, from + " to " + to + " gives " + made);
                }
        ItemStack glass = new ItemStack(Blocks.GLASS_PANE), bulb = new ItemStack(ModdedItems.LIGHT_BULB.get()), none = ItemStack.EMPTY;
        ItemStack sheet = com.simibubi.create.AllItems.IRON_SHEET.asStack(), wire = new ItemStack(ModdedItems.WIRE.get());
        // Without a bulb, which goes in by hand once it is placed; with one in the middle they are not made at all.
        var marker = craft(t, 2, 2, List.of(glass, glass, sheet, sheet));
        var headlight = craft(t, 3, 3, List.of(sheet, glass, sheet, sheet, none, sheet, none, wire, none));
        t.assertTrue(craft(t, 3, 3, List.of(sheet, glass, sheet, sheet, bulb, sheet, none, wire, none)).isEmpty(), "the old recipe still works");
        t.assertTrue(marker.is((Item) PowerGridCatenary.MARKER_LIGHT.asItem()) && headlight.is((Item) PowerGridCatenary.HEADLIGHT.asItem()),
                "crafted " + marker + " and " + headlight);
        t.succeed();
    }

    private static ItemStack craft(GameTestHelper t, int width, int height, List<ItemStack> items) {
        var level = t.getLevel();
        var input = CraftingInput.of(width, height, items);
        return level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level)
                .map(r -> r.value().assemble(input, level.registryAccess())).orElse(ItemStack.EMPTY);
    }
}
