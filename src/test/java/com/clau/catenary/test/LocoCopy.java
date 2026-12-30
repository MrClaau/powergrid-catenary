package com.clau.catenary.test;

import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.storage.RegionFile;
import net.minecraft.world.level.chunk.storage.RegionStorageInfo;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.joml.Quaterniond;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import org.patryk3211.powergrid.electricity.wire.IWireEndpoint;
import org.patryk3211.powergrid.electricity.wire.WireEndpointType;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * A train that a player built in another world, for the pictures: its blocks out of the file where Sable keeps the body,
 * and its cables of Power Grid out of the entities of that world, which is where those are kept. It is set down on a
 * track as blocks, for Loconautics to assemble as it did there, and then the cables are hung on the new body.
 */
final class LocoCopy {
    /** Where Sable begins its plots, in blocks, and the lowest block of a world. */
    private static final int PLOTS = 1280000 * 16, BOTTOM = -64;

    private record Placed(BlockPos at, BlockState state) {
    }

    private final List<Placed> blocks = new ArrayList<>();
    private final List<CompoundTag> data = new ArrayList<>(), cables = new ArrayList<>();
    /** The corners of its blocks in the plot it had, and how the body lay in that world. */
    private BlockPos min, max;
    private final Vector3d was = new Vector3d(), turnedAbout = new Vector3d();
    private final Quaterniond turned = new Quaterniond();

    /**
     * @param bodies   a file of bodies of Sable, and which of its bodies
     * @param entities the file of entities of the same part of that world
     * @param instead  names to change on the way: a block of a mod that is not here, or the paint
     */
    static LocoCopy read(ServerLevel level, Path bodies, int index, Path entities, Map<String, String> instead) throws IOException {
        LocoCopy copy = new LocoCopy();
        byte[] raw = Files.readAllBytes(bodies);
        ByteBuffer file = ByteBuffer.wrap(raw);
        int start = (file.getInt(index * 4) >> 8 & 0xFFFFFF) * 4096;
        CompoundTag body = NbtIo.readCompressed(new ByteArrayInputStream(raw, start + 5, file.getInt(start) - 1), NbtAccounter.unlimitedHeap());
        rename(body, instead);
        CompoundTag plot = body.getCompound("plot");
        int side = 16 << plot.getInt("log_size");
        int x0 = PLOTS + plot.getInt("plot_x") * side, z0 = PLOTS + plot.getInt("plot_z") * side;
        var known = level.holderLookup(Registries.BLOCK);
        CompoundTag chunks = plot.getCompound("chunks");
        int lost = 0;
        for (String key : chunks.getAllKeys()) {
            long packed = Long.parseLong(key);
            int cx = (int) packed, cz = (int) (packed >>> 32);
            CompoundTag chunk = chunks.getCompound(key), sections = chunk.getCompound("sections");
            for (String floor : sections.getAllKeys()) {
                CompoundTag states = sections.getCompound(floor).getCompound("block_states");
                ListTag palette = states.getList("palette", Tag.TAG_COMPOUND);
                long[] words = states.getLongArray("data");
                int bits = Math.max(4, Mth.ceillog2(palette.size())), each = 64 / bits;
                BlockState[] of = new BlockState[palette.size()];
                for (int i = 0; i < of.length; i++) {
                    of[i] = NbtUtils.readBlockState(known, palette.getCompound(i));
                    if (of[i].isAir() && !palette.getCompound(i).getString("Name").endsWith("air")) {
                        lost++;
                        System.out.println("COPY no such block here: " + palette.getCompound(i).getString("Name"));
                    }
                }
                for (int i = 0; i < 4096; i++) {
                    BlockState state = of[words.length == 0 ? 0 : (int) (words[i / each] >>> i % each * bits & (1L << bits) - 1)];
                    if (!state.isAir())
                        copy.blocks.add(new Placed(new BlockPos(x0 + cx * 16 + (i & 15), BOTTOM + Integer.parseInt(floor) * 16 + (i >> 8), z0 + cz * 16 + (i >> 4 & 15)), state));
                }
            }
            for (Tag one : chunk.getList("block_entities", Tag.TAG_COMPOUND))
                copy.data.add((CompoundTag) one);
        }
        BoundingBox box = BoundingBox.encapsulatingPositions(copy.blocks.stream().map(Placed::at).toList()).orElseThrow();
        copy.min = new BlockPos(box.minX(), box.minY(), box.minZ());
        copy.max = new BlockPos(box.maxX(), box.maxY(), box.maxZ());
        CompoundTag pose = body.getCompound("pose"), turn = pose.getCompound("orientation");
        point(pose.getCompound("position"), copy.was);
        point(pose.getCompound("rotation_point"), copy.turnedAbout);
        copy.turned.set(turn.getDouble("x"), turn.getDouble("y"), turn.getDouble("z"), turn.getDouble("w"));

        // Its cables: the ones with an end on one of its blocks.
        BoundingBox reach = box.inflatedBy(1);
        try (RegionFile region = new RegionFile(new RegionStorageInfo("copy", level.dimension(), "entities"), entities, entities.getParent(), false)) {
            for (int i = 0; i < 1024; i++) {
                ChunkPos at = new ChunkPos(i & 31, i >> 5);
                if (!region.hasChunk(at))
                    continue;
                try (var in = region.getChunkDataInputStream(at)) {
                    if (in == null)
                        continue;
                    for (Tag one : NbtIo.read(in).getList("Entities", Tag.TAG_COMPOUND)) {
                        CompoundTag entity = (CompoundTag) one;
                        if (entity.getString("id").startsWith("powergrid:") && (within(entity.get("Endpoint1"), reach) || within(entity.get("Endpoint2"), reach)))
                            copy.cables.add(entity);
                    }
                }
            }
        }
        System.out.printf("COPY %d blocks from %s to %s, %d with data, %d cables, %d kinds of block missing%n", copy.blocks.size(), copy.min.toShortString(), copy.max.toShortString(),
                copy.data.size(), copy.cables.size(), lost);
        return copy;
    }

