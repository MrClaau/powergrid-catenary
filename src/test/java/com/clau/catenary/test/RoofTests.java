package com.clau.catenary.test;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.transformer.RoofPart;
import com.clau.catenary.transformer.RoofTransformerBlock;
import com.clau.catenary.transformer.RoofTransformerBlockEntity;
import com.lycoris.loconautics.content.controls.ControlBlocks;
import com.lycoris.loconautics.content.controls.panelgauge.GaugeBlockItem;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.patryk3211.powergrid.collections.ModdedBlocks;
import org.patryk3211.powergrid.collections.ModdedDataComponents;
import org.patryk3211.powergrid.collections.ModdedItems;
import org.patryk3211.powergrid.electricity.GlobalElectricNetworks;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.creative.CreativeSourceBlockEntity;
import org.patryk3211.powergrid.electricity.resistor.ResistorBlockEntity;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;
import org.patryk3211.powergrid.electricity.wire.WireConnection;

import java.util.List;

/** The roof transformer of three blocks. */
@GameTestHolder(PowerGridCatenary.ID)
@PrefixGameTestTemplate(false)
public class RoofTests {
    private static final float WIRE = 0.02f;

    private static BlockState state(GameTestHelper t, BlockPos pos) {
        return t.getLevel().getBlockState(t.absolutePos(pos));
    }

    private static boolean roof(GameTestHelper t, BlockPos pos) {
        return state(t, pos).is(PowerGridCatenary.ROOF_TRANSFORMER.get());
    }

