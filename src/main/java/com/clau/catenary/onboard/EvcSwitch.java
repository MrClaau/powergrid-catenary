package com.clau.catenary.onboard;

import com.clau.catenary.menu.MenuIcon;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import com.simibubi.create.foundation.gui.AllIcons;

import java.util.Locale;

/** The switch of each of the two systems of the EVC: isolated, that system neither shows nor does anything, and the driver is on his own. */
public enum EvcSwitch implements INamedIconOptions {
    IN_SERVICE, ISOLATED;

    @Override
    public AllIcons getIcon() {
        return new MenuIcon(this == ISOLATED ? 15 : 12);
    }

    @Override
    public String getTranslationKey() {
        return "powergrid_catenary.evc.switch." + name().toLowerCase(Locale.ROOT);
    }
}
