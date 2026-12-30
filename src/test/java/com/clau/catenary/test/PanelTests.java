package com.clau.catenary.test;

import java.util.List;
import com.lycoris.loconautics.content.controls.panel.PanelTarget;
import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.light.HeadlightBlock;
import com.clau.catenary.light.TrainLightBlock;
import com.clau.catenary.light.TrainLightBlockEntity;
import com.clau.catenary.link.LightControl;
import com.clau.catenary.link.PanelLinks;
import com.clau.catenary.pantograph.PantographBlockEntity;
import com.clau.catenary.support.CantileverBlock;
import com.lycoris.loconautics.content.controls.panel.PanelBlockEntity;
import com.lycoris.loconautics.content.quadrant.QuadrantSlot;
import com.lycoris.loconautics.content.controls.panelbutton.ButtonPart;
import com.lycoris.loconautics.content.controls.panellever.LeverPart;
import com.lycoris.loconautics.content.controls.panelswitch.SwitchPart;
import com.lycoris.loconautics.content.controls.ControlBlocks;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.patryk3211.powergrid.collections.ModdedBlocks;
import org.patryk3211.powergrid.electricity.GlobalElectricNetworks;
import org.patryk3211.powergrid.electricity.creative.CreativeSourceBlockEntity;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;

/** Switches and levers linked the way a player does it, and the menus. */
@GameTestHolder(PowerGridCatenary.ID)
@PrefixGameTestTemplate(false)
public class PanelTests {
    private static PlayerInteractEvent.RightClickBlock click(GameTestHelper t, Player player, BlockPos pos, Vec3 at, Direction face) {
        var event = new PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, t.absolutePos(pos), new BlockHitResult(at, face, t.absolutePos(pos), false));
        NeoForge.EVENT_BUS.post(event);
        return event;
    }

    /** Puts what is in hand on the panel, through the item itself. */
    private static QuadrantSlot put(GameTestHelper t, Player player, BlockPos floor, double x, double z) {
        BlockPos pos = floor.above();
        boolean there = t.getLevel().getBlockEntity(t.absolutePos(pos)) instanceof PanelBlockEntity;
        BlockPos on = t.absolutePos(there ? pos : floor);
        PanelBlockEntity before = there ? t.getBlockEntity(pos) : null;
        var had = new java.util.ArrayList<QuadrantSlot>();
        for (QuadrantSlot slot : QuadrantSlot.values())
            if (before != null && before.hasPart(slot))
                had.add(slot);
        var hit = new BlockHitResult(Vec3.atLowerCornerOf(on).add(x, there ? 0.1 : 1, z), Direction.UP, on, false);
        var result = player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        PanelBlockEntity panel = t.getBlockEntity(pos);
        QuadrantSlot now = null;
        for (QuadrantSlot slot : QuadrantSlot.values())
            if (panel.hasPart(slot) && !had.contains(slot))
                now = slot;
        t.assertTrue(result.consumesAction() && now != null, "it does not go on the panel: " + result);
        return now;
    }

    private static int tilt(GameTestHelper t, BlockPos pos) {
        return t.getBlockState(pos).getValue(HeadlightBlock.TILT);
    }

    private static void lever(PanelBlockEntity panel, BlockPos target, boolean tilts, int power) {
        for (QuadrantSlot slot : QuadrantSlot.values())
            if (panel.getPart(slot) instanceof LeverPart lever && lever.links().contains(new PanelTarget(target)) && (PanelLinks.get(panel, slot) == LightControl.TILT) == tilts)
                panel.replacePart(slot, new LeverPart(power, lever.links(), lever.body(), lever.knobColor(), lever.style(), lever.options()));
    }

    /** One lever for the brightness of a headlight, another for its tilt, and a switch on a light that cannot be tilted. */
    @GameTest(template = "line", timeoutTicks = 200, batch = "panel")
    public static void levers(GameTestHelper t) {
        var level = t.getLevel();
        for (int x = 0; x < 20; x++)
            for (int z = 0; z < 9; z++)
                t.setBlock(x, 0, z, Blocks.STONE);
        BlockPos grid = new BlockPos(1, 1, 1), head = new BlockPos(3, 2, 4), marker = new BlockPos(6, 1, 4), floor = new BlockPos(10, 0, 4);
        t.setBlock(grid, ModdedBlocks.CREATIVE_VOLTAGE_SOURCE.get());
        ((CreativeSourceBlockEntity) t.getBlockEntity(grid)).setValue(240);
        t.setBlock(head, PowerGridCatenary.HEADLIGHT.get().defaultBlockState().setValue(TrainLightBlock.FACING, Direction.SOUTH));
        t.setBlock(marker, PowerGridCatenary.MARKER_LIGHT.get().defaultBlockState().setValue(TrainLightBlock.FACING, Direction.UP));
        for (int i = 0; i < 2; i++)
            GlobalElectricNetworks.makeSimpleConnection(level, new BlockWireEndpoint(t.absolutePos(grid), i), new BlockWireEndpoint(t.absolutePos(head), i), 0.01f);
        TrainLightBlockEntity light = t.getBlockEntity(head), small = t.getBlockEntity(marker);
        Player player = t.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(t.absolutePos(head).getCenter().add(2, 0, 3));
        // The question is asked, and the answer is kept on the item.
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ControlBlocks.GAUGE_LEVER_ITEM.get()));
        t.assertTrue(click(t, player, head, t.absolutePos(head).getCenter(), Direction.SOUTH).isCanceled(), "a lever on a headlight should ask");
        player.setShiftKeyDown(true);
        t.assertTrue(click(t, player, head, t.absolutePos(head).getCenter(), Direction.SOUTH).isCanceled(), "also when sneaking");
        PanelLinks.link(player, t.absolutePos(head), InteractionHand.MAIN_HAND, LightControl.TILT);
        t.assertTrue(!click(t, player, head, t.absolutePos(head).getCenter(), Direction.SOUTH).isCanceled(), "sneaking should unlink it");
        player.setShiftKeyDown(false);
        t.assertTrue(player.getMainHandItem().get(PowerGridCatenary.LIGHT_CONTROL) == LightControl.TILT, "the choice is lost");
        put(t, player, floor, .5, .5);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ControlBlocks.GAUGE_LEVER_ITEM.get()));
        PanelLinks.link(player, t.absolutePos(head), InteractionHand.MAIN_HAND, LightControl.BRIGHTNESS);
        put(t, player, floor, .2, .2);
        PanelBlockEntity panel = t.getBlockEntity(floor.above());
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ControlBlocks.GAUGE_SWITCH_ITEM.get()));
        t.assertTrue(!click(t, player, marker, t.absolutePos(marker).getCenter(), Direction.UP).isCanceled(), "there is nothing to ask for a marker light");
        player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(t.absolutePos(marker).getCenter(), Direction.UP, t.absolutePos(marker), false)));
        QuadrantSlot third = put(t, player, floor, .8, .8);
        t.assertTrue(panel.partCount() == 3 && panel.getPart(third) instanceof SwitchPart && PanelLinks.get(panel, third) == LightControl.BRIGHTNESS, "three parts");
        int[] glow = new int[3];
        double[] drawn = new double[3];
        t.runAtTickTime(20, () -> {
            t.assertTrue(light.glow() == 0 && tilt(t, head) == 0, "both levers at 0: dark and straight, but " + light.glow() + " and " + tilt(t, head));
            lever(panel, t.absolutePos(head), true, 15);
            lever(panel, t.absolutePos(head), false, 4);
        });
        t.runAtTickTime(30, () -> {
            t.assertTrue(tilt(t, head) == 15, "without an angle of its own it goes all the way: " + tilt(t, head));
            glow[0] = light.glow();
            drawn[0] = light.brightness();
            lever(panel, t.absolutePos(head), true, 7);
            lever(panel, t.absolutePos(head), false, 9);
        });
        t.runAtTickTime(40, () -> {
            t.assertTrue(tilt(t, head) == 7, "lever at 7: " + tilt(t, head));
            drawn[1] = light.brightness();
            light.setAim(6);
            lever(panel, t.absolutePos(head), false, 15);
        });
        t.runAtTickTime(50, () -> {
            drawn[2] = light.brightness();
            System.out.printf("PANEL brightness at 4, 9 and 15: %.3f %.3f %.3f, tilt %d%n", drawn[0], drawn[1], drawn[2], tilt(t, head));
            t.assertTrue(glow[0] == 1 && light.glow() == 2 && drawn[0] < drawn[1] && drawn[1] < drawn[2], "the lever should dim it in steps");
            t.assertTrue(tilt(t, head) == 3, "half way to its own angle: " + tilt(t, head));
            // Saved and loaded: each lever still knows what it is for.
            var registries = level.registryAccess();
            var copy = (PanelBlockEntity) BlockEntity.loadStatic(panel.getBlockPos(), panel.getBlockState(), panel.saveWithFullMetadata(registries), registries);
            for (QuadrantSlot slot : QuadrantSlot.values())
                t.assertTrue(PanelLinks.get(copy, slot) == PanelLinks.get(panel, slot), "lost on " + slot);
            // Off the panel and into the hand it stays what it was.
            for (QuadrantSlot slot : QuadrantSlot.values())
                if (PanelLinks.get(panel, slot) == LightControl.TILT) {
                    t.assertTrue(panel.stackForSlot(slot).get(PowerGridCatenary.LIGHT_CONTROL) == LightControl.TILT, "the item forgets it");
                    panel.removePart(slot);
                    t.assertTrue(PanelLinks.get(panel, slot) == null, "the slot remembers it");
                }
        });
        t.runAtTickTime(70, () -> {
            t.assertTrue(tilt(t, head) == 6, "without the lever it has its own angle again: " + tilt(t, head));
            t.assertTrue(small.glow() == 0, "no power there");
            // A switch from before there was a choice is redstone.
            panel.removePart(third);
            panel.putPart(third, new SwitchPart(0, List.of(new PanelTarget(t.absolutePos(head))), 0, 0, 0, 0));
            t.assertTrue(PanelLinks.get(panel, third) == null, "no choice");
            for (QuadrantSlot slot : QuadrantSlot.values())
                if (panel.getPart(slot) instanceof LeverPart)
                    panel.removePart(slot);
        });
        t.runAtTickTime(90, () -> {
            t.assertTrue(light.glow() == 2, "without the lever it shines");
            panel.replacePart(third, new SwitchPart(15, List.of(new PanelTarget(t.absolutePos(head))), 0, 0, 0, 0));
        });
        t.runAtTickTime(110, () -> panel.replacePart(third, new SwitchPart(0, List.of(new PanelTarget(t.absolutePos(head))), 0, 0, 0, 0)));
        t.runAtTickTime(130, () -> {
            t.assertTrue(light.glow() == 0, "an old switch works as before");
            t.succeed();
        });
    }

    @GameTest(template = "line", timeoutTicks = 300, batch = "panel2")
    public static void pantograph(GameTestHelper t) {
        BlockPos panto = new BlockPos(5, 1, 1), floor = new BlockPos(10, 0, 1);
        t.setBlock(panto.below(), Blocks.STONE);
        t.setBlock(floor, Blocks.STONE);
        t.setBlock(panto, PowerGridCatenary.PANTOGRAPH.get());
        PantographBlockEntity be = t.getBlockEntity(panto);
        Player player = t.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ControlBlocks.GAUGE_SWITCH_ITEM.get()));
        t.assertTrue(!click(t, player, panto, t.absolutePos(panto).getBottomCenter().add(0, .25, 0), Direction.UP).isCanceled(), "the menu should leave the switch alone");
        var bound = player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(t.absolutePos(panto).getCenter(), Direction.UP, t.absolutePos(panto), false)));
        t.assertTrue(bound.consumesAction() && t.getLevel().getBlockState(t.absolutePos(panto.above())).isAir(), "it does not link to a pantograph");
        QuadrantSlot slot = put(t, player, floor, .5, .5);
        PanelBlockEntity panel = t.getBlockEntity(floor.above());
        t.assertTrue(panel.getPart(slot) instanceof SwitchPart part && part.links().equals(List.of(new PanelTarget(t.absolutePos(panto)))), "not linked");
        Runnable toggle = () -> panel.getPart(slot).use(panel, slot, player);
        t.runAtTickTime(40, () -> {
            t.assertTrue(!be.isUp() && be.height(1) < .6, "switched off: down");
            be.toggle(player);
            t.assertTrue(!be.isUp(), "the switch comes before the hand");
            be.setInverted(true);
            toggle.run();
        });
        t.runAtTickTime(44, () -> t.assertTrue(be.isUp(), "switched on: up at once, whatever redstone does"));
        t.runAtTickTime(90, () -> {
            t.assertTrue(be.height(1) > 3, "up at " + be.height(1));
            be.setInverted(false);
            panel.removePart(slot);
        });
        t.runAtTickTime(110, () -> {
            t.assertTrue(be.isUp(), "without the switch it stays up");
            be.toggle(player);
            t.assertTrue(!be.isUp(), "and the hand works again");
            panel(t, floor.above(), slot, new ButtonPart(0, List.of(new PanelTarget(t.absolutePos(panto))), 0, 0, 0, 0));
        });
        t.runAtTickTime(120, () -> {
            PanelBlockEntity again = t.getBlockEntity(floor.above());
            t.assertTrue(!be.isUp(), "a button does nothing until it is pressed");
            again.getPart(slot).use(again, slot, player);
        });
        t.runAtTickTime(160, () -> {
            PanelBlockEntity again = t.getBlockEntity(floor.above());
            t.assertTrue(be.isUp(), "pressed once: up, and it stays up");
            again.getPart(slot).use(again, slot, player);
        });
        t.runAtTickTime(200, () -> {
            t.assertTrue(!be.isUp(), "pressed again: down");
            t.succeed();
        });
    }

    private static void panel(GameTestHelper t, BlockPos pos, QuadrantSlot slot, com.lycoris.loconautics.content.controls.panel.PanelPart part) {
        if (!(t.getLevel().getBlockEntity(t.absolutePos(pos)) instanceof PanelBlockEntity))
            t.setBlock(pos, ControlBlocks.LOCOMOTIVE_GAUGE.get());
        ((PanelBlockEntity) t.getBlockEntity(pos)).putPart(slot, part);
    }

    private static ValueSettingsBehaviour hit(GameTestHelper t, BlockPos pos, Vec3 at) {
        SmartBlockEntity be = t.getBlockEntity(pos);
        ValueSettingsBehaviour found = null;
        for (var behaviour : be.getAllBehaviours())
            if (behaviour instanceof ValueSettingsBehaviour menu && menu.isActive() && menu.testHit(at)) {
                t.assertTrue(found == null, "two menus at once");
                found = menu;
            }
        return found;
    }

    /** Holding anywhere on a block is for one menu, and every value can be picked. */
    @GameTest(template = "line", batch = "panel")
    public static void menus(GameTestHelper t) {
        Player player = t.makeMockPlayer(GameType.SURVIVAL);
        BlockPos arm = new BlockPos(30, 4, 4), head = new BlockPos(34, 2, 4), marker = new BlockPos(36, 2, 4), panto = new BlockPos(38, 2, 4);
        t.setBlock(arm, PowerGridCatenary.CANTILEVER.get().defaultBlockState());
        t.setBlock(panto, PowerGridCatenary.PANTOGRAPH.get());
        for (Direction facing : Direction.values()) {
            t.setBlock(head, PowerGridCatenary.HEADLIGHT.get().defaultBlockState().setValue(TrainLightBlock.FACING, facing));
            t.setBlock(marker, PowerGridCatenary.MARKER_LIGHT.get().defaultBlockState().setValue(TrainLightBlock.FACING, facing));
            var seen = new java.util.HashSet<Integer>();
            for (BlockPos pos : new BlockPos[]{head, marker, arm, panto}) {
                seen.clear();
                for (double x = .05; x < 1; x += .1)
                    for (double y = .05; y < 1; y += .1) {
                        Vec3 at = Vec3.atLowerCornerOf(t.absolutePos(pos)).add(facing.getAxis() == Direction.Axis.X ? .5 : x, facing.getAxis() == Direction.Axis.Y ? .5 : y,
                                facing.getAxis() == Direction.Axis.X ? x : facing.getAxis() == Direction.Axis.Y ? y : .5);
                        var menu = hit(t, pos, at);
                        t.assertTrue(menu != null, "no menu there");
                        seen.add(menu.netId());
                    }
                int want = (pos == arm || pos == head) && facing.getAxis().isHorizontal() ? 2 : 1;
                t.assertTrue(seen.size() == want, t.getBlockState(pos) + " has menus " + seen);
            }
        }
        for (BlockPos pos : new BlockPos[]{arm, head, marker, panto})
            for (var behaviour : ((SmartBlockEntity) t.getBlockEntity(pos)).getAllBehaviours())
                if (behaviour instanceof ValueSettingsBehaviour menu && menu.isActive()) {
                    var board = menu.createBoard(player, null);
                    for (int value = board.maxValue(); value >= 0; value--) {
                        var chosen = new ValueSettingsBehaviour.ValueSettings(0, value);
                        menu.setValueSettings(player, chosen, false);
                        t.assertTrue(menu.getValueSettings().equals(chosen), "picked " + value + " but got " + menu.getValueSettings());
                        System.out.println("MENU " + behaviour.getType().getName() + " " + value + ": " + board.formatter().format(chosen).getString());
                    }
                }
        t.assertTrue(t.getBlockState(arm).getValue(CantileverBlock.REACH) == 1 && t.getBlockState(arm).getValue(CantileverBlock.TURN) == 0, "the arm " + t.getBlockState(arm));
        // Things with a use of their own get through, an empty hand does not.
        for (ItemStack stack : new ItemStack[]{new ItemStack(Items.RED_DYE), com.simibubi.create.AllItems.WRENCH.asStack(), new ItemStack(Blocks.STONE), ItemStack.EMPTY, new ItemStack(Items.IRON_PICKAXE)}) {
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            boolean taken = click(t, player, panto, t.absolutePos(panto).getBottomCenter().add(0, .25, 0), Direction.UP).isCanceled();
            t.assertTrue(taken == (stack.isEmpty() || stack.is(Items.IRON_PICKAXE)), stack + " taken: " + taken);
        }
        t.succeed();
    }
}
