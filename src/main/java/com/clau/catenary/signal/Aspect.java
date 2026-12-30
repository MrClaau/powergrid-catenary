package com.clau.catenary.signal;

import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/**
 * What a signal shows, with three lights: red, yellow below it and green at the bottom. On the control cable it is a
 * number, and the lowest one, which is also what a cut cable gives, stops the train.
 */
public enum Aspect implements StringRepresentable {
    /** Without power: as red, and the signal before it warns of it. */
    OFF(0),
    /** Stop before the signal. */
    STOP(0),
    /** The next signal is at stop: brake to stop before it. */
    CAUTION(1),
    /** Line clear. */
    CLEAR(2);

    /** On the control cable. */
    public final int code;

    Aspect(int code) {
        this.code = code;
    }

    public static Aspect ofCode(int code) {
        return code >= CLEAR.code ? CLEAR : code == CAUTION.code ? CAUTION : STOP;
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String key() {
        return "powergrid_catenary.signal.aspect." + getSerializedName();
    }
}
