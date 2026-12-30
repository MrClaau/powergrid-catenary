package com.clau.catenary.test;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.balise.BaliseBlockEntity;
import com.clau.catenary.balise.Telegram;
import com.clau.catenary.signal.Aspect;
import com.clau.catenary.signal.LeuBlockEntity;
import com.clau.catenary.signal.LineSignalBlockEntity;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.trains.signal.SignalBlockEntity;
import com.simibubi.create.content.trains.track.TrackBlock;
import com.simibubi.create.content.trains.track.TrackShape;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.patryk3211.powergrid.collections.ModdedBlocks;
import org.patryk3211.powergrid.collections.ModdedItems;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.creative.CreativeSourceBlockEntity;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;
import org.patryk3211.powergrid.electricity.wire.HangingWireEntity;

import java.util.List;

@GameTestHolder(PowerGridCatenary.ID)
@PrefixGameTestTemplate(false)
public class SignalTests {
    private static final int TRACK_Z = 4;

    private static BlockPos source(GameTestHelper t, BlockPos pos, float volts) {
        t.setBlock(pos, ModdedBlocks.CREATIVE_VOLTAGE_SOURCE.get());
        ((CreativeSourceBlockEntity) t.getBlockEntity(pos)).setValue(volts);
        return pos;
    }

    private static void volts(GameTestHelper t, BlockPos source, float volts) {
        ((CreativeSourceBlockEntity) t.getBlockEntity(source)).setValue(volts);
    }

    private static void wire(GameTestHelper t, BlockPos a, int ta, BlockPos b, int tb, ItemStack stack) {
        t.getLevel().addFreshEntity(HangingWireEntity.create(t.getLevel(), new BlockWireEndpoint(t.absolutePos(a), ta),
                new BlockWireEndpoint(t.absolutePos(b), tb), stack, null));
    }

    private static void power(GameTestHelper t, BlockPos source, BlockPos load) {
        wire(t, source, 0, load, 0, new ItemStack(ModdedItems.WIRE.get(), 4));
        wire(t, source, 1, load, 1, new ItemStack(ModdedItems.WIRE.get(), 4));
    }

    private static void control(GameTestHelper t, BlockPos a, int ta, BlockPos b, int tb) {
        wire(t, a, ta, b, tb, new ItemStack(PowerGridCatenary.CONTROL_CABLE.get(), 8));
    }

    /** Aims something of Create's kind at the track beside it, as its item does when it is placed. */
    private static void aim(GameTestHelper t, BlockPos pos, BlockPos track) {
        BlockEntity be = t.getBlockEntity(pos);
        CompoundTag tag = be.saveWithoutMetadata(t.getLevel().registryAccess());
        tag.put("TargetTrack", NbtUtils.writeBlockPos(track.subtract(pos)));
        tag.putBoolean("TargetDirection", true);
        be.loadWithComponents(tag, t.getLevel().registryAccess());
    }

