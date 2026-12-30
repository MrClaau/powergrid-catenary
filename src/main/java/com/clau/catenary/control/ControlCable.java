package com.clau.catenary.control;

import com.clau.catenary.PowerGridCatenary;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;
import org.patryk3211.powergrid.electricity.base.IElectric;

import java.util.function.Supplier;

/** The thin cable that joins the signalling, and the rule that it goes only on control terminals. */
public final class ControlCable {
    private ControlCable() {
    }

    public static boolean is(ItemStack stack) {
        return stack.is(PowerGridCatenary.CONTROL_CABLE.get());
    }

    /**
     * For {@link IElectric#onWire}: a control cable only on a control terminal, and nothing else there.
     * @param otherwise what Power Grid does with it when it fits
     */
    public static InteractionResult onWire(IElectric block, BlockState state, UseOnContext context, int[] control, Supplier<InteractionResult> otherwise) {
        int terminal = block.terminalIndexAt(state, context.getClickLocation().subtract(
                context.getClickedPos().getX(), context.getClickedPos().getY(), context.getClickedPos().getZ()));
        if (terminal < 0)
            return otherwise.get();
        boolean forControl = false;
        for (int t : control)
            forControl |= t == terminal;
        if (forControl == is(context.getItemInHand()))
            return otherwise.get();
        IElectric.sendMessage(context, Component.translatable(forControl ? "powergrid_catenary.control.only_cable" : "powergrid_catenary.control.not_power")
                .withStyle(net.minecraft.ChatFormatting.RED));
        return InteractionResult.FAIL;
    }
}
