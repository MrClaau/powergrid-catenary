package com.clau.catenary.radio;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The radio between the trains and the traffic control, as the GSM-R of a real railway: a train with a
 * {@link com.clau.catenary.onboard.RadioBlockEntity} tells how fast it goes, and the antennas by the track that are
 * near enough hear it. What the track itself knows of a train, which section it is in, needs no radio; how fast it
 * goes and what its EVC is doing is known only where it is heard.
 */
public final class Radio {
    /** How far an antenna by the track hears a train, in blocks, in every direction: along the track, that far to each side. */
    public static final double RANGE = 128;
    /** How far apart two antennas by the track can be and still talk to each other, in blocks. */
    public static final double LINK = 128;
    /** How often a train tells, and how long what it told is good for, in ticks. */
    public static final int EVERY = 10, FRESH = 40;

    /**
     * What a train tells over the radio.
     * @param speed in km/h
     * @param permitted the highest speed its EVC shows, in km/h, or 0 if there is no limit
     * @param enforced the highest speed its EVC enforces, in km/h, or -1 if it enforces none
     * @param mode the mode of its EVC: UN, FS or TR
     * @param tick when it told
     */
    public record Report(UUID train, double speed, int permitted, int enforced, String mode, boolean braking, boolean warning, long tick) {
    }

    private static final Map<ResourceKey<Level>, Set<BlockPos>> ANTENNAS = new ConcurrentHashMap<>();

    private Radio() {
    }

    /**
     * What a place of the world has of the radio.
     * @param at       the place
     * @param hearing  the antennas that hear it, the nearest first
     * @param nearest  the nearest antenna that does not: too far, or without power; {@code null} if there is none loaded
     * @param distance how far that one is, in blocks
     */
    public record Coverage(Vec3 at, List<TrackAntennaBlockEntity> hearing, BlockPos nearest, double distance) {
        /** The one to name: the nearest that a signal manager listens to, or else the nearest. */
        public TrackAntennaBlockEntity best() {
            for (TrackAntennaBlockEntity antenna : hearing)
                if (antenna.wired())
                    return antenna;
            return hearing.isEmpty() ? null : hearing.getFirst();
        }

        public double distanceTo(TrackAntennaBlockEntity antenna) {
            return Math.sqrt(antenna.getBlockPos().getCenter().distanceToSqr(at));
        }
    }

    /** Which antennas hear a place, and if none does, which one is nearest: for the coverage meter. */
    public static Coverage coverage(Level level, Vec3 at) {
        List<TrackAntennaBlockEntity> hearing = new ArrayList<>(hearing(level, at));
        hearing.sort(java.util.Comparator.comparingDouble(antenna -> antenna.getBlockPos().getCenter().distanceToSqr(at)));
        BlockPos nearest = null;
        double least = Double.MAX_VALUE;
        var antennas = ANTENNAS.get(level.dimension());
        if (antennas != null)
            for (BlockPos pos : antennas) {
                double distance = pos.getCenter().distanceToSqr(at);
                if (distance >= least || !level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof TrackAntennaBlockEntity antenna) || hearing.contains(antenna))
                    continue;
                least = distance;
                nearest = pos;
            }
        return new Coverage(at, List.copyOf(hearing), nearest, nearest == null ? 0 : Math.sqrt(least));
    }

    /**
     * The antennas by the track that one talks to, as the base stations of a real line are joined by radio links where
     * no cable runs: the ones on its frequency that have power, as it has to have itself, and are no farther than
     * {@link #LINK}. One with no frequency set talks to none. What one of them is cabled to, the others are too, so a
     * row of them carries the control cable of a signal manager as far as it goes.
     */
    public static List<TrackAntennaBlockEntity> peers(TrackAntennaBlockEntity antenna) {
        List<TrackAntennaBlockEntity> found = new ArrayList<>();
        Level level = antenna.getLevel();
        var antennas = level == null ? null : ANTENNAS.get(level.dimension());
        if (antennas == null || !antenna.powered() || !antenna.tuned())
            return found;
        BlockPos here = antenna.getBlockPos();
        for (BlockPos pos : antennas) {
            if (pos.equals(here) || !inLink(pos, here) || !level.isLoaded(pos))
                continue;
            if (level.getBlockEntity(pos) instanceof TrackAntennaBlockEntity other && !other.isRemoved() && other.powered() && other.sameFrequency(antenna))
                found.add(other);
        }
        found.sort(java.util.Comparator.comparingDouble(other -> other.getBlockPos().distSqr(here)));
        return found;
    }

    /** Whether two antennas by the track are near enough to talk to each other: foot to foot, up and down counted too. */
    public static boolean inLink(BlockPos a, BlockPos b) {
        return a.distSqr(b) <= LINK * LINK;
    }

    static void put(Level level, BlockPos antenna) {
        ANTENNAS.computeIfAbsent(level.dimension(), d -> ConcurrentHashMap.newKeySet()).add(antenna.immutable());
    }

    static void remove(Level level, BlockPos antenna) {
        var antennas = ANTENNAS.get(level.dimension());
        if (antennas != null)
            antennas.remove(antenna);
    }

    /** The antennas by the track that hear a place of the world: the ones in range that have power. */
    public static List<TrackAntennaBlockEntity> hearing(Level level, Vec3 at) {
        var antennas = ANTENNAS.get(level.dimension());
        List<TrackAntennaBlockEntity> found = new ArrayList<>();
        if (antennas == null)
            return found;
        for (BlockPos pos : antennas) {
            if (pos.getCenter().distanceToSqr(at) > RANGE * RANGE || !level.isLoaded(pos))
                continue;
            if (level.getBlockEntity(pos) instanceof TrackAntennaBlockEntity antenna) {
                if (antenna.powered())
                    found.add(antenna);
            } else
                antennas.remove(pos);
        }
        return found;
    }
}
