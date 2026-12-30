package com.clau.catenary.balise;

import com.clau.catenary.menu.MenuIcon;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import com.simibubi.create.foundation.gui.AllIcons;

import java.util.Locale;

/** What a fixed balise can say: it is the same for every train. */
public enum FixedMessage implements INamedIconOptions {
    SPEED(Telegram.Kind.SPEED), ETCS_START(Telegram.Kind.ETCS_START), ETCS_END(Telegram.Kind.ETCS_END);

    public final Telegram.Kind kind;

    FixedMessage(Telegram.Kind kind) {
        this.kind = kind;
    }

    @Override
    public AllIcons getIcon() {
        return new MenuIcon(8 + ordinal());
    }

    @Override
    public String getTranslationKey() {
        return "powergrid_catenary.balise.fixed." + name().toLowerCase(Locale.ROOT);
    }
}
