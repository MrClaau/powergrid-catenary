package com.clau.catenary.link;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;

/**
 * What the switches and levers of a Loconautics panel that are linked to a block tell it, from 0 to 15. They repeat it every
 * tick, and of several the highest counts. Once they stop, because they were taken off, it is as if there never were one.
 */
public final class PanelInput {
    /** Ticks without a word, which also have to do for a panel that loads later than the block. */
    private static final int PATIENCE = 5;
    private final String name;
    private int value = -1;
    private int now, before;
    private long tick;
    private boolean heard;
    private int missed;

    public PanelInput(String name) {
        this.name = name;
    }

    public boolean isLinked() {
        return value >= 0;
    }

    public int value() {
        return Math.max(0, value);
    }

    public void report(Level level, int signal) {
        if (tick != level.getGameTime()) {
            tick = level.getGameTime();
            before = now;
            now = 0;
        }
        now = Math.max(now, signal);
        heard = true;
    }

    /** Once a tick, on the server. @return true if it has changed */
    public boolean update() {
        int old = value;
        if (heard) {
            value = Math.max(now, before);
            missed = 0;
        } else if (value >= 0 && ++missed > PATIENCE) {
            value = -1;
            now = before = 0;
        }
        heard = false;
        return value != old;
    }

    public void write(CompoundTag tag) {
        if (isLinked())
            tag.putInt(name, value);
    }

    public void read(CompoundTag tag) {
        value = tag.contains(name) ? Math.clamp(tag.getInt(name), 0, 15) : -1;
    }
}
