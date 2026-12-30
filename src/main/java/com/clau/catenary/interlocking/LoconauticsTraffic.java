package com.clau.catenary.interlocking;

import com.lycoris.loconautics.content.schedule.SableScheduleRuntime;
import com.lycoris.loconautics.trainphysics.SableTrain;
import com.lycoris.loconautics.trainphysics.state.SableTrainRegistry;
import dev.ryanhcode.sable.companion.SableCompanion;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Only loaded with Loconautics: its trains, the cars that are coupled together as one. */
final class LoconauticsTraffic {
    private LoconauticsTraffic() {
    }

    /** A train while its cars are being found. */
    private static final class Found {
        String name = "";
        final List<Traffic.Place> places = new ArrayList<>();
        int cars;
        Traffic.Service service;
    }

    static List<Traffic.Body> of(ServerLevel level) {
        Map<UUID, Found> trains = new HashMap<>();
        for (SableTrain car : SableTrainRegistry.all()) {
            if (car.level() != level || car.car() == null || car.isDerailed())
                continue;
            Found train = trains.computeIfAbsent(head(level, car), id -> new Found());
            if (train.name.isBlank() && car.name() != null)
                train.name = car.name();
            train.cars++;
            if (train.service == null)
                train.service = service(car);
            if (car.car().bogeys().isEmpty())
                add(level, car.car().carriage(), train.places);
            else
                for (var bogey : car.car().bogeys())
                    add(level, bogey.rail(), train.places);
        }
        List<Traffic.Body> bodies = new ArrayList<>();
        trains.forEach((id, train) -> {
            if (!train.places.isEmpty())
                bodies.add(new Traffic.Body(id, train.name, train.places, train.cars, train.service));
        });
        return bodies;
    }

    /** What a train is known by: the least of the names of its cars, whichever of them is asked. */
    private static UUID head(ServerLevel level, SableTrain car) {
        UUID head = car.id();
        try {
            // Loconautics knows the cars of a train both while its bodies are in the world and while they are not,
            // when the train only runs on the track where no chunk is loaded.
            for (UUID coupled : com.lycoris.loconautics.trainphysics.signal.TrainSignals.consistOf(car))
                if (coupled.compareTo(head) < 0)
                    head = coupled;
        } catch (RuntimeException | LinkageError e) {
            // Then each car is told of by itself.
        }
        return head;
    }

    /** The train that a block is on, as {@link #of} names it, or {@code null} if it is on none. */
    static UUID trainOf(ServerLevel level, BlockPos pos) {
        var body = SableCompanion.INSTANCE.getContaining(level, pos);
        SableTrain car = body == null ? null : SableTrainRegistry.bySubLevel(body.getUniqueId());
        return car == null ? null : head(level, car);
    }

    /** What a train is doing by its schedule, or {@code null} if it has none. */
    private static Traffic.Service service(SableTrain car) {
        try {
            SableScheduleRuntime runtime = SableScheduleRuntime.forConsist(car);
            if (runtime == null || runtime.schedule == null || runtime.schedule.entries.isEmpty())
                return null;
            var to = runtime.targetStation();
            String doing = runtime.completed ? "done" : runtime.paused ? "paused" : runtime.heldAtSignal() ? "held" : switch (runtime.state) {
                case POST_TRANSIT -> "waiting";
                case PRE_TRANSIT -> "starting";
                default -> "transit";
            };
            int stops = runtime.schedule.entries.size();
            return new Traffic.Service(Math.clamp(runtime.currentEntry + 1, 1, stops), stops, to == null ? "" : to.name, doing);
        } catch (RuntimeException | LinkageError e) {
            // Its schedules are young and change from one version to the next: a train is shown without one then.
            return null;
        }
    }

    static boolean isShadow(com.simibubi.create.content.trains.entity.Train train) {
        return com.lycoris.loconautics.trainphysics.state.CreateTrainShadow.isShadow(train);
    }

    static boolean occupied(UUID group) {
        return com.lycoris.loconautics.trainphysics.signal.TrainSignals.occupied(group);
    }

    private static void add(ServerLevel level, com.lycoris.loconautics.trainphysics.rail.RailCarriage rail, List<Traffic.Place> places) {
        if (rail == null)
            return;
        Traffic.add(level, rail.graph(), rail.leading(), places);
        Traffic.add(level, rail.graph(), rail.trailing(), places);
    }
}
