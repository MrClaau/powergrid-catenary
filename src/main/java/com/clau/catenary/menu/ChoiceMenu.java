package com.clau.catenary.menu;

import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BehaviourType;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBoard;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsFormatter;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** One of a few modes, as on the mechanical bearing. */
public class ChoiceMenu<E extends INamedIconOptions> extends HoldMenu {
    private final Supplier<List<E>> options;
    private final Supplier<E> getter;
    private final Consumer<E> setter;

    public ChoiceMenu(String label, SmartBlockEntity be, BehaviourType<?> type, MenuSlot slot, Supplier<List<E>> options, Supplier<E> getter, Consumer<E> setter) {
        this(label, be, type, 0, slot, options, getter, setter);
    }

    /** With its own number, when a block has more than one menu. */
    public ChoiceMenu(String label, SmartBlockEntity be, BehaviourType<?> type, int id, MenuSlot slot, Supplier<List<E>> options, Supplier<E> getter, Consumer<E> setter) {
        super(label, be, type, id, slot);
        this.options = options;
        this.getter = getter;
        this.setter = setter;
    }

    /** What a short click does, on the server. */
    @Override
    public ChoiceMenu<E> onClick(Consumer<Player> click) {
        super.onClick(click);
        return this;
    }

    public E get() {
        return getter.get();
    }

    @Override
    protected int value() {
        return Math.max(0, options.get().indexOf(get()));
    }

    @Override
    protected void choose(int value) {
        var all = options.get();
        setter.accept(all.get(Math.clamp(value, 0, all.size() - 1)));
    }

    @Override
    public ValueSettingsBoard createBoard(Player player, BlockHitResult hit) {
        return board(label(), options.get());
    }

    public static ValueSettingsBoard board(Component label, List<? extends INamedIconOptions> options) {
        return new ValueSettingsBoard(label, options.size() - 1, 1, List.of(Component.literal("Select")),
                new ValueSettingsFormatter.ScrollOptionSettingsFormatter(options.toArray(INamedIconOptions[]::new)));
    }
}
