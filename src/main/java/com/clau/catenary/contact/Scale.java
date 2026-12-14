package com.clau.catenary.contact;

import net.minecraft.nbt.CompoundTag;

/** What a full needle stands for: either a maximum picked by the player or one that grows with what is measured. */
public final class Scale {
    /** Readings in a row that have to be over the maximum before it grows, so that a spike does not stretch it for good. */
    private static final int PATIENCE = 4;
    private static final double HEADROOM = 1.05;
    private static final double[] ROUND = {1, 1.5, 2, 2.5, 3, 4, 5, 7.5, 10};

    private final String name;
    private final double smallest;
    private final double[] choices;
    private double automatic;
    /** 0 while it is automatic. */
    private double chosen;
    private int over;

    Scale(String name, double smallest, double... choices) {
        this.name = name;
        this.smallest = smallest;
        this.choices = choices;
        automatic = smallest;
    }

    public double full() {
        return chosen > 0 ? chosen : automatic;
    }

    public boolean isAutomatic() {
        return chosen == 0;
    }

    float fraction(double value) {
        return (float) (value / full());
    }

    /** @return true if the automatic maximum has grown */
    boolean measure(double value) {
        if (!(value > automatic) || Double.isInfinite(value)) {
            over = 0;
            return false;
        }
        if (++over < PATIENCE)
            return false;
        over = 0;
        automatic = roundUp(value * HEADROOM);
        return true;
    }

    private static double roundUp(double value) {
        double decade = Math.pow(10, Math.floor(Math.log10(value)));
        for (double step : ROUND)
            if (value <= decade * step)
                return decade * step;
        return decade * 10;
    }

    /** How many maximums there are to pick from, besides the automatic one. */
    public int choices() {
        return choices.length;
    }

    /** @param index from 1 */
    public double choice(int index) {
        return choices[Math.clamp(index, 1, choices.length) - 1];
    }

    /** The one it has, 0 when it is automatic. */
    public int chosen() {
        if (chosen == 0)
            return 0;
        int index = 1;
        while (index < choices.length && choice(index) < chosen)
            index++;
        return index;
    }

    /** When it goes back to automatic, it starts over from what is measured now. */
    void choose(int index, double value) {
        chosen = index <= 0 ? 0 : choice(index);
        if (chosen > 0)
            return;
        over = 0;
        automatic = value > 0 ? Math.max(smallest, roundUp(value * HEADROOM)) : smallest;
    }

    void write(CompoundTag tag) {
        tag.putDouble("Auto" + name, automatic);
        tag.putDouble("Max" + name, chosen);
    }

    void read(CompoundTag tag) {
        automatic = Math.max(smallest, tag.getDouble("Auto" + name));
        chosen = Math.max(0, tag.getDouble("Max" + name));
    }
}
