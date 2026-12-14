package com.clau.catenary.light;

/** The two lights: one to be seen and one to see with. */
public enum LightKind {
    /** Two in series fit the 250 V of a train, and one the 120 V of a house. */
    MARKER(120, 10, 2, 4),
    /** It lights little around itself, most of it goes ahead in a beam. */
    HEADLIGHT(240, 120, 4, 8);

    /** Part of the rated voltage at which the glow starts and at which it is full. */
    static final double DIM = 0.35, FULL = 0.7;
    private static final double[] GLOWS = {DIM, FULL};
    private static final double HYSTERESIS = 0.05;
    /** Part of the rated voltage that the lamp stands for ever. */
    public static final double ENDURES = 1.35;

    public final float volts, watts;
    private final int dim, full;

    LightKind(float volts, float watts, int dim, int full) {
        this.volts = volts;
        this.watts = watts;
        this.dim = dim;
        this.full = full;
    }

    public float resistance() {
        return volts * volts / watts;
    }

    /** Light level of the block itself. */
    public int emission(int glow) {
        return glow == 0 ? 0 : glow == 1 ? dim : full;
    }

    /** From 0 to 2. A voltage right at the limit does not make it flicker. */
    public int glow(double voltage, int now) {
        double part = voltage / volts;
        int glow = 0;
        for (int i = 0; i < GLOWS.length; i++)
            if (part >= GLOWS[i] - (now > i ? HYSTERESIS : 0))
                glow = i + 1;
        return glow;
    }
}
