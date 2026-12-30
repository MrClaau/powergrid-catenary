package com.clau.catenary.speed;

import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.Locale;

/**
 * How a player wants speeds shown: on the signs, in the cab and in the menus. Each player chooses for himself, in the
 * options of the mod; the speeds themselves are kept in km/h, so two players see the same limit in their own units.
 */
public enum SpeedUnit {
    KMH("km/h", 1), MPH("mph", 1 / 1.609344), BLOCKS_PER_SECOND("b/s", 1 / 3.6);

    public static final ModConfigSpec SPEC;
    private static final ModConfigSpec.EnumValue<SpeedUnit> UNIT;

    static {
        var builder = new ModConfigSpec.Builder();
        UNIT = builder.comment("How speeds are shown on signs, cab screens and menus: km/h, mph or blocks per second")
                .translation("powergrid_catenary.configuration.speedUnit").defineEnum("speedUnit", KMH);
        SPEC = builder.build();
    }

    public final String symbol;
    private final double perKmh;

    SpeedUnit(String symbol, double perKmh) {
        this.symbol = symbol;
        this.perKmh = perKmh;
    }

    /** The one this player chose. On a server, or before the options are read, km/h. */
    public static SpeedUnit current() {
        if (!FMLEnvironment.dist.isClient())
            return KMH;
        try {
            return UNIT.get();
        } catch (IllegalStateException notLoaded) {
            return KMH;
        }
    }

    /** Chooses the unit for this player, as the options screen does. */
    public static void choose(SpeedUnit unit) {
        UNIT.set(unit);
    }

    /** A speed in km/h, in this unit and rounded. */
    public long of(double kmh) {
        return Math.round(kmh * perKmh);
    }

    public String format(double kmh) {
        return of(kmh) + " " + symbol;
    }

    public static String shown(double kmh) {
        return current().format(kmh);
    }

    public String key() {
        return "powergrid_catenary.unit." + name().toLowerCase(Locale.ROOT);
    }
}
