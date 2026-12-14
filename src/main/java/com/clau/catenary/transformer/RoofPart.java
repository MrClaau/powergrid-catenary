package com.clau.catenary.transformer;

import net.minecraft.util.StringRepresentable;

/** The roof transformer is three blocks long. The one in the middle holds everything, the others point to it. */
public enum RoofPart implements StringRepresentable {
    /** The transformer of one block from before 0.8.0, only found where it was already placed. */
    SINGLE("single", 0),
    FRONT("front", 1),
    MIDDLE("middle", 0),
    REAR("rear", -1);

    private final String name;
    /** Blocks from the middle, in the direction it faces. */
    final int offset;

    RoofPart(String name, int offset) {
        this.name = name;
        this.offset = offset;
    }

    public boolean isMain() {
        return offset == 0;
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
