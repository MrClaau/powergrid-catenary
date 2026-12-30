package com.clau.catenary.gauge;

import com.clau.catenary.contact.Metered;
import com.clau.catenary.contact.Scale;
import com.lycoris.loconautics.content.controls.panel.PanelBlockEntity;
import com.lycoris.loconautics.content.controls.panel.PanelHost;
import com.lycoris.loconautics.content.quadrant.QuadrantSlot;
import com.lycoris.loconautics.content.controls.panelgauge.GaugeBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BehaviourType;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBoard;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsFormatter;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.List;

/**
 * The maximum of a Loconautics gauge that shows a pantograph or a roof transformer, one for each place on the panel.
 * It belongs to the block that is measured. Nothing is drawn over the needle. Only loaded with Loconautics.
 */
public class GaugeMenu extends BlockEntityBehaviour implements ValueSettingsBehaviour {
    private static final List<BehaviourType<GaugeMenu>> TYPES = Arrays.stream(QuadrantSlot.values())
            .map(slot -> new BehaviourType<GaugeMenu>("powergrid_catenary_gauge_" + slot.getSerializedName())).toList();

    private final PanelBlockEntity panel;
    private final QuadrantSlot slot;

    public GaugeMenu(PanelBlockEntity panel, QuadrantSlot slot) {
        super(panel);
        this.panel = panel;
        this.slot = slot;
    }

    private record Shown(Metered source, Scale scale) {
    }

    @Nullable
    private Shown shown() {
        if (!(panel.getPart(slot) instanceof GaugeBlockEntity.Gauge gauge) || panel.getLevel() == null
                || !(panel.getLevel().getBlockEntity(gauge.firebox()) instanceof Metered source))
            return null;
        Scale scale = source.readout().scaleOf(gauge.metric().getSerializedName());
        return scale == null ? null : new Shown(source, scale);
    }

    public static MutableComponent label() {
        return Component.translatable("powergrid_catenary.menu.maximum");
    }

    @Override
    public BehaviourType<?> getType() {
        return TYPES.get(slot.ordinal());
    }

    @Override
    public int netId() {
        return 1 + slot.ordinal();
    }

    @Override
    public String getClipboardKey() {
        return getType().getName();
    }

    @Override
    public boolean isActive() {
        return shown() != null;
    }

    @Override
    public boolean testHit(Vec3 hit) {
        var state = panel.getBlockState();
        return state.getBlock() instanceof PanelHost host && host.slotFor(panel, panel.getBlockPos(), state, hit) == slot;
    }

    @Override
    public ValueBoxTransform getSlotPositioning() {
        return null;
    }

    /** Gauges take labels, dyes and wrenches. */
    @Override
    public boolean bypassesInput(ItemStack stack) {
        return !stack.isEmpty();
    }

    @Override
    public ValueSettingsBoard createBoard(Player player, BlockHitResult hit) {
        Shown shown = shown();
        if (shown == null)
            return new ValueSettingsBoard(label(), 0, 1, List.of(Component.empty()), new ValueSettingsFormatter(settings -> Component.empty()));
        return new ValueSettingsBoard(label(), shown.scale.choices(), 1, List.of(Component.translatable("powergrid_catenary.menu.value")),
                new ValueSettingsFormatter(settings -> settings.value() == 0 ? Component.translatable("powergrid_catenary.menu.automatic")
                        : Component.literal(shown.source.readout().label(shown.scale, shown.scale.choice(settings.value())))));
    }

    @Override
    public ValueSettings getValueSettings() {
        Shown shown = shown();
        return new ValueSettings(0, shown == null ? 0 : shown.scale.chosen());
    }

    @Override
    public void setValueSettings(Player player, ValueSettings settings, boolean ctrl) {
        Shown shown = shown();
        // The automatic one can be chosen again, to start over.
        if (shown == null || settings.value() != 0 && settings.value() == shown.scale.chosen())
            return;
        player.displayClientMessage(shown.source.adjust(shown.scale, settings.value()), true);
        playFeedbackSound(this);
    }
}
