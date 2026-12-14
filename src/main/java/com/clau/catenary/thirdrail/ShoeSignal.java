package com.clau.catenary.thirdrail;

import com.clau.catenary.menu.MenuIcon;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import com.simibubi.create.foundation.gui.AllIcons;

/** What a redstone signal does with a third rail shoe. */
public enum ShoeSignal implements INamedIconOptions {
    RETRACTS, DEPLOYS;

    @Override
    public AllIcons getIcon() {
        return new MenuIcon(6 + ordinal());
    }

    @Override
    public String getTranslationKey() {
        return "powergrid_catenary.shoe.signal_" + (this == DEPLOYS ? "raises" : "lowers");
    }
}
