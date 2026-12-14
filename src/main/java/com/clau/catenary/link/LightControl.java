package com.clau.catenary.link;

import com.clau.catenary.menu.MenuIcon;
import com.mojang.serialization.Codec;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import com.simibubi.create.foundation.gui.AllIcons;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

/** What a switch or a lever on a panel does with the lamp it is linked to. */
public enum LightControl implements StringRepresentable, INamedIconOptions {
    BRIGHTNESS("brightness", 0), TILT("tilt", 2);

    public static final Codec<LightControl> CODEC = StringRepresentable.fromEnum(LightControl::values);
    public static final StreamCodec<ByteBuf, LightControl> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(i -> values()[Math.clamp(i, 0, 1)], LightControl::ordinal);

    private final String name;
    private final int icon;

    LightControl(String name, int icon) {
        this.name = name;
        this.icon = icon;
    }

    @Override
    public String getSerializedName() {
        return name;
    }

    @Override
    public AllIcons getIcon() {
        return new MenuIcon(icon);
    }

    @Override
    public String getTranslationKey() {
        return "powergrid_catenary.link." + name;
    }
}
