package com.clau.catenary.mixin;

import com.clau.catenary.track.Railway;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.trains.track.TrackPlacement;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * How Create lays a stretch of track between two clicks. With its own track it makes every curve and every slope the
 * least size it allows and fills what is left over with straight track; holding the sprint key makes it use all the
 * room instead. A railway is laid the other way round: its curves are as wide and its slopes as long as the two clicks
 * allow, and the sprint key gives the tight ones. And it reaches farther between the two clicks than Create is set to,
 * which is what a long slope needs. Only with the track of this mod in hand: the others are laid as ever.
 */
@Mixin(value = TrackPlacement.class, remap = false)
public class TrackPlacementMixin {
    /** The last of the two booleans it is given: whether to use all the room. */
    @ModifyVariable(method = "tryConnect", at = @At("HEAD"), argsOnly = true, ordinal = 1, require = 0)
    private static boolean catenary$wide(boolean all, Level level, Player player, BlockPos pos, BlockState state, ItemStack stack) {
        return Railway.is(stack) ? !all : all;
    }

    /** The first whole number it reads is how far apart the two clicks may be, from the settings of Create. */
    @ModifyExpressionValue(method = "tryConnect", require = 0, at = @At(value = "INVOKE", target = "Ljava/lang/Integer;intValue()I", ordinal = 0))
    private static int catenary$reach(int reach, @Local(argsOnly = true) ItemStack stack) {
        return Railway.is(stack) ? Math.max(reach, Railway.REACH) : reach;
    }
}
