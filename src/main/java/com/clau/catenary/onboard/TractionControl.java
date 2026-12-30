package com.clau.catenary.onboard;

import com.lycoris.loconautics.trainphysics.SableTrain;
import com.lycoris.loconautics.trainphysics.TrainConsist;
import dev.ryanhcode.sable.companion.SableCompanion;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Only loaded with Loconautics: keeps a train at the speed its EVC allows by easing off its traction, and by its service
 * brake where that is not enough, as the automatic speed control of a cab (the AFB of a German locomotive) does. The
 * whole train obeys the lowest EVC in it. The redstone of the EVC is left for when this does not do.
 */
public final class TractionControl {
    /** In blocks per tick, and the tick it was told: one that is not told again is of an EVC that is gone or off. */
    private record Cap(double speed, long tick) {
    }

    private static final Map<UUID, Cap> CAPS = new ConcurrentHashMap<>();

    private TractionControl() {
    }

    /** Told by an EVC each tick that it holds its train to a speed. @return whether it is on a train at all */
    static boolean hold(ServerLevel level, BlockPos evc, double kmh) {
        var car = SableCompanion.INSTANCE.getContaining(level, evc);
        if (car == null)
            return false;
        CAPS.put(car.getUniqueId(), new Cap(kmh / 3.6 / 20, level.getGameTime()));
        return com.lycoris.loconautics.trainphysics.state.SableTrainRegistry.bySubLevel(car.getUniqueId()) != null;
    }

    /** Before a train works out how hard it speeds up or brakes this tick. */
    public static void apply(SableTrain train) {
        if (CAPS.isEmpty() || train.car() == null || train.car().subLevelId() == null)
            return;
        long now = train.level().getGameTime();
        CAPS.values().removeIf(cap -> Math.abs(now - cap.tick) > 100);
        double most = Double.MAX_VALUE;
        for (UUID car : TrainConsist.connectedThisTick(train.level(), train.car().subLevelId())) {
            Cap cap = CAPS.get(car);
            if (cap != null && Math.abs(now - cap.tick) <= 2)
                most = Math.min(most, cap.speed);
        }
        if (most == Double.MAX_VALUE)
            return;
        double target = train.targetSpeed(), speed = train.speed();
        if (Math.abs(target) > most)
            train.setTargetSpeed(Math.copySign(most, target));
        // Rolling on with no traction, as downhill: the service brake brings it down to the limit, and no further.
        else if (!train.isPowered() && !train.brakeHold() && !train.servoBrake() && Math.abs(speed) > most) {
            train.setTargetSpeed(Math.copySign(most, speed));
            train.setServoBrake(true);
        }
    }
}
