package com.clau.catenary.onboard;

import com.clau.catenary.balise.BaliseBlockEntity;
import com.clau.catenary.balise.BaliseEdgePoint;
import com.clau.catenary.interlocking.Points;
import com.clau.catenary.signal.LineSignalBlockEntity;
import com.simibubi.create.content.trains.graph.TrackEdge;
import com.simibubi.create.content.trains.graph.TrackGraph;
import com.simibubi.create.content.trains.graph.TrackNode;
import com.simibubi.create.content.trains.signal.SignalBoundary;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * What a balise tells a train of the line ahead, as the packets of ETCS and the loop of LZB do: the balises, signals and
 * switches it will find, and how far each one is. It follows the track the way the balise looks, and at a fork the way
 * the switch is set; at a fork with no switch machine it stops, as it cannot know which way the train will go.
 * The things themselves are read again as the train comes nearer, so a signal that clears is seen to clear.
 */
public final class LookAhead {
    /** How far ahead it looks, in blocks. */
    public static final double REACH = 400;

    public enum Kind {
        /** A balise the same way: a speed limit, or a stop at a signal. */
        BALISE,
        /** A light signal of this mod facing the train. */
        SIGNAL,
        /** A fork with a switch machine, taken from its trunk. */
        SWITCH
    }

    /**
     * @param distance from the balise it was read at, in blocks
     * @param source the block that tells what it is now
     * @param acts for a signal, whether the balise that told of it acts on the train
     */
    public record Target(Kind kind, double distance, BlockPos source, boolean acts) {
        public CompoundTag write() {
            CompoundTag tag = new CompoundTag();
            tag.putString("Kind", kind.name());
            tag.putDouble("Distance", distance);
            tag.put("Source", NbtUtils.writeBlockPos(source));
            tag.putBoolean("Acts", acts);
            return tag;
        }

        public static Target read(CompoundTag tag) {
            Kind kind = Kind.BALISE;
            for (Kind k : Kind.values())
                if (k.name().equals(tag.getString("Kind")))
                    kind = k;
            return new Target(kind, tag.getDouble("Distance"), NbtUtils.readBlockPos(tag, "Source").orElse(BlockPos.ZERO), tag.getBoolean("Acts"));
        }
    }

    private LookAhead() {
    }

    public static ListTag write(List<Target> targets) {
        ListTag list = new ListTag();
        for (Target target : targets)
            list.add(target.write());
        return list;
    }

    public static List<Target> read(ListTag list) {
        List<Target> targets = new ArrayList<>();
        for (Tag tag : list)
            if (tag instanceof CompoundTag compound)
                targets.add(Target.read(compound));
        return targets;
    }

    /** Everything ahead of a balise, nearest first; empty if it is on no track. */
    public static List<Target> from(BaliseBlockEntity balise) {
        List<Target> found = new ArrayList<>();
        var behaviour = balise.edgePoint;
        Level level = balise.getLevel();
        if (behaviour == null || !behaviour.hasValidTrack() || balise.facing() == null || level == null)
            return found;
        var location = behaviour.determineGraphLocation();
        if (location == null)
            return found;
        TrackGraph graph = location.graph;
        TrackNode first = graph.locateNode(location.edge.getFirst()), second = graph.locateNode(location.edge.getSecond());
        if (first == null || second == null)
            return found;
        TrackEdge along = graph.getConnectionsFrom(first).get(second);
        if (along == null)
            return found;
        // Which way along the edge the balise looks.
        boolean forward = along.getDirectionAt(location.position).dot(balise.facing()) > 0;
        TrackNode from = forward ? first : second, to = forward ? second : first;
        TrackEdge edge = forward ? along : graph.getConnectionsFrom(second).get(first);
        if (edge == null)
            return found;
        double start = forward ? location.position : along.getLength() - location.position;
        double walked = -start;
        boolean acts = balise.mode() == com.clau.catenary.balise.BaliseMode.ACT;
        for (int step = 0; step < 96 && walked < REACH; step++) {
            collect(level, graph, edge, from, to, step == 0 ? start + 0.5 : -1, walked, balise.getBlockPos(), acts, found);
            walked += edge.getLength();
            var ways = graph.getConnectionsFrom(to);
            if (ways == null)
                break;
            List<TrackNode> open = new ArrayList<>();
            for (var way : ways.entrySet())
                if (way.getKey() != from && edge.canTravelTo(way.getValue()))
                    open.add(way.getKey());
            if (ways.size() >= 3) {
                BlockPos machine = Points.machineAt(to.getLocation());
                if (machine != null && open.size() == 1)
                    found.add(new Target(Kind.SWITCH, walked, machine, false));
            }
            if (open.size() != 1)
                break;
            TrackNode next = open.getFirst();
            edge = ways.get(next);
            from = to;
            to = next;
        }
        found.sort(Comparator.comparingDouble(Target::distance));
        return found;
    }

    /** The things on one edge, from a position on, that face a train going from one node to the other. */
    private static void collect(Level level, TrackGraph graph, TrackEdge edge, TrackNode from, TrackNode to, double after, double walked,
                                BlockPos self, boolean acts, List<Target> found) {
        var data = edge.getEdgeData();
        if (data == null || !data.hasPoints())
            return;
        for (var point : data.getPoints()) {
            double at = point.getLocationOn(edge);
            if (at < after)
                continue;
            double distance = walked + at;
            if (point instanceof BaliseEdgePoint baliseAhead) {
                BlockPos pos = baliseAhead.getBlockEntityPos();
                if (pos == null || pos.equals(self) || !(level.getBlockEntity(pos) instanceof BaliseBlockEntity other) || other.facing() == null)
                    continue;
                if (other.facing().dot(edge.getDirectionAt(at)) > 0)
                    found.add(new Target(Kind.BALISE, distance, pos, true));
            } else if (point instanceof SignalBoundary boundary) {
                for (var pos : boundary.blockEntities.get(facing(boundary, to)).keySet())
                    if (level.getBlockEntity(pos) instanceof LineSignalBlockEntity)
                        found.add(new Target(Kind.SIGNAL, distance, pos, acts));
            }
        }
    }

    /** The side of a signal boundary that faces a train going towards a node. */
    static boolean facing(SignalBoundary boundary, TrackNode towards) {
        return boundary.isPrimary(towards);
    }
}
