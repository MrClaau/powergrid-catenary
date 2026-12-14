package com.clau.catenary.contact;

import net.minecraft.network.chat.Component;

/** A block whose readings can be shown on a Loconautics gauge. */
public interface Metered {
    Readout readout();

    void notifyUpdate();

    /** The maximum belongs to the block: every gauge on it that shows the same thing follows. */
    default Component adjust(Scale scale, int choice) {
        Component message = readout().adjust(scale, choice);
        notifyUpdate();
        return message;
    }
}
