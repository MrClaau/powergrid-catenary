package com.clau.catenary.mixin;

import com.clau.catenary.travel.TravellingCables;
import com.lycoris.loconautics.common.sable.SableTeleportation;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.server.level.ServerLevel;
import org.joml.Quaterniondc;
import org.joml.Vector3dc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The cables of Power Grid go with a carriage that Loconautics takes to another dimension, or to another place. */
@Mixin(value = SableTeleportation.class, remap = false)
public class TeleportCablesMixin {
    private static final String TELEPORT = "teleport(Ldev/ryanhcode/sable/sublevel/ServerSubLevel;Lnet/minecraft/server/level/ServerLevel;Lorg/joml/Vector3dc;Lorg/joml/Quaterniondc;"
            + "Lcom/lycoris/loconautics/common/sable/SableTeleportation$PlotSlot;)Lcom/lycoris/loconautics/common/sable/SableTeleportation$Result;";

    /** Nothing can refuse the move any more: from here the carriage is removed and loaded again, there or back here. */
    @Inject(method = TELEPORT, at = @At(value = "INVOKE", target = "Ldev/ryanhcode/sable/api/sublevel/ServerSubLevelContainer;removeSubLevel("
            + "Ldev/ryanhcode/sable/sublevel/SubLevel;Ldev/ryanhcode/sable/sublevel/storage/SubLevelRemovalReason;)V"))
    private static void powergrid_catenary$take(ServerSubLevel body, ServerLevel to, Vector3dc position, Quaterniondc orient, SableTeleportation.PlotSlot slot,
                                                CallbackInfoReturnable<SableTeleportation.Result> cir) {
        TravellingCables.take(body);
    }

    @Inject(method = TELEPORT, at = @At("RETURN"))
    private static void powergrid_catenary$put(ServerSubLevel body, ServerLevel to, Vector3dc position, Quaterniondc orient, SableTeleportation.PlotSlot slot,
                                               CallbackInfoReturnable<SableTeleportation.Result> cir) {
        SableTeleportation.Result result = cir.getReturnValue();
        if (result.moved() != null) {
            Vector3dc shift = result.plotShift();
            TravellingCables.put(body.getUniqueId(), result.moved().getLevel(), shift == null ? 0 : (int) Math.round(shift.x()), shift == null ? 0 : (int) Math.round(shift.z()));
        } else {
            // Refused or put back where it was; or lost, and then its cables fall as wire.
            TravellingCables.put(body.getUniqueId(), result.lost() ? null : body.getLevel(), 0, 0);
        }
    }
}
