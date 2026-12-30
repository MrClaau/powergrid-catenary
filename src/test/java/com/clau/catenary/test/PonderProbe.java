package com.clau.catenary.test;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.interlocking.PointMachineBlockEntity;
import com.simibubi.create.content.trains.track.TrackShape;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Not a test: with the folder to write to in CATENARY_PROBE, it builds what the scenes of the ponders are made of, as
 * the game itself leaves it, and writes it down for {@code tools/ponder}. Without that it does nothing.
 */
@GameTestHolder(PowerGridCatenary.ID)
@PrefixGameTestTemplate(false)
public class PonderProbe {
    private static final String[] STATES = {"create:metal_girder", "create:small_bogey", "create:railway_casing", "create:track", "create:andesite_casing",
            "create:train_controls", "minecraft:lever", "minecraft:redstone_wire", "powergrid:creative_voltage_source", "powergrid:heavy_connector"};

    @GameTest(template = "curve", timeoutTicks = 300, batch = "ponderprobe")
    public static void probe(GameTestHelper t) {
        String out = System.getenv("CATENARY_PROBE");
        if (out == null || out.isEmpty()) {
            t.succeed();
            return;
        }
        var level = t.getLevel();
        for (int x = 0; x < 48; x++)
            for (int z = 0; z < 48; z++)
                t.setBlock(x, 0, z, Blocks.STONE);
        for (String id : STATES)
            System.out.println("PROBE default " + BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(id)).map(b -> b.defaultBlockState().toString()).orElse(id + " is not here"));
        BuiltInRegistries.BLOCK.keySet().stream().filter(k -> k.getNamespace().equals(PowerGridCatenary.ID)).sorted()
                .forEach(k -> System.out.println("PROBE default " + BuiltInRegistries.BLOCK.get(k).defaultBlockState()));

        var player = t.makeMockPlayer(GameType.CREATIVE);
        var line = new CurveLine(level, player);
        line.trackId = "powergrid_catenary:railway_track";
        Vec3 east = new Vec3(1, 0, 0);

        // A turnout small enough for a scene: the trunk along x, and the branch off to a track four blocks north.
        BlockPos origin = t.absolutePos(new BlockPos(1, 0, 2));
        BlockPos start = origin.offset(0, 1, 9), fork = start.east(2);
        line.track(start, 1, 0, 20, TrackShape.XO);
        int[] along = {0};
        for (int tries : new int[]{12, 13, 14, 15, 16, 18, 20, 24}) {
            BlockPos end = fork.offset(tries, 0, -4);
            line.track(end, 1, 0, 3, TrackShape.XO);
            try {
                line.curve(fork, east, end, east, true);
                along[0] = tries;
                break;
            } catch (IllegalStateException e) {
                System.out.println("PROBE turnout: " + tries + " along is not laid: " + e.getMessage());
                for (int i = 0; i < 3; i++)
                    level.setBlockAndUpdate(end.east(i), Blocks.AIR.defaultBlockState());
            }
        }
        BlockPos machine = fork.offset(-1, 0, 2);
        level.setBlockAndUpdate(machine, PowerGridCatenary.POINT_MACHINE.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST));

        // A girder with a signal on it, a bogey on a track, and a post of the catenary with its arm, to read their states.
        BlockPos post = origin.offset(4, 1, 20);
        for (int y = 0; y < 3; y++)
            level.setBlockAndUpdate(post.above(y), com.simibubi.create.AllBlocks.METAL_GIRDER.getDefaultState());
        level.setBlockAndUpdate(post.above().west(), PowerGridCatenary.LINE_SIGNAL.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST));
        BlockPos rails = origin.offset(0, 1, 30);
        line.track(rails, 1, 0, 24, TrackShape.XO);
        level.setBlockAndUpdate(rails.offset(3, 1, 0), com.simibubi.create.AllBlocks.SMALL_BOGEY.getDefaultState());
        var points = CurveLine.straight(Vec3.atBottomCenterOf(rails.east(8)), Vec3.atBottomCenterOf(rails.east(20)));
        var arms = line.hang(points, 12, true, 5, null);
        var other = line.arm(points, 0, false, 5);

        t.runAfterDelay(4, () -> edit(t, machine, tag -> {
            tag.put("TargetTrack", NbtUtils.writeBlockPos(new BlockPos(0, 0, -2)));
            tag.putBoolean("TargetDirection", true);
        }));
        t.runAtTickTime(80, () -> {
            try {
                Path dir = Path.of(out);
                Files.createDirectories(dir);
                var registries = level.registryAccess();
                CompoundTag all = new CompoundTag();
                all.put("Origin", NbtUtils.writeBlockPos(origin));
                all.put("Machine", NbtUtils.writeBlockPos(machine));
                all.putInt("Along", along[0]);
                if (level.getBlockEntity(machine) instanceof PointMachineBlockEntity be) {
                    all.put("Client", be.getUpdateTag(registries));
                    all.put("Full", be.saveWithFullMetadata(registries));
                    System.out.println("PROBE turnout: " + along[0] + " along, blades " + be.blades());
                }
                StructureTemplate template = new StructureTemplate();
                template.fillFromWorld(level, origin, new Vec3i(30, 4, 12), true, null);
                all.put("Template", template.save(new CompoundTag()));
                NbtIo.writeCompressed(all, dir.resolve("turnout.nbt"));

                CompoundTag rest = new CompoundTag();
                rest.put("Origin", NbtUtils.writeBlockPos(origin));
                StructureTemplate second = new StructureTemplate();
                second.fillFromWorld(level, origin.offset(0, 0, 16), new Vec3i(30, 10, 20), true, null);
                rest.put("Template", second.save(new CompoundTag()));
                NbtIo.writeCompressed(rest, dir.resolve("pieces.nbt"));
                for (BlockPos arm : arms)
                    System.out.println("PROBE arm at " + arm.subtract(origin) + ": " + level.getBlockState(arm));
                System.out.println("PROBE arm on the left at " + other.subtract(origin) + ": " + level.getBlockState(other));
                System.out.println("PROBE written to " + dir.toAbsolutePath());
            } catch (java.io.IOException e) {
                throw new IllegalStateException(e);
            }
            t.succeed();
        });
    }

    private static void edit(GameTestHelper t, BlockPos pos, java.util.function.Consumer<CompoundTag> change) {
        var be = t.getLevel().getBlockEntity(pos);
        CompoundTag tag = be.saveWithoutMetadata(t.getLevel().registryAccess());
        change.accept(tag);
        be.loadWithComponents(tag, t.getLevel().registryAccess());
        be.setChanged();
        if (be instanceof com.simibubi.create.foundation.blockEntity.SmartBlockEntity smart)
            smart.notifyUpdate();
    }
}
