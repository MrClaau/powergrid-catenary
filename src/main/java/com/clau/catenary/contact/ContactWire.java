package com.clau.catenary.contact;

import com.clau.catenary.PowerGridCatenary;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.wire.HangingWireEntity;

/** Finds the contact wire above a pantograph and the exact point it touches. */
public final class ContactWire {
    /** Half the width of the collector strip. */
    public static final double HALF_WIDTH = 1.0;
    /** As long as the wire is this close to the middle there is no need to look for another. */
    private static final double WELL_WITHIN = 0.5;
    /** Entities are found by their middle, so a long span has to be looked for this far away. */
    private static final double MAX_HALF_SPAN = 24;
    /** A wire more than about 70 degrees away from the direction of travel is not one to run along. */
    private static final double MIN_ALIGNMENT = 0.35;

    private ContactWire() {
    }

    /**
     * @param fraction position along the span, 0 at its first terminal and 1 at its second
     * @param height   how far above the bottom of the pantograph the underside of the wire is
     * @param aside    how far from the middle of the strip it lies
     */
    public record Hit(HangingWireEntity wire, double fraction, double height, double aside) {
        /** The strip meets the lowest wire first, and where two of them part at a turnout, it stays with the nearer one. */
        private double order() {
            return height + 0.1 * aside;
        }
    }

    public static boolean isContactWire(Item wire) {
        return wire == PowerGridCatenary.CONTACT_WIRE.get() || wire == PowerGridCatenary.RIGID_CATENARY.get() || PowerGridCatenary.isCatenaryWire(wire);
    }

    @Nullable
    public static Hit find(Level level, Frame frame, double minHeight, double maxHeight, @Nullable HangingWireEntity current) {
        // Nearly every tick the contact is still on the same span.
        if (current != null && !current.isRemoved()) {
            Hit hit = test(current, frame, minHeight, maxHeight);
            if (hit != null && hit.aside < WELL_WITHIN)
                return hit;
        }
        Vec3 middle = frame.at(0, (minHeight + maxHeight) / 2, 0);
        AABB area = new AABB(middle, middle).inflate(MAX_HALF_SPAN, MAX_HALF_SPAN / 2, MAX_HALF_SPAN);
        Hit lowest = null;
        for (HangingWireEntity wire : level.getEntitiesOfClass(HangingWireEntity.class, area)) {
            Hit hit = test(wire, frame, minHeight, maxHeight);
            if (hit != null && (lowest == null || hit.order() < lowest.order()))
                lowest = hit;
        }
        return lowest;
    }

    @Nullable
    private static Hit test(HangingWireEntity wire, Frame frame, double minHeight, double maxHeight) {
        if (!isContactWire(wire.getItem()) || wire.isOverheated())
            return null;
        var curve = wire.curveParams;
        Vec3 start = wire.terminalPos1;
        Vec3 end = wire.terminalPos2;
        if (curve == null || start == null || end == null || !curve.valid || curve.isVertical())
            return null;

        // Where the wire crosses the plane of the collector strip.
        Vec3 along = new Vec3(end.x - start.x, 0, end.z - start.z);
        double span = along.length();
        double advance = along.dot(frame.forward());
        if (Math.abs(advance) < span * MIN_ALIGNMENT)
            return null;
        double fraction = frame.base().subtract(start).dot(frame.forward()) / advance;
        if (fraction < 0 || fraction > 1)
            return null;

        double y = wire.getY() + curve.apply((fraction - 0.5) * span) - curve.thickness / 2;
        Vec3 point = new Vec3(start.x + along.x * fraction, y, start.z + along.z * fraction);
        Vec3 offset = point.subtract(frame.base());
        double height = offset.dot(frame.up());
        double aside = Math.abs(offset.dot(frame.side()));
        if (aside > HALF_WIDTH || height < minHeight || height > maxHeight)
            return null;
        return new Hit(wire, fraction, height, aside);
    }
}
