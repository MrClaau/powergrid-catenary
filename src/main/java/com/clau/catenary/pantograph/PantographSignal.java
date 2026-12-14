package com.clau.catenary.pantograph;

import com.clau.catenary.menu.MenuIcon;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import com.simibubi.create.foundation.gui.AllIcons;

/** What a redstone signal does with a pantograph. */
public enum PantographSignal implements INamedIconOptions {
    LOWERS, RAISES;

    @Override
    public AllIcons getIcon() {
        return new MenuIcon(4 + ordinal());
    }

    @Override
    public String getTranslationKey() {
        return "powergrid_catenary.pantograph.signal_" + (this == RAISES ? "raises" : "lowers");
    }
}
