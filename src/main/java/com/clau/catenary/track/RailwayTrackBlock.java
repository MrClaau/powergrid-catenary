package com.clau.catenary.track;

import com.simibubi.create.content.trains.track.TrackBlock;
import com.simibubi.create.content.trains.track.TrackMaterial;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.ItemAbilities;

/**
 * The block of the track of this mod. It does all that the track of Create does, and one thing more: a click with a
 * whole block on it makes its sleepers look like that block, as a copycat block takes its look, and one with an axe
 * gives them their own look back. The block is not used up: it is only a look.
 */
public class RailwayTrackBlock extends TrackBlock {
    /** When each player last clicked a piece with a block or an axe, in ticks of the game, and how long a held button counts as one click. */
    private static final java.util.Map<Player, Long> CLICKED = new java.util.WeakHashMap<>();
    private static final int HELD = 8;

    public RailwayTrackBlock(Properties properties, TrackMaterial material) {
        super(properties, material);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        boolean axe = stack.canPerformAction(ItemAbilities.AXE_STRIP);
        BlockState look = stack.getItem() instanceof BlockItem item && Sleepers.fits(item.getBlock()) ? item.getBlock().defaultBlockState() : null;
        // Only what is in the main hand: the other one often holds a block for something else, as to pave under the track.
        if (look == null && !axe || hand != InteractionHand.MAIN_HAND)
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        if (level instanceof ServerLevel server) {
            // A button held down clicks again and again: that paints piece after piece as the player looks along the
            // track, but it is not the second click that carries the look along.
            Long last = CLICKED.put(player, level.getGameTime());
            int changed = Sleepers.paint(server, pos, look, last == null || level.getGameTime() - last >= HELD);
            if (changed > 0)
                level.playSound(null, pos, look != null ? look.getSoundType(level, pos, player).getPlaceSound() : SoundEvents.AXE_STRIP, SoundSource.BLOCKS, 1, 1);
            if (changed > 1)
                player.displayClientMessage(Component.translatable("powergrid_catenary.track.sleepers", changed), true);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (level instanceof ServerLevel server && !(newState.getBlock() instanceof RailwayTrackBlock))
            Sleepers.forget(server, pos);
        super.onRemove(state, level, pos, newState, moved);
    }
}
