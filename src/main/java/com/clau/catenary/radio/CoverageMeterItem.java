package com.clau.catenary.radio;

import com.clau.catenary.onboard.RadioBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.List;

/**
 * A coverage meter for the radio, as the handset a real radio engineer walks the line with. Held in either hand it
 * tells, on the line over the hotbar, what it is pointed at: an antenna by the track, how that antenna is; the antenna
 * of a train, whether an antenna by the track hears that place, and which one; and anything else, the same for where
 * its bearer stands. Used, it writes the same in the chat, where it stays.
 */
public class CoverageMeterItem extends Item {
    /** From how far it knows the antenna it is pointed at, in blocks, and how often it tells, in ticks. */
    private static final double SIGHT = 24;
    private static final int EVERY = 10;

    public CoverageMeterItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (level.isClientSide || !(entity instanceof ServerPlayer player) || (level.getGameTime() + player.getId()) % EVERY != 0)
            return;
        if (player.getMainHandItem() == stack || player.getOffhandItem() == stack)
            player.displayClientMessage(reading(player), true);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide)
            player.displayClientMessage(reading(player), false);
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!context.getLevel().isClientSide && context.getPlayer() != null)
            context.getPlayer().displayClientMessage(reading(context.getPlayer()), false);
        return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
    }

    /** What it reads for this player now. */
    public static Component reading(Player player) {
        Level level = player.level();
        HitResult hit = player.pick(SIGHT, 1, false);
        if (hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK) {
            BlockPos pos = block.getBlockPos();
            BlockState state = level.getBlockState(pos);
            TrackAntennaBlockEntity antenna = state.getBlock() instanceof TrackAntennaPartBlock ? TrackAntennaPartBlock.antenna(level, pos, state)
                    : level.getBlockEntity(pos) instanceof TrackAntennaBlockEntity found ? found : null;
            if (antenna != null)
                return antenna(antenna);
            if (level.getBlockEntity(pos) instanceof RadioBlockEntity radio)
                return coverage(Radio.coverage(level, radio.where()), "powergrid_catenary.meter.train");
        }
        return coverage(Radio.coverage(level, player.position()), "powergrid_catenary.meter.here");
    }

    /** How an antenna by the track is: whether it has power and a signal manager, and how many trains it hears. */
    public static Component antenna(TrackAntennaBlockEntity antenna) {
        if (!antenna.powered())
            return Component.translatable("powergrid_catenary.meter.antenna.no_power").withStyle(ChatFormatting.RED);
        int trains = antenna.heard().size(), range = (int) Radio.RANGE;
        MutableComponent state = antenna.wired() ? Component.translatable("powergrid_catenary.meter.antenna.ok", trains, range).withStyle(ChatFormatting.GREEN)
                : Component.translatable("powergrid_catenary.meter.antenna.no_manager", trains, range).withStyle(ChatFormatting.GOLD);
        return state.append(Component.literal(" · ").withStyle(ChatFormatting.DARK_GRAY)).append(antenna.linkLine());
    }

    /** Whether a place is heard, and by which antenna. */
    public static Component coverage(Radio.Coverage coverage, String place) {
        MutableComponent where = Component.translatable(place);
        TrackAntennaBlockEntity best = coverage.best();
        if (best != null) {
            String at = best.getBlockPos().toShortString();
            int blocks = (int) Math.round(coverage.distanceTo(best)), others = coverage.hearing().size() - 1;
            if (!best.wired())
                return Component.translatable("powergrid_catenary.meter.unmanaged", where, at, blocks).withStyle(ChatFormatting.GOLD);
            return Component.translatable(others > 0 ? "powergrid_catenary.meter.covered_more" : "powergrid_catenary.meter.covered", where, at, blocks, others)
                    .withStyle(ChatFormatting.GREEN);
        }
        if (coverage.nearest() == null)
            return Component.translatable("powergrid_catenary.meter.none", where).withStyle(ChatFormatting.RED);
        String at = coverage.nearest().toShortString();
        int blocks = (int) Math.round(coverage.distance());
        if (coverage.distance() <= Radio.RANGE)
            return Component.translatable("powergrid_catenary.meter.dead", where, at, blocks).withStyle(ChatFormatting.RED);
        return Component.translatable("powergrid_catenary.meter.far", where, at, blocks, (int) Radio.RANGE).withStyle(ChatFormatting.RED);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Component.translatable("powergrid_catenary.meter.hint").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("powergrid_catenary.meter.hint.use").withStyle(ChatFormatting.GRAY));
    }
}
