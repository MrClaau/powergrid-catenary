package com.clau.catenary.light;

import com.clau.catenary.menu.MenuIcon;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import com.simibubi.create.foundation.gui.AllIcons;

import java.util.List;

/** What a lamp does with redstone, be it from beside it or from a switch or a lever on a panel of Loconautics. */
public enum SignalMode implements INamedIconOptions {
    /** The signal sets how bright it is. Until it gets its first signal it just shines, so that it needs no redstone. */
    LIGHTS,
    /** The other way round: it shines without a signal. */
    DARKENS,
    /** Between straight ahead and the angle that was set by hand: high and low beam. */
    LOWERS,
    IGNORED;

    static List<SignalMode> all(boolean canTilt) {
        return canTilt ? List.of(values()) : List.of(LIGHTS, DARKENS, IGNORED);
    }

    @Override
    public AllIcons getIcon() {
        return new MenuIcon(ordinal());
    }

    @Override
    public String getTranslationKey() {
        return key();
    }

    public String key() {
        return "powergrid_catenary.light.signal." + name().toLowerCase(java.util.Locale.ROOT);
    }

    /** @return part of the voltage that gets to the lamp */
    public double dim(int signal, boolean wired) {
        return dim(switch (this) {
            case LIGHTS -> wired ? signal : 15;
            case DARKENS -> 15 - signal;
            case LOWERS, IGNORED -> 15;
        });
    }

    /** @param level from 0 to 15 */
    static double dim(int level) {
        // The weakest signal still makes it glow.
        return level == 0 ? 0 : 0.4 + 0.6 * (level - 1) / 14;
    }
}
