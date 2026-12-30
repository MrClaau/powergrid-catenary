package com.clau.catenary.client;

import com.clau.catenary.interlocking.BladeRails;
import com.clau.catenary.interlocking.Junction;
import com.clau.catenary.interlocking.OtherSwitches;
import com.clau.catenary.interlocking.PointMachineBlockEntity;
import com.clau.catenary.interlocking.Route;
import com.clau.catenary.interlocking.Turnout;
import com.clau.catenary.interlocking.TurnoutLines;
import com.clau.catenary.interlocking.TurnoutView;
import com.clau.catenary.PowerGridCatenary;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.HashMap;
import java.util.Map;

/**
 * The switches of our track that the stand of another mod works, on the client: see {@link OtherSwitches}. A point
 * machine of ours is told the shape of its switch by the server; a stand that is not ours is told nothing, so here it
 * is worked out from the track as the client has it, once a second, and which way the stand is set to every tick.
 */
@EventBusSubscriber(modid = PowerGridCatenary.ID, value = Dist.CLIENT)
public final class OtherStands {
    /** How long the blades take to go over, in ticks: a lever thrown by hand is quicker than a motor. */
    private static final int THROW = 10;
    /** How often a stand looks at its fork again, in ticks. */
    private static final int EVERY = 20;
    private static final float[] NO_LINE = new float[0];
    private static final Map<BlockPos, Stand> STANDS = new HashMap<>();

    private static final class Stand implements TurnoutView {
        final SmartBlockEntity block;
        /** What is drawn for it, or {@code null}: nearly always, as most stands are on a track that is not ours. */
        TurnoutLines.Shape shape;
        Junction junction;
        Turnout turnout;
        float thrown, thrownBefore;
        boolean drawn;
        /** When it last looked at its fork, by the clock of the world; not yet if {@link #fresh}. */
        long looked;
        boolean fresh = true;

        Stand(SmartBlockEntity block) {
            this.block = block;
        }

        /** Looks at its fork again. @return whether what is drawn for it changed */
        boolean look() {
            Junction found = OtherSwitches.junction(block);
            TurnoutLines.Shape now = found == null ? null : TurnoutLines.of(block.getLevel(), found, block.getBlockPos());
            // Nothing on a track that is not ours, nor where a point machine of ours has the fork: that one draws it.
            if (now != null && (now.blades().none() || OtherSwitches.setting(block, found) == null || claimed(found)))
                now = null;
            junction = now == null ? null : found;
            if (now == null ? shape == null : now.same(shape))
                return false;
            shape = now;
            turnout = null;
            drawn = false;
            HiddenRails.set(block.getBlockPos(), now == null ? null : now.blades());
            return true;
        }

        private boolean claimed(Junction found) {
            Vec3 fork = found.position();
            for (BlockPos teller : HiddenRails.tellers())
                if (block.getLevel().getBlockEntity(teller) instanceof PointMachineBlockEntity machine && !machine.blades().none()) {
                    float[] line = machine.line(Route.Setting.NORMAL);
                    if (line.length >= 3 && fork.distanceToSqr(teller.getX() + line[0], teller.getY() + line[1], teller.getZ() + line[2]) < 0.01)
                        return true;
                }
            return false;
        }

        void move() {
            Route.Setting set = junction == null ? null : OtherSwitches.setting(block, junction);
            // A stand that says nothing for a moment leaves its blades where they are.
            float to = set == null ? thrown : set == Route.Setting.REVERSE ? 1 : 0;
            thrownBefore = drawn ? thrown : to;
            thrown = drawn ? Math.clamp(to, thrown - 1f / THROW, thrown + 1f / THROW) : to;
            drawn = true;
        }

        @Override
        public BladeRails blades() {
            return shape == null ? BladeRails.NONE : shape.blades();
        }

        @Override
        public float[] line(Route.Setting way) {
            return shape == null ? NO_LINE : way == Route.Setting.NORMAL ? shape.normal() : shape.reverse();
        }

        @Override
        public float thrown(float partialTicks) {
            return thrownBefore + (thrown - thrownBefore) * partialTicks;
        }

        @Override
        public Turnout turnout() {
            if (shape == null)
                return null;
            if (turnout == null && shape.normal().length >= 6 && shape.reverse().length >= 6)
                turnout = new Turnout(shape.normal(), shape.reverse(), shape.blades().side());
            return turnout;
        }

        @Override
        public BlockPos origin() {
            return block.getBlockPos();
        }

        @Override
        public Level world() {
            return block.getLevel();
        }
    }

    private OtherStands() {
    }

    static void init() {
        OtherSwitches.ticked = OtherStands::tick;
        OtherSwitches.reach = OtherStands::reach;
    }

    /** Every tick of a stand, in the world that is played in: not in the ones a ponder or a schematic shows. */
    private static boolean tick(SmartBlockEntity block) {
        Level level = block.getLevel();
        if (level == null || level != Minecraft.getInstance().level)
            return false;
        BlockPos pos = block.getBlockPos();
        Stand stand = STANDS.get(pos);
        if (stand == null || stand.block != block) {
            if (stand != null)
                HiddenRails.set(pos, null);
            stand = new Stand(block);
            STANDS.put(pos.immutable(), stand);
        }
        long now = level.getGameTime();
        boolean changed = false;
        if (stand.fresh || now - stand.looked >= EVERY || now < stand.looked) {
            stand.fresh = false;
            stand.looked = now;
            changed = stand.look();
        }
        stand.move();
        return changed;
    }

    /** All that is drawn for a stand lies in this box: the stand itself and its switch, which is blocks away. */
    private static AABB reach(SmartBlockEntity block, AABB box) {
        Stand stand = STANDS.get(block.getBlockPos());
        if (stand == null || stand.block != block || stand.shape == null)
            return box;
        BlockPos from = block.getBlockPos();
        for (float[] line : new float[][]{stand.shape.normal(), stand.shape.reverse()})
            for (int i = 0; i + 2 < line.length; i += 3)
                box = box.minmax(new AABB(from).move(line[i], line[i + 1], line[i + 2]).inflate(4, 2, 4));
        return box;
    }

    /** From the renderer of that mod, after it drew the stand: the switch, from the corner of the block of the stand. */
    public static void draw(SmartBlockEntity block, float partialTicks, PoseStack pose, MultiBufferSource buffers) {
        Stand stand = STANDS.get(block.getBlockPos());
        if (stand != null && stand.block == block && stand.shape != null)
            Blades.draw(stand, partialTicks, pose, buffers);
    }

    /** A stand that is gone, broken or with its chunk, gives its rails back. */
    @SubscribeEvent
    static void sweep(ClientTickEvent.Post event) {
        Level level = Minecraft.getInstance().level;
        if (STANDS.isEmpty() || level == null || level.getGameTime() % EVERY != 0)
            return;
        STANDS.entrySet().removeIf(entry -> {
            SmartBlockEntity block = entry.getValue().block;
            if (!block.isRemoved() && block.getLevel() == level)
                return false;
            HiddenRails.set(entry.getKey(), null);
            return true;
        });
    }

    static void clear() {
        STANDS.clear();
    }
}
