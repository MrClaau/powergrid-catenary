package com.clau.catenary.client;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.thirdrail.Anchor;
import com.clau.catenary.thirdrail.RailLayout;
import com.clau.catenary.thirdrail.ThirdRailItem;
import net.createmod.catnip.outliner.Outliner;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.jetbrains.annotations.Nullable;

/** With a third rail in hand, shows where it would go before it is laid. */
@EventBusSubscriber(modid = PowerGridCatenary.ID, value = Dist.CLIENT)
public final class RailPreview {
    private static final int GOOD = 0x95CD41, BAD = 0xEA5C2B, GAP = 0x808080;
    /** Ticks until the way is worked out anew, if nothing else changes. */
    private static final int PATIENCE = 10;

    @Nullable
    private static RailLayout layout;
    @Nullable
    private static Anchor from, to;
    private static int age;

    private RailPreview() {
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (mc.level == null || player == null || player.isSpectator() || !player.getMainHandItem().is(PowerGridCatenary.THIRD_RAIL)) {
            layout = null;
            return;
        }
        Anchor start = player.getMainHandItem().get(PowerGridCatenary.RAIL_START);
        Anchor here = mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
                ? Anchor.at(mc.level, hit.getBlockPos(), hit.getLocation(), player.getEyePosition()) : null;
        if (here != null)
            mark("end", here.rail(), GOOD);
        if (start == null) {
            layout = null;
            return;
        }
        mark("start", start.rail(), GOOD);
        if (here == null) {
            layout = null;
            return;
        }
        if (layout == null || !start.equals(from) || ++age > PATIENCE || to == null || !to.post().equals(here.post()) || to.rail().distanceTo(here.rail()) > 0.05) {
            layout = RailLayout.between(mc.level, start, here);
            from = start;
            to = here;
            age = 0;
        }
        show(player, layout);
    }

    private static void show(LocalPlayer player, RailLayout layout) {
        boolean good = layout.problem() == null;
        var points = layout.points();
        // Straight stretches in one line.
        int line = 0;
        for (int i = 0; i < points.size() - 1; ) {
            boolean live = points.get(i).live() && points.get(i + 1).live();
            int end = i + 1;
            while (end < points.size() - 1 && (points.get(end).live() && points.get(end + 1).live()) == live
                    && points.get(end).rail().subtract(points.get(i).rail()).normalize().dot(points.get(end + 1).rail().subtract(points.get(end).rail()).normalize()) > 0.9995)
                end++;
            Outliner.getInstance().showLine("third_rail_" + line++, points.get(i).rail(), points.get(end).rail())
                    .lineWidth(live ? 1 / 12f : 1 / 32f).colored(!good ? BAD : live ? GOOD : GAP);
            i = end;
        }
        for (var post : layout.posts())
            if (!post.existing())
                Outliner.getInstance().showAABB("third_rail_post_" + post.index(), new AABB(post.pos()).contract(0, 0.6, 0).deflate(0.2, 0, 0.2))
                        .lineWidth(1 / 32f).colored(GOOD);
        player.displayClientMessage(good ? ThirdRailItem.summary(layout).withStyle(ChatFormatting.GREEN) : ThirdRailItem.problem(layout.problem()), true);
    }

    private static void mark(String name, Vec3 at, int colour) {
        Outliner.getInstance().showAABB("third_rail_" + name, new AABB(at, at).inflate(0.12)).lineWidth(1 / 24f).colored(colour);
    }
}
