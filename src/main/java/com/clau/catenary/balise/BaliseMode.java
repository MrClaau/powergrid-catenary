package com.clau.catenary.balise;

import com.clau.catenary.menu.MenuIcon;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import com.simibubi.create.foundation.gui.AllIcons;

import java.util.Locale;

/** Whether what a balise says only shows up in the cab, or the train obeys it, braking by itself if need be. */
public enum BaliseMode implements INamedIconOptions {
    INFORM, ACT;

    @Override
    public AllIcons getIcon() {
        return new MenuIcon(11 + ordinal());
    }

    @Override
    public String getTranslationKey() {
        return "powergrid_catenary.balise.mode." + name().toLowerCase(Locale.ROOT);
    }
}
