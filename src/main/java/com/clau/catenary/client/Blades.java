package com.clau.catenary.client;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.interlocking.BladeRails;
import com.clau.catenary.interlocking.TurnoutView;
import com.clau.catenary.interlocking.Route;
import com.clau.catenary.interlocking.Way;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.phys.Vec3;

/**
 * The blades of a switch on our track, where a point machine works a fork: see {@link BladeRails}. The two lengths of
 * rail they are made of are not drawn with the track, so each blade is all there is of its rail: it has the foot, the
 * web and the head of the rails of the track, is planed thin and a little low towards its tip, and ends where the rail
 * of the track goes on. The one whose way is open lies beside the head of the outer rail of the other way; the other
 * one stands off its own. They are tied by stretcher bars, slide on plates on the sleepers and are pushed by a rod from
 * the side the machine is on.
 */
final class Blades {
    private static final ResourceLocation TOP = picture("blade_top"), SIDE = picture("blade_side"), WEB = picture("blade_web"),
            FOOT = picture("blade_foot"), ROD = picture("blade_rod");
    private static final double PIXEL = 1 / 16.0;
    /** How far the tip of the open blade stands off where it lies when closed. */
    private static final double GAP = 4.5 * PIXEL;
    /** How wide the head of a rail is, and at the tip of a blade; and over how many blocks a blade grows whole. */
    private static final double HEAD = 2 * PIXEL, TIP = 0.75 * PIXEL, TAPER = 1.75;
    /** Above the floor of the track, as the rails of the track have them: where the foot, the web and the head start, and the top. */
    private static final double FOOT_FROM = 2 * PIXEL, WEB_FROM = 2.75 * PIXEL, HEAD_FROM = 4.25 * PIXEL, TOP_AT = 5.5 * PIXEL;
    /** How much lower the tip is, half the foot and half the web. */
    private static final double LOW = 0.5 * PIXEL, FOOT_HALF = 1.75 * PIXEL, WEB_HALF = 0.5 * PIXEL;
    private static final double EVERY = 0.5, FIRST = 0.1;
    private static final Vec3 UP = new Vec3(0, 1, 0);

    private Blades() {
    }

    private static ResourceLocation picture(String name) {
        return ResourceLocation.fromNamespaceAndPath(PowerGridCatenary.ID, "block/track/" + name);
    }

    /**
     * One blade.
     * @param way    the way it is the rail of, and the other one
     * @param rail   where its rail is, to the right of the middle of its way
     * @param inward 1 if the middle of its way is to its right, -1 to its left
     * @param open   from 0, lying closed, to 1, standing off
     * @param heel   how far from the fork it stops moving, and how far it reaches
     */
    private record Blade(Way way, Way other, double rail, double inward, double open, double heel, double reach) {
        /** How far its own rail is there from the outer rail of the other way, which it lies against. */
        double apart(double d) {
            Vec3 own = way.rail(d, rail), outer = other.rail(d, rail);
            return Math.hypot(own.x - outer.x, own.z - outer.z);
        }

        double head(double d) {
            return TIP + (HEAD - TIP) * Math.min(1, d / TAPER);
        }

        /** Closed, it lies beside the head of the outer rail for as long as the two would otherwise be one. */
        double beside(double d) {
            return Math.max(0, HEAD / 2 + head(d) / 2 - apart(d));
        }

        Vec3 at(double d) {
            return way.rail(d, rail + inward * (beside(d) + open * GAP * Math.max(0, 1 - d / heel)));
        }

        double top(double d) {
            return TOP_AT - LOW * Math.max(0, 1 - d / TAPER);
        }

        /** Its foot is planed away too, where the foot of the outer rail is. */
        double foot(double d) {
            return Math.clamp(apart(d) + beside(d) - 2.25 * PIXEL, 0, FOOT_HALF);
        }
    }

    static void draw(TurnoutView machine, float partialTicks, PoseStack pose, MultiBufferSource buffers) {
        BladeRails rails = machine.blades();
        if (rails.none() || machine.world() == null)
            return;
        Way normal = new Way(machine.line(Route.Setting.NORMAL)), reverse = new Way(machine.line(Route.Setting.REVERSE));
        if (normal.length < 1 || reverse.length < 1)
            return;
        double gauge = HiddenRails.GAUGE, side = rails.side(), heel = Math.max(rails.heel(), 0.5), thrown = machine.thrown(partialTicks);
        // Each one stands off towards the middle of its own way; both go the same way over.
        Blade first = new Blade(normal, reverse, side * gauge, -side, thrown, heel, rails.normal());
        Blade second = new Blade(reverse, normal, -side * gauge, side, 1 - thrown, heel, rails.reverse());

        var atlas = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS);
        BlockPos from = machine.origin();
        Vec3 toe = normal.at(Math.min(1, normal.length));
        int light = LevelRenderer.getLightColor(machine.world(), BlockPos.containing(from.getX() + toe.x, from.getY() + toe.y + 0.6, from.getZ() + toe.z));
        Brush top = new Brush(pose, buffers.getBuffer(RenderType.entitySolid(InventoryMenu.BLOCK_ATLAS)), atlas.apply(TOP), light, OverlayTexture.NO_OVERLAY).shade();
        Brush steel = top.with(atlas.apply(SIDE)), web = top.with(atlas.apply(WEB)), foot = top.with(atlas.apply(FOOT)), rod = top.with(atlas.apply(ROD));

