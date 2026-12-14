package com.clau.catenary.light;

import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.DyeColor;
import org.jetbrains.annotations.Nullable;

/** The colours of glass there are for the lights, with the dye that makes each of them. */
public enum LightColor implements StringRepresentable {
    WHITE("white", DyeColor.WHITE, 0xF4F8FF),
    WARM("warm", DyeColor.YELLOW, 0xFFC070),
    ORANGE("orange", DyeColor.ORANGE, 0xFF7A1E),
    RED("red", DyeColor.RED, 0xFF2014),
    GREEN("green", DyeColor.GREEN, 0x30FF50),
    BLUE("blue", DyeColor.BLUE, 0x3060FF),
    PURPLE("purple", DyeColor.PURPLE, 0xB050FF);

    private final String name;
    public final DyeColor dye;
    public final int rgb;

    LightColor(String name, DyeColor dye, int rgb) {
        this.name = name;
        this.dye = dye;
        this.rgb = rgb;
    }

    @Nullable
    public static LightColor of(DyeColor dye) {
        for (LightColor color : values())
            if (color.dye == dye)
                return color;
        return null;
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
