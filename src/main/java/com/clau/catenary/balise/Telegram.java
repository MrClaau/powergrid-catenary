package com.clau.catenary.balise;

import com.clau.catenary.signal.Aspect;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;

import java.util.Locale;

/**
 * What a balise tells a train that passes over it. It only means something for trains going the way the balise looks;
 * the ones that come the other way do not take it.
 * @param speed in km/h, for {@link Kind#SPEED}
 * @param acts whether the train has to obey it, braking itself if the driver does not; otherwise it only tells him
 */
public record Telegram(Kind kind, int speed, boolean acts) {
    public enum Kind {
        /** A switchable balise without a working LEU: stop here, as at a red signal. */
        DEFAULT,
        /** The end of the authority is at the signal here. */
        STOP,
        /** Authority up to the next signal, which is at stop: be stopped there. */
        CAUTION,
        /** Authority up to the next signal and beyond. */
        CLEAR,
        /** The highest speed from here on. */
        SPEED,
        /** The line is fitted with ETCS from here on: the train is supervised. */
        ETCS_START,
        /** The end of the ETCS line: the driver is on his own again. */
        ETCS_END
    }

    public static final Telegram DEFAULT = new Telegram(Kind.DEFAULT, 0);

    public Telegram(Kind kind, int speed) {
        this(kind, speed, true);
    }

    /** The same, but only to tell the driver, or to be obeyed. */
    public Telegram acting(boolean acts) {
        return new Telegram(kind, speed, acts);
    }

    /** On the control cable, from a LEU to its balises: 0 is no LEU at all. */
    public static int leuCode(Aspect aspect) {
        return switch (aspect) {
            case CLEAR -> 3;
            case CAUTION -> 2;
            case STOP, OFF -> 1;
        };
    }

    public static Telegram ofLeu(int code) {
        return switch (code) {
            case 1 -> new Telegram(Kind.STOP, 0);
            case 2 -> new Telegram(Kind.CAUTION, 0);
            case 3 -> new Telegram(Kind.CLEAR, 0);
            default -> DEFAULT;
        };
    }

    public Component describe() {
        var text = Component.translatable("powergrid_catenary.telegram." + kind.name().toLowerCase(Locale.ROOT),
                com.clau.catenary.speed.SpeedUnit.shown(speed));
        return acts ? text : text.append(Component.translatable("powergrid_catenary.telegram.informs"));
    }

    public CompoundTag write() {
        CompoundTag tag = new CompoundTag();
        tag.putString("Kind", kind.name());
        tag.putInt("Speed", speed);
        if (!acts)
            tag.putBoolean("Informs", true);
        return tag;
    }

    public static Telegram read(CompoundTag tag) {
        for (Kind kind : Kind.values())
            if (kind.name().equals(tag.getString("Kind")))
                return new Telegram(kind, tag.getInt("Speed"), !tag.getBoolean("Informs"));
        return DEFAULT;
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(kind.ordinal());
        buf.writeVarInt(speed);
        buf.writeBoolean(acts);
    }

    public static Telegram read(FriendlyByteBuf buf) {
        Kind[] kinds = Kind.values();
        int kind = buf.readVarInt();
        return new Telegram(kinds[Math.clamp(kind, 0, kinds.length - 1)], buf.readVarInt(), buf.readBoolean());
    }
}