    private static ItemStack craft(GameTestHelper t, int width, int height, List<ItemStack> items) {
        var level = t.getLevel();
        var input = CraftingInput.of(width, height, items);
        return level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level)
                .map(r -> r.value().assemble(input, level.registryAccess())).orElse(ItemStack.EMPTY);
    }

    /**
     * Two light signals on two train signals of Create along a track, joined by a control cable, a LEU behind the first
     * one with a switchable balise, and a fixed balise. The first one warns of the second when that one goes dark, and
     * the balise follows; without power for the LEU it falls back to its default message.
     */
    @GameTest(template = "line", timeoutTicks = 240, batch = "signalling")
    public static void lineSignals(GameTestHelper t) {
        ItemStack kelp = new ItemStack(Items.DRIED_KELP), copper = new ItemStack(ModdedItems.INSULATED_COPPER_WIRE.get()), none = ItemStack.EMPTY;
        var cable = craft(t, 3, 1, List.of(kelp, copper, kelp));
        t.assertTrue(cable.is(PowerGridCatenary.CONTROL_CABLE.get()) && cable.getCount() == 4, "control cable: " + cable);
        ItemStack sheet = AllItems.IRON_SHEET.asStack();
        var signal = craft(t, 3, 3, List.of(sheet, new ItemStack(Items.RED_STAINED_GLASS), sheet, sheet, new ItemStack(Items.YELLOW_STAINED_GLASS), sheet,
                sheet, new ItemStack(Items.LIME_STAINED_GLASS), sheet));
        t.assertTrue(signal.is(PowerGridCatenary.LINE_SIGNAL.get().asItem()), "signal: " + signal);
        var fixed = craft(t, 3, 2, List.of(sheet, new ItemStack(Items.YELLOW_DYE), sheet, none, AllItems.COPPER_SHEET.asStack(), none));
        t.assertTrue(fixed.is(PowerGridCatenary.FIXED_BALISE.get().asItem()) && fixed.getCount() == 2, "fixed balise: " + fixed);
        var switchable = craft(t, 2, 1, List.of(fixed.copyWithCount(1), AllItems.ELECTRON_TUBE.asStack()));
        t.assertTrue(switchable.is(PowerGridCatenary.SWITCHABLE_BALISE.get().asItem()), "switchable balise: " + switchable);

        for (int x = 0; x < 46; x++) {
            t.setBlock(x, 0, TRACK_Z, Blocks.STONE);
            t.setBlock(new BlockPos(x, 1, TRACK_Z), AllBlocks.TRACK.get().defaultBlockState().setValue(TrackBlock.SHAPE, TrackShape.XO));
        }
        BlockPos first = new BlockPos(12, 1, 6), second = new BlockPos(32, 1, 6);
        var facing = HorizontalElectricBlock.HORIZONTAL_FACING;
        BlockPos headA = first, headB = second;
        for (BlockPos at : List.of(headA, headB))
            t.setBlock(at, PowerGridCatenary.LINE_SIGNAL.get().defaultBlockState().setValue(facing, Direction.WEST));
        BlockPos leu = new BlockPos(9, 1, 7), balise = new BlockPos(9, 1, 6), speed = new BlockPos(20, 1, 6);
        t.setBlock(leu, PowerGridCatenary.LEU.get().defaultBlockState().setValue(facing, Direction.WEST));
        t.setBlock(balise, PowerGridCatenary.SWITCHABLE_BALISE.get().defaultBlockState().setValue(facing, Direction.WEST));
        t.setBlock(speed, PowerGridCatenary.FIXED_BALISE.get().defaultBlockState().setValue(facing, Direction.WEST));
        t.runAfterDelay(2, () -> {
            aim(t, first, new BlockPos(first.getX(), 1, TRACK_Z));
            aim(t, second, new BlockPos(second.getX(), 1, TRACK_Z));
            aim(t, balise, new BlockPos(balise.getX(), 1, TRACK_Z));
            aim(t, speed, new BlockPos(speed.getX(), 1, TRACK_Z));
        });

        BlockPos supplyA = source(t, new BlockPos(5, 1, 8), 120), supplyB = source(t, new BlockPos(36, 1, 8), 120);
        power(t, supplyA, headA);
        power(t, supplyA, leu);
        power(t, supplyB, headB);
        control(t, headB, 3, headA, 2);
        control(t, headA, 3, leu, 2);
        control(t, leu, 2, balise, 0);

        // A wire for power does not go on a control terminal, nor a control cable on one for power. Looking west, the
        // input of the model, which looks north, is turned to the south-east.
        var player = t.makeMockPlayer(GameType.SURVIVAL);
        var block = PowerGridCatenary.LINE_SIGNAL.get();
        var state = t.getBlockState(headA);
        Vec3 input = Vec3.atLowerCornerOf(t.absolutePos(headA)).add(block.terminal(state, 2).getOrigin()),
                plus = Vec3.atLowerCornerOf(t.absolutePos(headA)).add(block.terminal(state, 0).getOrigin());
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModdedItems.WIRE.get(), 4));
        var refused = block.onWire(t.getBlockState(headA), new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(input, Direction.UP, t.absolutePos(headA), false)));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(PowerGridCatenary.CONTROL_CABLE.get(), 4));
        var alsoRefused = block.onWire(t.getBlockState(headA), new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(plus, Direction.UP, t.absolutePos(headA), false)));
        t.assertTrue(refused == InteractionResult.FAIL && alsoRefused == InteractionResult.FAIL, "wires on the wrong terminals: " + refused + ", " + alsoRefused);

        t.runAtTickTime(80, () -> {
            report(t, "both powered", headA, headB, leu, balise, speed, second);
            t.assertTrue(aspect(t, headB) == Aspect.CLEAR && aspect(t, headA) == Aspect.CLEAR, "both clear");
            t.assertTrue(telegram(t, balise).kind() == Telegram.Kind.CLEAR, "the balise gives " + telegram(t, balise));
            t.assertTrue(telegram(t, speed).equals(new Telegram(Telegram.Kind.SPEED, 80)), "the fixed balise on the track gives " + telegram(t, speed));
            volts(t, supplyB, 0);
        });
        t.runAtTickTime(140, () -> {
            report(t, "second one dark", headA, headB, leu, balise, speed, second);
            t.assertTrue(aspect(t, headB) == Aspect.OFF, "the second one is not dark");
            t.assertTrue(trackState(t, second) == SignalBlockEntity.SignalState.RED, "the dark signal does not hold the trains");
            t.assertTrue(t.getBlockState(second.above()).is(PowerGridCatenary.LINE_SIGNAL_HEAD.get()), "no head on the signal");
            t.assertTrue(aspect(t, headA) == Aspect.CAUTION, "the first one does not warn");
            t.assertTrue(telegram(t, balise).kind() == Telegram.Kind.CAUTION, "the balise gives " + telegram(t, balise));
            volts(t, supplyA, 0);
        });
        t.runAtTickTime(200, () -> {
            report(t, "no power at all", headA, headB, leu, balise, speed, second);
            t.assertTrue(aspect(t, headA) == Aspect.OFF, "the first one is not dark");
            t.assertTrue(telegram(t, balise).kind() == Telegram.Kind.DEFAULT, "without a LEU the balise gives " + telegram(t, balise));
            t.succeed();
        });
    }

    /** What Create makes of the block of track behind it, as trains see it. */
    private static SignalBlockEntity.SignalState trackState(GameTestHelper t, BlockPos pos) {
        var point = ((LineSignalBlockEntity) t.getBlockEntity(pos)).edgePoint.getEdgePoint();
        return point == null ? null : point.getStateFor(t.absolutePos(pos));
    }

    private static Aspect aspect(GameTestHelper t, BlockPos pos) {
        return ((LineSignalBlockEntity) t.getBlockEntity(pos)).aspect();
    }

    /** What trains find on the track, not only what the block says. */
    private static Telegram telegram(GameTestHelper t, BlockPos pos) {
        var point = ((BaliseBlockEntity) t.getBlockEntity(pos)).edgePoint.getEdgePoint();
        return point == null ? null : point.telegram;
    }

    private static void report(GameTestHelper t, String when, BlockPos a, BlockPos b, BlockPos leu, BlockPos balise, BlockPos speed, BlockPos train) {
        LineSignalBlockEntity sa = t.getBlockEntity(a), sb = t.getBlockEntity(b);
        LeuBlockEntity unit = t.getBlockEntity(leu);
        System.out.printf("SIGNALS %s: A %s (%.0f V), B %s (%.0f V), track B %s, LEU %s, balise %s, fixed %s%n", when,
                sa.aspect(), sa.voltage(), sb.aspect(), sb.voltage(), trackState(t, train),
                unit.telegram(), telegram(t, balise), telegram(t, speed));
    }
}
