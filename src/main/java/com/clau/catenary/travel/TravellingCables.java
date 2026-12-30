package com.clau.catenary.travel;

import com.mojang.logging.LogUtils;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.joml.Vector3d;
import org.patryk3211.powergrid.electricity.base.ElectricBehaviour;
import org.patryk3211.powergrid.electricity.wire.BaseWireEntity;
import org.patryk3211.powergrid.electricity.wire.IWireEndpoint;
import org.patryk3211.powergrid.electricity.wire.WireEndpointType;
import org.slf4j.Logger;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Loconautics takes a train through a portal by saving each carriage, removing it and loading it again in the other
 * dimension, on the same plot of Sable if it is free there and on another one if not. The blocks travel that way. The
 * cables of Power Grid are entities: the ones laid along the blocks stay behind, and all of them keep pointing at the old
 * plot when the carriage gets another one. So they travel here: each cable of the carriage is put away as it leaves, and
 * made again where the carriage lands, pointing at where its blocks are now.
 *
 * A cable between two carriages waits until both have landed; they go one after the other in the same tick. One that has
 * an end on the ground is left alone, it cannot follow anyway.
 */
public final class TravellingCables {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final List<Cable> WAITING = new ArrayList<>();
    private static boolean listening;

    private TravellingCables() {
    }