    private static void point(CompoundTag tag, Vector3d into) {
        into.set(tag.getDouble("x"), tag.getDouble("y"), tag.getDouble("z"));
    }

    /** Every text that is one of these becomes the other: the names of blocks, of what they hold, of what a copycat imitates. */
    private static void rename(Tag tag, Map<String, String> instead) {
        if (tag instanceof CompoundTag compound) {
            for (String key : List.copyOf(compound.getAllKeys())) {
                Tag value = compound.get(key);
                if (value instanceof StringTag text && instead.containsKey(text.getAsString()))
                    compound.putString(key, instead.get(text.getAsString()));
                else
                    rename(value, instead);
            }
        } else if (tag instanceof ListTag list)
            list.forEach(one -> rename(one, instead));
    }

    /** Whether anything in there is a place inside the box. */
    private static boolean within(Tag tag, BoundingBox box) {
        if (tag instanceof IntArrayTag place && place.size() == 3)
            return box.isInside(place.get(0).getAsInt(), place.get(1).getAsInt(), place.get(2).getAsInt());
        if (tag instanceof ListTag list) {
            if (list.size() == 3 && list.getElementType() == Tag.TAG_INT)
                return box.isInside(list.getInt(0), list.getInt(1), list.getInt(2));
            return list.stream().anyMatch(one -> within(one, box));
        }
        if (tag instanceof CompoundTag compound)
            return compound.getAllKeys().stream().anyMatch(key -> within(compound.get(key), box));
        return false;
    }

    int length() {
        return max.getZ() - min.getZ() + 1;
    }