        for (Blade blade : new Blade[]{first, second}) {
            double before = FIRST;
            for (double d = EVERY; before < blade.reach - 1e-6; d += EVERY) {
                double here = Math.min(d, blade.reach);
                if (here - before < 1e-6)
                    continue;
                Vec3 a = blade.at(before), b = blade.at(here), ra = blade.way.right(before), rb = blade.way.right(here);
                double webA = Math.min(WEB_HALF, blade.head(before) / 2), webB = Math.min(WEB_HALF, blade.head(here) / 2);
                length(top, steel, a, ra, blade.head(before) / 2, HEAD_FROM, blade.top(before), b, rb, blade.head(here) / 2, HEAD_FROM, blade.top(here), before == FIRST);
                length(null, web, a, ra, webA, WEB_FROM, HEAD_FROM, b, rb, webB, WEB_FROM, HEAD_FROM, before == FIRST);
                if (blade.foot(before) > 0.02 * PIXEL || blade.foot(here) > 0.02 * PIXEL)
                    length(foot, foot, a, ra, blade.foot(before), FOOT_FROM, WEB_FROM, b, rb, blade.foot(here), FOOT_FROM, WEB_FROM, false);
                before = here;
            }
            // The plates it slides on, one on each sleeper: two to a block, as the sleepers are.
            for (double d = 0.25; d < heel - 0.4 && d < blade.reach; d += 0.5) {
                double closed = blade.beside(d), swept = GAP * Math.max(0, 1 - d / heel);
                Vec3 lift = new Vec3(0, FOOT_FROM + 0.15 * PIXEL, 0);
                rod.bar(blade.way.rail(d, blade.rail + blade.inward * (closed - 1.25 * PIXEL)).add(lift),
                        blade.way.rail(d, blade.rail + blade.inward * (closed + swept + 1.5 * PIXEL)).add(lift), 0.3 * PIXEL, 3 * PIXEL);
            }
        }

        // The bars that tie them, between sleepers, and the rod the machine moves them by, on its own side of the track.
        double reach = Math.min(first.reach, second.reach);
        Vec3 lift = new Vec3(0, FOOT_FROM + 0.45 * PIXEL, 0);
        for (double d : heel > 2.4 ? new double[]{0.5, 1.5} : new double[]{0.5}) {
            if (d >= reach)
                continue;
            Vec3 a = first.at(d).add(lift), b = second.at(d).add(lift);
            Vec3 along = b.subtract(a).normalize().scale(1.5 * PIXEL);
            rod.bar(a.subtract(along), b.add(along), 0.8 * PIXEL, PIXEL);
        }
        double at = Math.min(1.0, reach);
        Vec3 middle = normal.at(at), right = normal.right(at);
        double machineSide = Math.signum(new Vec3(0.5, middle.y, 0.5).subtract(middle).dot(right));
        if (machineSide == 0)
            machineSide = side;
        Blade near = machineSide == side ? first : second;
        Vec3 inner = near.at(at).add(lift), outer = middle.add(right.scale(machineSide * (gauge + 1.0))).add(lift);
        rod.bar(inner, outer, 0.8 * PIXEL, PIXEL);
        // Where the rod goes into its drive, beside the track.
        Vec3 box = outer.add(0, 0.6 * PIXEL, 0);
        rod.bar(box.subtract(right.scale(2.5 * PIXEL)), box.add(right.scale(2.5 * PIXEL)), 2.4 * PIXEL, 3.5 * PIXEL);
        Frogs.draw(machine, rails, new Frogs.Steel(top, steel, web, foot, rod));
    }

    /**
     * A length of something with square corners, between two places along a blade.
     * @param a      the middle of it at the floor of the track, at one end
     * @param ra     to the right there
     * @param halfA  half its width there
     * @param fromA  where it starts and ends above the floor there
     * @param cap    whether its near end is closed
     */
    static void length(Brush top, Brush sides, Vec3 a, Vec3 ra, double halfA, double fromA, double toA,
                               Vec3 b, Vec3 rb, double halfB, double fromB, double toB, boolean cap) {
        Vec3 aLeft = a.subtract(ra.scale(halfA)), aRight = a.add(ra.scale(halfA)), bLeft = b.subtract(rb.scale(halfB)), bRight = b.add(rb.scale(halfB));
        Vec3 aLeftTop = aLeft.add(0, toA, 0), aRightTop = aRight.add(0, toA, 0), bLeftTop = bLeft.add(0, toB, 0), bRightTop = bRight.add(0, toB, 0);
        Vec3 aLeftLow = aLeft.add(0, fromA, 0), aRightLow = aRight.add(0, fromA, 0), bLeftLow = bLeft.add(0, fromB, 0), bRightLow = bRight.add(0, fromB, 0);
        double length = a.distanceTo(b), high = (toA - fromA + toB - fromB) / 2;
        Vec3 across = ra.add(rb).normalize();
        if (top != null)
            top.quad(UP, length, halfA + halfB, aLeftTop, aRightTop, bRightTop, bLeftTop);
        sides.quad(across, length, high, aRightTop, aRightLow, bRightLow, bRightTop);
        sides.quad(across.scale(-1), length, high, aLeftTop, aLeftLow, bLeftLow, bLeftTop);
        if (cap)
            sides.quad(a.subtract(b).normalize(), toA - fromA, 2 * halfA, aLeftTop, aLeftLow, aRightLow, aRightTop);
    }
}
