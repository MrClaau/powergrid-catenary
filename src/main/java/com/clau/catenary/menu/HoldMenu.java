package com.clau.catenary.menu;

import com.clau.catenary.PowerGridCatenary;
import com.simibubi.create.AllItems;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BehaviourType;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.function.BooleanSupplier;

/**
 * Something about a block that is set by holding the button on it, on the screen Create has for that. The block keeps the value.
 * It is not one of the scroll values of Create, because those hide what the goggles show for as long as they are pointed at.
 */
public abstract class HoldMenu extends BlockEntityBehaviour implements ValueSettingsBehaviour {
    private final BehaviourType<?> type;
    private final int id;
    private final MutableComponent label;
    private final MenuSlot slot;
    private BooleanSupplier active = () -> true;
    private java.util.function.Consumer<Player> click = player -> {};

    protected HoldMenu(String label, SmartBlockEntity be, BehaviourType<?> type, int id, MenuSlot slot) {
        super(be);
        this.type = type;
        this.id = id;
        this.label = Component.translatable(label);
        this.slot = slot;
    }

    public HoldMenu onlyWhen(BooleanSupplier active) {
        this.active = active;
        return this;
    }

    /** What a short click does, on the server. */
    public HoldMenu onClick(java.util.function.Consumer<Player> click) {
        this.click = click;
        return this;
    }

    @Override
    public void onShortInteract(Player player, net.minecraft.world.InteractionHand hand, net.minecraft.core.Direction side, net.minecraft.world.phys.BlockHitResult hit) {
        if (!getWorld().isClientSide)
            click.accept(player);
    }

    public MutableComponent label() {
        return label;
    }

    protected abstract int value();

    protected abstract void choose(int value);

    @Override
    public ValueSettings getValueSettings() {
        return new ValueSettings(0, value());
    }

    @Override
    public void setValueSettings(Player player, ValueSettings settings, boolean ctrl) {
        if (settings.value() == value())
            return;
        choose(settings.value());
        playFeedbackSound(this);
    }

    @Override
    public BehaviourType<?> getType() {
        return type;
    }

    @Override
    public int netId() {
        return id;
    }

    @Override
    public String getClipboardKey() {
        return type.getName();
    }

    @Override
    public boolean isActive() {
        return active.getAsBoolean();
    }

    @Override
    public ValueBoxTransform getSlotPositioning() {
        return slot;
    }

    @Override
    public boolean testHit(Vec3 hit) {
        BlockPos pos = getPos();
        return slot.testHit(getWorld(), pos, blockEntity.getBlockState(), hit.subtract(Vec3.atLowerCornerOf(pos)));
    }

    /** Not with things that do something of their own on these blocks: blocks, dyes, wires, light bulbs and wrenches. */
    @Override
    public boolean bypassesInput(ItemStack stack) {
        if (stack.isEmpty())
            return false;
        String mod = BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace();
        return stack.getItem() instanceof BlockItem || stack.getItem() instanceof DyeItem || AllItems.WRENCH.isIn(stack)
                || mod.equals("powergrid") || mod.equals(PowerGridCatenary.ID);
    }
}
