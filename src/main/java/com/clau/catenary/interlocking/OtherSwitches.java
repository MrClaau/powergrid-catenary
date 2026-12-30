package com.clau.catenary.interlocking;

import com.simibubi.create.content.trains.graph.TrackNode;
import com.simibubi.create.content.trains.graph.TrackNodeLocation;
import com.simibubi.create.content.trains.track.TrackTargetingBehaviour;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import net.minecraft.world.phys.AABB;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiFunction;
import java.util.function.Predicate;

/**
 * The switch stands of Steam 'n' Rails. Where one of them works a fork of our track, and no point machine of ours does,
 * the switch is drawn as ours is: blades that go over with the stand, frog, check rails and long sleepers. On a real
 * railway that is a hand-thrown switch, with a lever and a weight by the track in place of a motor.
 * <p>
 * That mod is not needed, and none of its classes is named here. Its stand is a block entity of Create that is aimed
 * at the track as a signal is, so where it stands on the track graph is asked of Create; and which way it is set to is
 * asked of it by the name of the method, which is why a version of that mod that calls it otherwise draws nothing.
 */
public final class OtherSwitches {
    /** On the client, for each tick of a stand: whether what is drawn for it lies elsewhere now. */
    public static Predicate<SmartBlockEntity> ticked = stand -> false;
    /** On the client: the box a stand is drawn in, made to hold its switch too. */
    public static BiFunction<SmartBlockEntity, AABB, AABB> reach = (stand, box) -> box;

    private static final Map<String, Optional<Method>> METHODS = new ConcurrentHashMap<>();

    private OtherSwitches() {
    }

    /**
     * The fork a stand works. That mod has it at the far end of the length of track the stand is aimed at, looking the
     * way it is aimed, and only if the stand is aimed at the last block of that length; and only coming from the trunk
     * are there two ways to choose from. The rule is that mod's, kept here too because a client is not always told
     * which ways out a stand found.
     * @return {@code null} if it works none, or one with more ways than two
     */
    public static Junction junction(SmartBlockEntity stand) {
        TrackTargetingBehaviour<?> aim = stand.getBehaviour(TrackTargetingBehaviour.TYPE);
        if (aim == null || !aim.hasValidTrack())
            return null;
        var location = aim.determineGraphLocation();
        if (location == null)
            return null;
        TrackNode trunk = location.graph.locateNode(location.edge.getFirst()), fork = location.graph.locateNode(location.edge.getSecond());
        if (trunk == null || fork == null)
            return null;
        var ways = location.graph.getConnectionsFrom(trunk);
        var edge = ways == null ? null : ways.get(fork);
        if (edge == null || Math.abs(location.position - (edge.getLength() - 0.5)) > 0.5 + 1e-6)
            return null;
        Junction junction = Junction.of(location.graph, fork);
        return junction == null || junction.trunk() != trunk ? null : junction;
    }

    /**
     * Which way of a fork a stand is set to: the one that leads to the place its mod says a train goes on to.
     * @return {@code null} if it cannot be told, as with a version of that mod that names things otherwise
     */
    public static Route.Setting setting(SmartBlockEntity stand, Junction junction) {
        TrackTargetingBehaviour<?> aim = stand.getBehaviour(TrackTargetingBehaviour.TYPE);
        Object point = aim == null ? null : aim.getEdgePoint();
        if (point != null && call(point, "getSwitchTarget") instanceof TrackNodeLocation target) {
            if (target.equals(junction.normal().next().getLocation()))
                return Route.Setting.NORMAL;
            if (target.equals(junction.reverse().next().getLocation()))
                return Route.Setting.REVERSE;
        }
        // A client that was not told where the stand leads: by what the stand itself shows, straight on, left or right.
        if (!(call(stand, "getState") instanceof Enum<?> shown))
            return null;
        Route wanted = switch (shown.name()) {
            case "REVERSE_LEFT" -> Route.LEFT;
            case "REVERSE_RIGHT" -> Route.RIGHT;
            default -> Route.STRAIGHT;
        };
        if (junction.reverse().route() == wanted)
            return Route.Setting.REVERSE;
        if (junction.normal().route() == wanted)
            return Route.Setting.NORMAL;
        return wanted == Route.STRAIGHT ? Route.Setting.NORMAL : Route.Setting.REVERSE;
    }

    /** What a public method without arguments gives, or {@code null} if there is none by that name. */
    private static Object call(Object on, String name) {
        Optional<Method> method = METHODS.computeIfAbsent(on.getClass().getName() + '#' + name, key -> {
            try {
                return Optional.of(on.getClass().getMethod(name));
            } catch (ReflectiveOperationException | SecurityException e) {
                return Optional.empty();
            }
        });
        try {
            return method.isPresent() ? method.get().invoke(on) : null;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }
}
