package com.clau.catenary.interlocking;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The shape of a switch as it is drawn: the middle of its two ways from the fork on, and the blades and the rest that
 * come of them. Worked out from the track graph of Create: on the server for a point machine of ours, which tells the
 * clients, and on the client for the switch stand of another mod, see {@link OtherSwitches}.
 */
public final class TurnoutLines {
    /**
     * How far along each way it looks for the parts of a switch, in blocks; the least it gives of each way, and how
     * far apart the places are.
     */
    private static final double LINES = 44, BLADES = 8, EVERY = 0.5;

    /**
     * @param normal  the middle of the normal way from the fork on, from the corner of a block: x, y, z and so on;
     *                no more of it than drawing the switch takes
     * @param reverse the same of the other way
     * @param gauge   from the middle of the track to the middle of a rail, in blocks; 0 for a track with no rails to move
     * @param blades  what is drawn, and what of the track it stands for; none on a track that is not of this mod
     */
    public record Shape(float[] normal, float[] reverse, float gauge, BladeRails blades) {
        public boolean same(Shape other) {
            return other != null && gauge == other.gauge && Arrays.equals(normal, other.normal) && Arrays.equals(reverse, other.reverse)
                    && blades.equals(other.blades);
        }
    }

    private TurnoutLines() {
    }

    /** The shape of the switch at a fork, with its two ways measured from the corner of a block. */
    public static Shape of(Level level, Junction junction, BlockPos origin) {
        float[] normal = line(junction, junction.normal(), origin), reverse = line(junction, junction.reverse(), origin);
        float rails = rails(junction);
        BladeRails blades = BladeRails.of(level, junction, normal, reverse, rails);
        // No more of the two ways than drawing the switch takes: a client is told them, and works the rest out from that.
        double needed = Math.max(BLADES, BladeRails.needs(blades, normal, reverse));
        float[] wholeNormal = normal, wholeReverse = reverse;
        normal = cut(normal, needed);
        reverse = cut(reverse, needed);
        if (normal.length != wholeNormal.length || reverse.length != wholeReverse.length)
            blades = BladeRails.of(level, junction, normal, reverse, rails);
        return new Shape(normal, reverse, rails, blades);
    }

    /** The start of a row of places, that long. */
    private static float[] cut(float[] line, double length) {
        double done = 0;
        for (int i = 3; i + 2 < line.length; i += 3) {
            done += Math.sqrt(Math.pow(line[i] - line[i - 3], 2) + Math.pow(line[i + 1] - line[i - 2], 2) + Math.pow(line[i + 2] - line[i - 1], 2));
            if (done >= length)
                return Arrays.copyOf(line, i + 3);
        }
        return line;
    }

    /** The middle of a way from the fork on, over the nodes Create puts along a plain track. */
    private static float[] line(Junction junction, Junction.Branch branch, BlockPos origin) {
        var graph = junction.graph();
        com.simibubi.create.content.trains.graph.TrackNode from = junction.fork(), to = branch.next();
        List<Vec3> points = new ArrayList<>();
        double left = LINES;
        for (int piece = 0; piece < 24 && left > 1e-3; piece++) {
            var ways = graph.getConnectionsFrom(from);
            var edge = ways == null ? null : ways.get(to);
            if (edge == null)
                break;
            double length = Math.max(edge.getLength(), 1e-6), part = Math.min(length, left);
            int steps = Math.max(1, (int) Math.ceil(part / EVERY));
            for (int i = points.isEmpty() ? 0 : 1; i <= steps; i++)
                points.add(edge.getPosition(graph, part / length * i / steps));
            left -= part;
            var next = graph.getConnectionsFrom(to);
            if (left <= 1e-3 || next == null || next.size() != 2)
                break;
            for (var way : next.keySet())
                if (way != from) {
                    from = to;
                    to = way;
                    break;
                }
        }
        float[] line = new float[points.size() * 3];
        for (int i = 0; i < points.size(); i++) {
            line[3 * i] = (float) (points.get(i).x - origin.getX());
            line[3 * i + 1] = (float) (points.get(i).y - origin.getY());
            line[3 * i + 2] = (float) (points.get(i).z - origin.getZ());
        }
        return line;
    }

    /** Where the rails of its track lie: narrow and wide tracks of other mods have their own, and a monorail none. */
    private static float rails(Junction junction) {
        var ways = junction.graph().getConnectionsFrom(junction.fork());
        var edge = ways == null ? null : ways.get(junction.normal().next());
        String type = edge == null || edge.getTrackMaterial() == null ? "" : edge.getTrackMaterial().trackType.id.getPath();
        return type.contains("mono") ? 0 : type.contains("narrow") ? 0.528f : type.contains("wide") ? 1.466f : 0.966f;
    }
}