    /** The carriage is about to be removed from its dimension. */
    public static void take(ServerSubLevel body) {
        ServerLevel level = body.getLevel();
        UUID id = body.getUniqueId();
        Set<BaseWireEntity> found = Collections.newSetFromMap(new IdentityHashMap<>());
        for (var chunk : body.getPlot().getLoadedChunks())
            for (BlockEntity block : chunk.getChunk().getBlockEntities().values()) {
                ElectricBehaviour electric = BlockEntityBehaviour.get(block, ElectricBehaviour.TYPE);
                if (electric != null)
                    electric.getConnections().values().forEach(found::addAll);
            }
        // And the ones that hang from other cables instead of from a block: inside the plot, and around the carriage.
        var plot = body.getPlot().getBoundingBox();
        if (plot != null)
            found.addAll(level.getEntitiesOfClass(BaseWireEntity.class, new AABB(plot.minX(), plot.minY(), plot.minZ(), plot.maxX() + 1, plot.maxY() + 1, plot.maxZ() + 1).inflate(1)));
        var around = body.boundingBox();
        found.addAll(level.getEntitiesOfClass(BaseWireEntity.class, new AABB(around.minX(), around.minY(), around.minZ(), around.maxX(), around.maxY(), around.maxZ()).inflate(4)));

        for (BaseWireEntity cable : found) {
            if (cable.isRemoved() || cable.level() != level)
                continue;
            UUID[] on = new UUID[2];
            if (!ends(level, cable, on) || !id.equals(on[0]) && !id.equals(on[1]))
                continue;
            var plotOf = SableCompanion.INSTANCE.getContaining(cable);
            Vec3 at = cable.position(), ground = SableCompanion.INSTANCE.projectOutOfSubLevel(level, at);
            if (plotOf == null) {
                Vector3d local = body.logicalPose().transformPositionInverse(new Vector3d(at.x, at.y, at.z), new Vector3d());
                at = new Vec3(local.x, local.y, local.z);
            }
            WAITING.add(new Cable(cable.getType(), cable.saveWithoutId(new CompoundTag()), on, plotOf == null ? id : plotOf.getUniqueId(), plotOf != null, at, level, ground));
            // Not killed, which would drop it. Taken off its ends the way Power Grid does when it moves a cable, so that a
            // block that stays, on another carriage, does not keep it; and without its conductor.
            cable.dropWire();
            for (IWireEndpoint end : new IWireEndpoint[]{cable.getEndpoint1(), cable.getEndpoint2()})
                try {
                    if (end != null)
                        end.moveWireEntity(cable);
                } catch (RuntimeException fixed) {
                    // A kind of end that keeps no list of its cables.
                }
            cable.remove(Entity.RemovalReason.CHANGED_DIMENSION);
        }
        if (!listening && !WAITING.isEmpty()) {
            listening = true;
            NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> settle());
        }
    }

    /** Which carriage each end is on. False if an end is on the ground, or cannot be found. */
    private static boolean ends(ServerLevel level, BaseWireEntity cable, UUID[] on) {
        IWireEndpoint[] ends = {cable.getEndpoint1(), cable.getEndpoint2()};
        try {
            for (int i = 0; i < 2; i++) {
                if (ends[i] == null)
                    continue;
                var carriage = SableCompanion.INSTANCE.getContaining(level, ends[i].getExactPosition(level));
                if (carriage == null)
                    return false;
                on[i] = carriage.getUniqueId();
            }
        } catch (RuntimeException broken) {
            return false;
        }
        return true;
    }

    /**
     * The carriage is in a dimension again: the other one, or the one it left if it could not go.
     *
     * @param level null if it was lost on the way
     * @param dx    how far its plot is from the one it had, in blocks
     */
    public static void put(UUID body, @Nullable ServerLevel level, int dx, int dz) {
        for (Iterator<Cable> all = WAITING.iterator(); all.hasNext(); ) {
            Cable cable = all.next();
            if (!cable.landed(body, level, dx, dz))
                continue;
            if (cable.broken) {
                all.remove();
                cable.drop();
            } else if (cable.arrived()) {
                all.remove();
                cable.make(level);
            }
        }
    }

    /** A whole train goes in one tick. What still waits after it had an end on a carriage that did not go. */
    private static void settle() {
        if (WAITING.isEmpty())
            return;
        List<Cable> left = List.copyOf(WAITING);
        WAITING.clear();
        left.forEach(Cable::drop);
    }

    private static final class Cable {
        final EntityType<?> type;
        final CompoundTag tag;
        /** The carriage each end is on, and the dimension that carriage is in now. */
        final UUID[] on;
        @SuppressWarnings("unchecked")
        final ResourceKey<Level>[] landed = new ResourceKey[2];
        /** The carriage that says where the cable itself is: in its plot, or beside it in the world. */
        final UUID carrier;
        final boolean inPlot;
        Vec3 at;
        final ServerLevel from;
        final Vec3 ground;
        boolean broken;

        Cable(EntityType<?> type, CompoundTag tag, UUID[] on, UUID carrier, boolean inPlot, Vec3 at, ServerLevel from, Vec3 ground) {
            this.type = type;
            this.tag = tag;
            this.on = on;
            this.carrier = carrier;
            this.inPlot = inPlot;
            this.at = at;
            this.from = from;
            this.ground = ground;
        }

        /** @return whether this cable has anything on that carriage */
        boolean landed(UUID body, @Nullable ServerLevel level, int dx, int dz) {
            boolean mine = false;
            for (int i = 0; i < 2; i++) {
                if (!body.equals(on[i]))
                    continue;
                mine = true;
                if (level == null)
                    broken = true;
                else {
                    landed[i] = level.dimension();
                    if ((dx != 0 || dz != 0) && !shift("Endpoint" + (i + 1), dx, dz))
                        broken = true;
                }
            }
            if (mine && inPlot && body.equals(carrier))
                at = at.add(dx, 0, dz);
            return mine;
        }

        /** Power Grid knows how to move each kind of end; one it cannot move cannot follow to another plot. */
        private boolean shift(String end, int dx, int dz) {
            if (!tag.contains(end))
                return true;
            IWireEndpoint there = WireEndpointType.deserialize(tag.getCompound(end));
            IWireEndpoint moved = there == null ? null : there.makeOffset(new BlockPos(dx, 0, dz));
            if (moved == null)
                return false;
            tag.put(end, moved.serialize());
            return true;
        }

        boolean arrived() {
            ResourceKey<Level> where = null;
            for (int i = 0; i < 2; i++) {
                if (on[i] == null)
                    continue;
                if (landed[i] == null || where != null && where != landed[i])
                    return false;
                where = landed[i];
            }
            return where != null;
        }

        void make(ServerLevel level) {
            Vec3 pos = at;
            if (!inPlot) {
                var body = SubLevelContainer.getContainer(level).getSubLevel(carrier);
                if (body == null) {
                    drop();
                    return;
                }
                Vector3d world = body.logicalPose().transformPosition(new Vector3d(at.x, at.y, at.z), new Vector3d());
                pos = new Vec3(world.x, world.y, world.z);
            }
            ListTag where = new ListTag();
            where.add(DoubleTag.valueOf(pos.x));
            where.add(DoubleTag.valueOf(pos.y));
            where.add(DoubleTag.valueOf(pos.z));
            tag.put("Pos", where);
            // Its ends are already right: it must not move them again by how far it thinks it went.
            tag.put("LastKnownPos", NbtUtils.writeBlockPos(BlockPos.containing(pos)));
            Entity cable = type.create(level);
            if (cable == null) {
                drop();
                return;
            }
            try {
                cable.load(tag);
            } catch (RuntimeException refused) {
                LOGGER.warn("A cable could not follow its carriage to {}", level.dimension().location(), refused);
                drop();
                return;
            }
            if (!level.addFreshEntity(cable)) {
                LOGGER.warn("A cable could not be put back on its carriage in {}", level.dimension().location());
                drop();
            }
        }

        /** As when a cable is pulled too far: the wire it was made of falls where it was. */
        void drop() {
            CompoundTag item = tag.getCompound("Item");
            var wire = BuiltInRegistries.ITEM.get(ResourceLocation.parse(item.getString("Id")));
            for (int left = item.getInt("Count"); left > 0; left -= 64)
                Containers.dropItemStack(from, ground.x, ground.y, ground.z, new ItemStack(wire, Math.min(left, 64)));
        }
    }
}
