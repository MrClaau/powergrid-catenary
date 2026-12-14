package com.clau.catenary.menu;

import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BehaviourType;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBoard;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsFormatter;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;

import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.IntSupplier;

/** An amount on a bar, as on the creative motor, in steps from 0. */
public class BarMenu extends HoldMenu {
    private final int max, milestone;
    private final IntSupplier getter;
    private final IntConsumer setter;
    private final IntFunction<String> text;

    public BarMenu(String label, SmartBlockEntity be, BehaviourType<?> type, int id, MenuSlot slot, int max, int milestone,
                   IntSupplier getter, IntConsumer setter, IntFunction<String> text) {
        super(label, be, type, id, slot);
        this.max = max;
        this.milestone = milestone;
        this.getter = getter;
        this.setter = setter;
        this.text = text;
    }

    @Override
    protected int value() {
        return getter.getAsInt();
    }

    @Override
    protected void choose(int value) {
        setter.accept(Math.clamp(value, 0, max));
    }

    public String text() {
        return text.apply(value());
    }

    @Override
    public ValueSettingsBoard createBoard(Player player, BlockHitResult hit) {
        return new ValueSettingsBoard(label(), max, milestone, List.of(Component.translatable("powergrid_catenary.menu.value")),
                new ValueSettingsFormatter(settings -> Component.literal(text.apply(settings.value()))));
    }
}
