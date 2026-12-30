package com.clau.catenary.interlocking;

import com.clau.catenary.menu.MenuIcon;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import com.simibubi.create.foundation.gui.AllIcons;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/** Where a switch sends the trains that come from its trunk, seen from there; {@link #OFF} is a dark screen. */
public enum Route implements StringRepresentable {
    OFF, STRAIGHT, LEFT, RIGHT;

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String key() {
        return "powergrid_catenary.route." + getSerializedName();
    }

    /** What a switch is set to: its normal way, or the other one. */
    public enum Setting implements INamedIconOptions {
        NORMAL, REVERSE;

        @Override
        public AllIcons getIcon() {
            return new MenuIcon(13 + ordinal());
        }

        @Override
        public String getTranslationKey() {
            return "powergrid_catenary.points." + name().toLowerCase(Locale.ROOT);
        }
    }
}
