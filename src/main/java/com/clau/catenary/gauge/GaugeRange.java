package com.clau.catenary.gauge;

import com.clau.catenary.contact.Metered;
import com.clau.catenary.transformer.RoofTransformerBlock;
import com.lycoris.loconautics.content.controls.panelgauge.GaugeBlockItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Links the gauges of Loconautics to the roof transformer, whichever of its blocks is clicked. Only loaded with Loconautics. */
public final class GaugeRange {
    private GaugeRange() {
    }

    public static void onUse(PlayerInteractEvent.RightClickBlock event) {
        var level = event.getLevel();
        var pos = event.getPos();
        var player = event.getEntity();
        var state = level.getBlockState(pos);
        // The gauge looks for what it can read in the block that was clicked, and the ends of the transformer have nothing.
        if (event.getItemStack().getItem() instanceof GaugeBlockItem && state.getBlock() instanceof RoofTransformerBlock) {
            var main = RoofTransformerBlock.main(pos, state);
            if (main.equals(pos) || !(level.getBlockEntity(main) instanceof Metered))
                return;
            var hit = event.getHitVec();
            event.setCancellationResult(event.getItemStack().useOn(new UseOnContext(player, event.getHand(),
                    new BlockHitResult(hit.getLocation(), hit.getDirection(), main, hit.isInside()))));
            event.setCanceled(true);
        }
    }
}