    private static UseOnContext click(Player player, BlockPos at, Vec3 where) {
        return new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(where, Direction.UP, at, false));
    }

    private static boolean place(GameTestHelper t, Player player, BlockPos pos, Direction facing) {
        player.setYRot(facing.toYRot());
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(PowerGridCatenary.ROOF_TRANSFORMER.get()));
        BlockPos floor = t.absolutePos(pos.below());
        return player.getMainHandItem().useOn(click(player, floor, floor.getCenter().add(0, .5, 0))).consumesAction();
    }

    private static void join(GameTestHelper t, BlockPos a, int ta, BlockPos b, int tb) {
        GlobalElectricNetworks.makeSimpleConnection(t.getLevel(), new BlockWireEndpoint(t.absolutePos(a), ta), new BlockWireEndpoint(t.absolutePos(b), tb), WIRE);
    }

    private static double volts(GameTestHelper t, BlockPos pos, int a, int b) {
        return Math.abs(new BlockWireEndpoint(t.absolutePos(pos), a).getNode(t.getLevel()).getVoltage()
                - new BlockWireEndpoint(t.absolutePos(pos), b).getNode(t.getLevel()).getVoltage());
    }

    private static int dropped(GameTestHelper t, BlockPos near, net.minecraft.world.item.Item item) {
        return t.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(t.absolutePos(near)).inflate(3.4)).stream()
                .filter(e -> e.getItem().is(item)).mapToInt(e -> e.getItem().getCount()).sum();
    }

    private static void wind(GameTestHelper t, Player player, BlockPos from, int a, BlockPos to, int b, int turns) {
        var level = t.getLevel();
        player.getInventory().clearContent();
        for (int i = 0; i < 4; i++)
            player.getInventory().add(new ItemStack(ModdedItems.WIRE.get(), 64));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModdedItems.WIRE.get(), 64));
        BlockPos first = t.absolutePos(from), second = t.absolutePos(to);
        var block = PowerGridCatenary.ROOF_TRANSFORMER.get();
        t.assertTrue(block.onWire(level.getBlockState(first), click(player, first, new BlockWireEndpoint(first, a).getExactPosition(level))).consumesAction(), "terminal " + a);
        player.getMainHandItem().set(ModdedDataComponents.CONNECTION_DATA.get(), WireConnection.of(first, turns, new BlockWireEndpoint(first, a)));
        t.assertTrue(block.onWire(level.getBlockState(second), click(player, second, new BlockWireEndpoint(second, b).getExactPosition(level))).consumesAction(), "winding to " + b);
    }

    private static final BlockPos[] SOURCES = new BlockPos[5];

    @GameTest(template = "line", timeoutTicks = 300, batch = "rooflong")
    public static void rooflong(GameTestHelper t) {
        var level = t.getLevel();
        for (int x = 0; x < 46; x++)
            for (int z = 0; z < 9; z++)
                t.setBlock(x, 0, z, Blocks.STONE);
        Player player = t.makeMockPlayer(GameType.SURVIVAL);
        BlockPos[] boxes = new BlockPos[5];
        Direction[] faces = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST, Direction.NORTH};
        for (int i = 0; i < 5; i++) {
            BlockPos box = boxes[i] = new BlockPos(4 + 9 * i, 2, 4);
            Direction facing = faces[i];
            // On a roof, with a hole under the middle.
            for (int k = -1; k <= 1; k++)
                t.setBlock(box.relative(facing, k).below(), Blocks.IRON_BLOCK);
            t.assertTrue(place(t, player, box, facing), "it should be placed");
            t.setBlock(box.below(), Blocks.AIR);
            BlockPos front = box.relative(facing), rear = box.relative(facing, -1);
            for (BlockPos pos : new BlockPos[]{box, front, rear})
                t.assertTrue(roof(t, pos) && state(t, pos).getValue(HorizontalElectricBlock.HORIZONTAL_FACING) == facing, "a part is missing " + facing);
            t.assertTrue(state(t, front).getValue(RoofTransformerBlock.PART) == RoofPart.FRONT && state(t, rear).getValue(RoofTransformerBlock.PART) == RoofPart.REAR
                    && state(t, box).getValue(RoofTransformerBlock.PART) == RoofPart.MIDDLE, "parts " + facing);
            t.assertTrue(level.getBlockEntity(t.absolutePos(front)) == null && level.getBlockEntity(t.absolutePos(box)) instanceof RoofTransformerBlockEntity, "only the middle has data");
            t.assertTrue(ItemRequirement.of(state(t, front), null).getRequiredItems().isEmpty()
                    && ItemRequirement.of(state(t, box), level.getBlockEntity(t.absolutePos(box))).getRequiredItems().size() == 1, "a schematic should ask for one");
            // High side at the front; the low one half the times from below.
            wind(t, player, front, 0, front, 1, 216);
            if (i % 2 == 0)
                wind(t, player, rear, 2, rear, 3, 18);
            else
                wind(t, player, box, 2, box, 3, 18);
            boolean reverse = i == 4;
            BlockPos source = SOURCES[i] = box.offset(3, -1, reverse ? 2 : -2), above = box.offset(3, -1, 0), below = box.offset(3, -1, reverse ? -2 : 2);
            t.setBlock(source, ModdedBlocks.CREATIVE_VOLTAGE_SOURCE.get());
            ((CreativeSourceBlockEntity) t.getBlockEntity(source)).setValue(reverse ? 250 : 3000);
            for (BlockPos load : new BlockPos[]{above, below}) {
                t.setBlock(load, ModdedBlocks.CREATIVE_RESISTOR.get());
                ((ResistorBlockEntity) t.getBlockEntity(load)).setValue(reverse ? 3600 : 50);
            }
            for (int k = 0; k < 2; k++) {
                join(t, source, k, reverse ? box : front, reverse ? k + 2 : k);
                join(t, reverse ? front : rear, reverse ? k : k + 2, above, k);
                join(t, reverse ? front : box, reverse ? k : k + 2, below, k);
            }
            t.assertTrue(!state(t, box).getValue(RoofTransformerBlock.SPINNING), "the fans should wait for the power");
            // The gauge binds on any of the blocks.
            for (BlockPos pos : new BlockPos[]{front, rear}) {
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ControlBlocks.LOCOMOTIVE_GAUGE_ITEM.get()));
                var event = new PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, t.absolutePos(pos),
                        new BlockHitResult(t.absolutePos(pos).getCenter(), Direction.UP, t.absolutePos(pos), false));
                NeoForge.EVENT_BUS.post(event);
                t.assertTrue(event.isCanceled() && t.absolutePos(box).equals(GaugeBlockItem.boundFirebox(player.getMainHandItem())), "the gauge should bind to the middle");
            }
        }
        // No room: a wall in front and behind.
        BlockPos tight = new BlockPos(8, 1, 7);
        t.setBlock(tight.east(), Blocks.STONE);
        t.setBlock(tight.west(), Blocks.STONE);
        t.assertTrue(!place(t, player, tight, Direction.EAST) && !roof(t, tight), "it does not fit");
        // Room to one side only.
        t.setBlock(tight.east(), Blocks.AIR);
        t.assertTrue(place(t, player, tight, Direction.EAST) && state(t, tight).getValue(RoofTransformerBlock.PART) == RoofPart.REAR && roof(t, tight.east(2)), "it should move over");
        player.getInventory().clearContent();

        // One from 0.7.0: no part in what was saved.
        CompoundTag old = new CompoundTag(), props = new CompoundTag();
        old.putString("Name", "powergrid_catenary:roof_transformer");
        props.putString("facing", "east");
        old.put("Properties", props);
        BlockState legacy = NbtUtils.readBlockState(level.registryAccess().lookupOrThrow(Registries.BLOCK), old);
        t.assertTrue(legacy.getValue(RoofTransformerBlock.PART) == RoofPart.SINGLE && legacy.getValue(HorizontalElectricBlock.HORIZONTAL_FACING) == Direction.EAST, "an old one stays as it was");
        t.assertTrue(BlockState.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, old).getOrThrow().equals(legacy), "also in a chunk");

        t.runAtTickTime(60, () -> {
            for (int i = 0; i < 5; i++) {
                Direction facing = faces[i];
                BlockPos box = boxes[i], rear = box.relative(facing, -1), front = box.relative(facing);
                double up = volts(t, rear, 2, 3), under = volts(t, box, 2, 3), high = volts(t, front, 0, 1);
                System.out.printf("LONG %s high=%.1f V top=%.2f V under=%.2f V%n", facing, high, up, under);
                t.assertTrue(Math.abs(high / 3000 - 1) < .02 && Math.abs(under / 250 - 1) < .02 && up == under, "voltages");
                for (BlockPos pos : new BlockPos[]{box, front, rear})
                    t.assertTrue(state(t, pos).getValue(RoofTransformerBlock.SPINNING), "the fans should turn, " + facing);
                ((CreativeSourceBlockEntity) t.getBlockEntity(SOURCES[i])).setValue(0);
            }
        });
        t.runAtTickTime(160, () -> {
            for (int i = 0; i < 5; i++)
                for (int k = -1; k <= 1; k++)
                    t.assertTrue(!state(t, boxes[i].relative(faces[i], k)).getValue(RoofTransformerBlock.SPINNING), "the fans should stop");
            // Breaking any part takes all of it and gives it back once, with its wire.
            for (int i = 0; i < 4; i++) {
                BlockPos hit = boxes[i].relative(faces[i], i == 3 ? 0 : i - 1);
                if (i == 2) {
                    player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    player.getInventory().clearContent();
                    var block = PowerGridCatenary.ROOF_TRANSFORMER.get();
                    block.onSneakWrenched(state(t, hit), click(player, t.absolutePos(hit), t.absolutePos(hit).getCenter()));
                } else {
                    ServerPlayer miner = net.neoforged.neoforge.common.util.FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "miner"));
                    miner.setGameMode(i == 3 ? GameType.CREATIVE : GameType.SURVIVAL);
                    miner.teleportTo(t.absolutePos(hit).getX(), t.absolutePos(hit).getY() + 30, t.absolutePos(hit).getZ());
                    miner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
                    t.assertTrue(miner.gameMode.destroyBlock(t.absolutePos(hit)), "it should break");
                    
                }
            }
            // In creative, by one end.
            ServerPlayer builder = net.neoforged.neoforge.common.util.FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "miner"));
            builder.setGameMode(GameType.CREATIVE);
            builder.gameMode.destroyBlock(t.absolutePos(boxes[4].relative(faces[4])));
            
        });
        t.runAtTickTime(170, () -> {
            for (int i = 0; i < 5; i++) {
                for (int k = -1; k <= 1; k++)
                    t.assertTrue(!roof(t, boxes[i].relative(faces[i], k)), "it should be gone, " + i);
                boolean wrench = i == 2;
                int items = wrench ? player.getInventory().countItem(PowerGridCatenary.ROOF_TRANSFORMER.asItem()) : dropped(t, boxes[i], PowerGridCatenary.ROOF_TRANSFORMER.asItem());
                int wire = wrench ? player.getInventory().countItem(ModdedItems.WIRE.get()) : dropped(t, boxes[i], ModdedItems.WIRE.get());
                System.out.println("LONG broken " + i + ": " + items + " and " + wire + " wire");
                t.assertTrue(i > 2 ? items == 0 && wire == 0 : items == 1 && wire == 234, "what it gives back, " + i + ": " + items + " and " + wire);
            }
            t.succeed();
        });
    }

    /** How much it takes before it burns, with 18 turns on the side of the motor. */
    @GameTest(template = "line", timeoutTicks = 2500, batch = "rooflimit")
    public static void rooflimit(GameTestHelper t) {
        if (!Boolean.getBoolean("catenary.limit")) {
            t.succeed();
            return;
        }
        int[] amps = {140, 150, 160, 170, 180, 190, 200, 210};
        int[] turns = {18, 20};
        BlockPos[][] boxes = new BlockPos[2][amps.length];
        double[][] most = new double[2][amps.length];
        for (int j = 0; j < 2; j++)
            for (int i = 0; i < amps.length; i++) {
                BlockPos box = boxes[j][i] = new BlockPos(2 + 5 * i, 1 + 4 * j, 4), source = box.offset(2, 0, -2), load = box.offset(2, 0, 2);
                BlockState middle = PowerGridCatenary.ROOF_TRANSFORMER.get().defaultBlockState().setValue(RoofTransformerBlock.PART, RoofPart.MIDDLE);
                RoofTransformerBlock.fill(t.getLevel(), t.absolutePos(box), middle);
                RoofTransformerBlockEntity be = t.getBlockEntity(box);
                be.makePrimary(0, 1, turns[j] * 12 > 222 ? 220 : turns[j] * 12, ModdedItems.WIRE.get());
                be.makeSecondary(2, 3, turns[j], ModdedItems.WIRE.get());
                t.setBlock(source, ModdedBlocks.CREATIVE_VOLTAGE_SOURCE.get());
                ((CreativeSourceBlockEntity) t.getBlockEntity(source)).setValue(j == 0 ? 3000 : 2750);
                t.setBlock(load, ModdedBlocks.CREATIVE_RESISTOR.get());
                ((ResistorBlockEntity) t.getBlockEntity(load)).setValue(250f / amps[i]);
                for (int k = 0; k < 2; k++) {
                    GlobalElectricNetworks.makeSimpleConnection(t.getLevel(), new BlockWireEndpoint(t.absolutePos(source), k), new BlockWireEndpoint(t.absolutePos(box), k), .001f);
                    GlobalElectricNetworks.makeSimpleConnection(t.getLevel(), new BlockWireEndpoint(t.absolutePos(box), k + 2), new BlockWireEndpoint(t.absolutePos(load), k), .001f);
                }
            }
        t.onEachTick(() -> {
            for (int j = 0; j < 2; j++)
                for (int i = 0; i < amps.length; i++)
                    if (roof(t, boxes[j][i]) && t.getTick() > 20 && t.getTick() % 10 == 0)
                        most[j][i] = volts(t, boxes[j][i], 2, 3) / (250f / amps[i]);
        });
        t.runAtTickTime(2400, () -> {
            for (int j = 0; j < 2; j++)
                for (int i = 0; i < amps.length; i++)
                    System.out.printf("LIMIT %d turns %.0f A %s%n", turns[j], most[j][i], roof(t, boxes[j][i])
                            ? ((RoofTransformerBlockEntity) t.getBlockEntity(boxes[j][i])).temperatureText() : "burnt");
            t.succeed();
        });
    }
}