    /** Sets its blocks down in the world, the lowest corner of them here, facing as it did. */
    void place(ServerLevel level, BlockPos corner) {
        BlockPos by = corner.subtract(min);
        for (Placed one : blocks)
            level.setBlock(one.at.offset(by), one.state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        int loaded = 0;
        for (CompoundTag saved : data) {
            BlockPos at = new BlockPos(saved.getInt("x"), saved.getInt("y"), saved.getInt("z")).offset(by);
            BlockEntity block = level.getBlockEntity(at);
            if (block == null)
                continue;
            CompoundTag tag = saved.copy();
            tag.putInt("x", at.getX());
            tag.putInt("y", at.getY());
            tag.putInt("z", at.getZ());
            // What it turned with in the other world: the shafts find each other again here.
            tag.remove("Network");
            tag.remove("Source");
            // A lamp that had burnt out gets a new bulb for the picture.
            tag.remove("Burnt");
            try {
                block.loadWithComponents(tag, level.registryAccess());
                block.setChanged();
                loaded++;
            } catch (RuntimeException refused) {
                System.out.println("COPY " + saved.getString("id") + " would not take its data: " + refused);
            }
        }
        for (Placed one : blocks)
            level.sendBlockUpdated(one.at.offset(by), one.state, one.state, Block.UPDATE_CLIENTS);
        System.out.printf("COPY set down at %s, %d blocks with their data%n", corner.toShortString(), loaded);
    }

    /** Once Loconautics has made a body of the blocks: the cables it had, on the same blocks of it. */
    int hang(ServerLevel level, SubLevel body) {
        var now = body.getPlot().getBoundingBox();
        BlockPos by = new BlockPos(now.minX(), now.minY(), now.minZ()).subtract(min);
        int hung = 0;
        for (CompoundTag saved : cables) {
            CompoundTag tag = saved.copy();
            tag.remove("UUID");
            boolean whole = true;
            for (String end : new String[]{"Endpoint1", "Endpoint2"}) {
                if (!tag.contains(end))
                    continue;
                IWireEndpoint there = WireEndpointType.deserialize(tag.getCompound(end));
                IWireEndpoint moved = there == null ? null : there.makeOffset(by);
                if (moved == null) {
                    whole = false;
                    break;
                }
                tag.put(end, moved.serialize());
            }
            if (!whole) {
                System.out.println("COPY a cable cannot be moved: " + saved.getCompound("Endpoint1") + " " + saved.getCompound("Endpoint2"));
                continue;
            }
            // Where it was beside the old body, and so where it is beside this one.
            ListTag pos = saved.getList("Pos", Tag.TAG_DOUBLE);
            Vector3d local = new Vector3d(pos.getDouble(0), pos.getDouble(1), pos.getDouble(2)).sub(was);
            turned.transformInverse(local).add(turnedAbout).add(by.getX(), by.getY(), by.getZ());
            Vector3d world = body.logicalPose().transformPosition(local, new Vector3d());
            ListTag where = new ListTag();
            where.add(DoubleTag.valueOf(world.x));
            where.add(DoubleTag.valueOf(world.y));
            where.add(DoubleTag.valueOf(world.z));
            tag.put("Pos", where);
            tag.put("LastKnownPos", NbtUtils.writeBlockPos(BlockPos.containing(world.x, world.y, world.z)));
            tag.remove("Motion");
            try {
                Entity cable = EntityType.create(tag, level).orElse(null);
                if (cable != null && level.addFreshEntity(cable))
                    hung++;
                else
                    System.out.println("COPY a cable would not hang: " + saved.getString("id"));
            } catch (RuntimeException refused) {
                System.out.println("COPY a cable would not hang: " + refused);
            }
        }
        System.out.printf("COPY the body is %s from its old plot, %d of %d cables hung%n", by.toShortString(), hung, cables.size());
        return hung;
    }

    /** Where a place of the train is in the world, counted in blocks from its lowest corner. */
    static Vec3 world(SubLevel body, double x, double y, double z) {
        var now = body.getPlot().getBoundingBox();
        Vector3d there = body.logicalPose().transformPosition(new Vector3d(now.minX() + x, now.minY() + y, now.minZ() + z), new Vector3d());
        return new Vec3(there.x, there.y, there.z);
    }

    /** A number of the data of one of its blocks, for whoever wants to know how it was left. */
    static double number(CompoundTag tag, String key) {
        return tag.get(key) instanceof NumericTag number ? number.getAsDouble() : Double.NaN;
    }
}
