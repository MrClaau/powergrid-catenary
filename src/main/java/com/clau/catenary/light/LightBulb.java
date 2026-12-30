package com.clau.catenary.light;

import net.minecraft.util.StringRepresentable;

/** What is in the socket of a light. It comes from the crafting table with none. */
public enum LightBulb implements StringRepresentable {
    NONE, GOOD, BURNT;

    @Override
    public String getSerializedName() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }

    static LightBulb named(String name, LightBulb otherwise) {
        for (LightBulb bulb : values())
            if (bulb.name().equals(name))
                return bulb;
        return otherwise;
    }
}
