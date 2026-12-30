package com.clau.catenary.onboard;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.balise.Telegram;
import com.clau.catenary.menu.ChoiceMenu;
import com.clau.catenary.menu.MenuSlot;
import com.clau.catenary.speed.SpeedUnit;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BehaviourType;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import dev.ryanhcode.sable.companion.SableCompanion;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * The European Vital Computer: it keeps what the balises said and works out the highest speed the train may go. It holds
 * a train of Loconautics to that speed by its traction, see {@link TractionControl}, and brakes any train through a
 * redstone signal, the harder the more it is over, when it goes too fast all the same or passes a signal at stop. What
 * came from a balise that only informs is shown on the screen but not enforced. A simple model of ETCS level 1.
 * <p>
 * It is two systems in one box, each with a switch of its own. The protection at signals takes what the balises say of
 * the signals: it stops the train before one at stop. The speed control keeps the train to the speed of the line, and
 * with a {@link RadioBlockEntity} joined to the box it tells the traffic control how fast the train goes. Switched off,
 * a system knows nothing and does nothing: without the speed control the train may go as fast as it likes, and the
 * traffic control no longer sees its speed. With both off the box is isolated.
 */
public class EvcBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation, com.clau.catenary.linking.Linkable {
    private static final boolean LOCONAUTICS = net.neoforged.fml.ModList.get().isLoaded("loconautics");
    private static final BehaviourType<ChoiceMenu<?>> SWITCH_MENU = new BehaviourType<>("powergrid_catenary_evc_switch");
    private static final BehaviourType<ChoiceMenu<?>> SPEED_MENU = new BehaviourType<>("powergrid_catenary_evc_speed");
    /** The speed it lets a train go after an announcement of stop, in km/h, as the release speed of ETCS. */
    public static final int RELEASE = 30;
    /** Over the limit by this much, it warns; by this much, it brakes. */
    public static final double WARN = 3, BRAKE = 6;
    /** How long a tripped train has to stand still before it can go again, in ticks. */
    public static final int STANDSTILL = 60;

    public enum Mode {
        /** Isolated: off. */
        IS,
        /** On a line without ETCS: only what the balises tell. */
        UN,
        /** Full supervision, after a balise of start of ETCS. */
        FS,
        /** Tripped: it passed the end of its authority and brakes to a stop. */
        TR;

        public String key() {
            return "powergrid_catenary.evc.mode." + name().toLowerCase(Locale.ROOT);
        }
    }

    private EvcSwitch signals = EvcSwitch.IN_SERVICE, speeds = EvcSwitch.IN_SERVICE;
    /** How many trackside antennas heard its radio the last time it told, or -1 if it tells nothing; and when that was. */
    private int heardBy = -1, sentHeardBy = -1;
    private long toldAt = Long.MIN_VALUE;
    private boolean etcs, tripped, caution, cautionActs, limitActs, warning;
    /** How hard it brakes through redstone, from 0 to 15. */
    private int brake;
    /** What it holds the train to by its traction, in km/h, or -1; the curves with no steps and down to a standstill. */
    private double held = -1;
    /** Whether it is on a train that it can hold so, and for how long that train has not done as it is held to. */
    private boolean regulates;
    private int unruly;
    /** Whether a stop is so near that only the full brake can do it. */
    private boolean emergency;
    /** The line speed from the last balise that gave one, in km/h; 0 if none. */
    private int limit;
    private double speed;
    private int still;
    private Telegram last;
    private Vec3 lastPos;
    private double sent = -1;
    /** What the last balise told of the line ahead, and how far the train went since. */
    private List<LookAhead.Target> ahead = new java.util.ArrayList<>();
    private double travelled;
    /** Worked out from all that, each tick: what the screen shows. */
    private int permitted, enforced = -1;
    private Ahead shown = Ahead.NONE, sentShown = Ahead.NONE;
    private int sentPermitted;

    /**
     * What the screen shows of the line ahead, in km/h and blocks; -1 where there is nothing.
     * @param target the speed to brake to for the nearest restriction, and its distance, for the curve of LZB
     */
    public record Ahead(int target, double targetDistance, int nextLimit, double limitDistance, int signal, double signalDistance,
                        int route, double routeDistance) {
        public static final Ahead NONE = new Ahead(-1, -1, -1, -1, -1, -1, -1, -1);

        CompoundTag write() {
            CompoundTag tag = new CompoundTag();
            tag.putIntArray("I", new int[]{target, nextLimit, signal, route});
            tag.putIntArray("D", new int[]{(int) Math.round(targetDistance), (int) Math.round(limitDistance), (int) Math.round(signalDistance), (int) Math.round(routeDistance)});
            return tag;
        }

        static Ahead read(CompoundTag tag) {
            int[] i = tag.getIntArray("I"), d = tag.getIntArray("D");
            if (i.length != 4 || d.length != 4)
                return NONE;
            return new Ahead(i[0], d[0], i[1], d[1], i[2], d[2], i[3], d[3]);
        }
    }

    /** How hard the curves expect a train to brake, in blocks per second squared: a gentle service brake. */
    public static final double DECELERATION = 0.7;
    /** How far before a signal at stop the curve ends, in blocks. */
    public static final double MARGIN = 4;
    /** How fast the curve lets a train creep up to a signal at stop, in km/h, as the release speed of ETCS. */
    public static final int CREEP = 15;
    /** How fast the traction control goes up to the stopping point at the end of the curve, in km/h. */
    private static final double INCH = 4;
    /** How hard the traction control can be counted on to brake, in blocks per second squared, and how long it gets for it, in ticks. */
    private static final double SERVICE = 2.5;
    private static final int PATIENCE = 40;

    public EvcBlockEntity(BlockPos pos, BlockState state) {
        super(PowerGridCatenary.EVC_BE.get(), pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        behaviours.add(new ChoiceMenu<>("powergrid_catenary.menu.evc_signals", this, SWITCH_MENU, 0, new MenuSlot(0, () -> 2),
                () -> Arrays.asList(EvcSwitch.values()), () -> signals, s -> set(s, speeds)));
        behaviours.add(new ChoiceMenu<>("powergrid_catenary.menu.evc_speed", this, SPEED_MENU, 1, new MenuSlot(1, () -> 2),
                () -> Arrays.asList(EvcSwitch.values()), () -> speeds, s -> set(signals, s)));
    }

    /** Sets the switches of its two systems. One that is switched off forgets what it knew. */
    public void set(EvcSwitch signals, EvcSwitch speeds) {
        this.signals = signals;
        this.speeds = speeds;
        if (isolated())
            reset();
        else {
            if (!signalling())
                tripped = caution = cautionActs = false;
            if (!speedControl()) {
                limit = 0;
                limitActs = false;
            }
            evaluate();
        }
        notifyUpdate();
    }

    /** Whether it minds the signals: what the balises say of them, and the signals ahead. */
    public boolean signalling() {
        return signals == EvcSwitch.IN_SERVICE;
    }

    /** Whether it minds the speed of the line, and tells its own over the radio. */
    public boolean speedControl() {
        return speeds == EvcSwitch.IN_SERVICE;
    }

    private void reset() {
        etcs = tripped = caution = cautionActs = limitActs = warning = false;
        limit = 0;
        last = null;
        ahead = new java.util.ArrayList<>();
        travelled = 0;
        permitted = 0;
        enforced = -1;
        shown = Ahead.NONE;
        held = -1;
        brake(0);
    }

    /** With both systems off: it neither shows nor does anything. */
    public boolean isolated() {
        return !signalling() && !speedControl();
    }

    /** What it tells over the radio, of a train. */
    public com.clau.catenary.radio.Radio.Report report(java.util.UUID train) {
        return new com.clau.catenary.radio.Radio.Report(train, speed, permitted, enforced, mode().name(), braking(), warning, level.getGameTime());
    }

    /** From its radio, each time it tells: how many trackside antennas heard it, or -1 if it told nothing. */
    public void told(int heardBy) {
        this.heardBy = heardBy;
        toldAt = level.getGameTime();
    }

    /** How many trackside antennas hear it, 0 if none does, or -1 if it has no radio that tells. */
    public int heardBy() {
        return heardBy;
    }

    public Mode mode() {
        return isolated() ? Mode.IS : tripped ? Mode.TR : etcs ? Mode.FS : Mode.UN;
    }

    /** What a balise said, as the antenna read it. */
    public void take(Telegram telegram) {
        take(telegram, null);
    }

    /** What a balise said, and what it told of the line ahead. */
    public void take(Telegram telegram, List<LookAhead.Target> preview) {
        if (isolated())
            return;
        last = telegram;
        if (preview != null) {
            ahead = new java.util.ArrayList<>(preview);
            travelled = 0;
        }
        switch (telegram.kind()) {
            case SPEED -> {
                if (speedControl()) {
                    limit = telegram.speed();
                    limitActs = telegram.acts();
                }
            }
            case CAUTION -> {
                if (signalling()) {
                    caution = true;
                    cautionActs = telegram.acts();
                }
            }
            case CLEAR -> caution = false;
            case STOP, DEFAULT -> {
                boolean signalAhead = preview != null && preview.stream().anyMatch(x -> x.kind() == LookAhead.Kind.SIGNAL);
                if (!signalling()) {
                    // Its protection at signals is off: the driver is on his own there.
                } else if (telegram.acts() && signalAhead) {
                    // The end of authority is at the signal ahead: the braking curve stops the train before it.
                } else if (telegram.acts()) {
                    tripped = true;
                    still = 0;
                    level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, 1, 0.5f);
                } else {
                    caution = true;
                    cautionActs = false;
                }
            }
            case ETCS_START -> etcs = true;
            case ETCS_END -> {
                etcs = false;
                caution = cautionActs = limitActs = false;
                limit = 0;
            }
        }
        evaluate();
        notifyUpdate();
    }

    public List<LookAhead.Target> ahead() {
        return ahead;
    }

    public Ahead shown() {
        return shown;
    }

    /** The highest speed shown to the driver, in km/h, braking curves included; 0 if there is no limit. */
    public int permitted() {
        return permitted;
    }

    /** The highest speed it enforces, in km/h, braking curves included; -1 if it enforces none. */
    public int enforced() {
        return enforced;
    }

    /** The speed a train may have this far before a place where it has to go at most so fast, braking evenly. */
    public static double curve(double targetKmh, double distance) {
        double v = targetKmh / 3.6;
        return Math.sqrt(v * v + 2 * DECELERATION * Math.max(0, distance)) * 3.6;
    }

    /** Works out the permitted speed from the line speed and what lies ahead, and what the screen shows of it. */
    private void evaluate() {
        int line = linePermitted(), lineEnforced = lineEnforced();
        double best = line > 0 ? line : Double.MAX_VALUE, bestEnforced = lineEnforced >= 0 ? lineEnforced : Double.MAX_VALUE, bestHeld = bestEnforced;
        int target = -1, nextLimit = -1, signal = -1, route = -1;
        double targetDistance = -1, limitDistance = -1, signalDistance = -1, routeDistance = -1;
        java.util.Set<LookAhead.Target> redNow = new java.util.HashSet<>();
        emergency = false;
        if (!isolated() && !tripped && level != null) {
            for (var item : ahead) {
                double d = item.distance() - travelled;
                if (d < -3)
                    continue;
                int restriction = -1;
                boolean acts = item.acts();
                switch (item.kind()) {
                    case BALISE -> {
                        if (!(level.getBlockEntity(item.source()) instanceof com.clau.catenary.balise.BaliseBlockEntity balise))
                            continue;
                        Telegram said = balise.telegram();
                        acts = said.acts();
                        if (said.kind() == Telegram.Kind.SPEED) {
                            if (!speedControl())
                                continue;
                            if (nextLimit < 0 && d >= 0 && said.speed() != limit) {
                                nextLimit = said.speed();
                                limitDistance = d;
                            }
                            restriction = said.speed();
                        } else if (signalling() && (said.kind() == Telegram.Kind.STOP || said.kind() == Telegram.Kind.DEFAULT)) {
                            // A balise that tells of a signal at stop: the train stops at the signal, not at the balise.
                            double at = item.distance();
                            boolean signalBeyond = ahead.stream().anyMatch(other -> other.kind() == LookAhead.Kind.SIGNAL && other.distance() > at);
                            if (!signalBeyond)
                                restriction = 0;
                        }
                    }
                    case SIGNAL -> {
                        if (!signalling() || !(level.getBlockEntity(item.source()) instanceof com.clau.catenary.signal.LineSignalBlockEntity light))
                            continue;
                        var aspect = light.aspect();
                        if (signal < 0 && d >= MARGIN) {
                            signal = aspect.ordinal();
                            signalDistance = d;
                        }
                        boolean stop = aspect == com.clau.catenary.signal.Aspect.STOP || aspect == com.clau.catenary.signal.Aspect.OFF;
                        // The antenna is not at the front: within the margin the front may already be at the signal, and
                        // then the train itself takes the block behind it and turns it red. So near the signal only a
                        // signal that was already at stop before holds the train.
                        if (d >= MARGIN || d >= 0 && redAhead.contains(item)) {
                            if (stop) {
                                redNow.add(item);
                                restriction = 0;
                            }
                        } else if (d < 0 && acts && stop && redAhead.contains(item) && !tripped) {
                            // It was at stop when the train came to it, and the train went past it: it is tripped.
                            tripped = true;
                            still = 0;
                            level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, 1, 0.5f);
                        }
                    }
                    case SWITCH -> {
                        if (route < 0 && d >= 0 && level.isLoaded(item.source()) && level.getBlockEntity(item.source()) instanceof com.clau.catenary.interlocking.PointMachineBlockEntity points) {
                            route = points.route().ordinal();
                            routeDistance = d;
                        }
                    }
                }
                // A stop already passed is behind the train: what it said was taken when the train went over it.
                if (restriction < 0 || restriction >= best || restriction == 0 && d < 0)
                    continue;
                // To a stop: down the curve, then the creep speed up to the stopping point, and nothing beyond it.
                double allowed = restriction == 0 ? d - MARGIN > 0 ? Math.max(CREEP, curve(0, d - MARGIN)) : 0 : curve(restriction, d);
                if (allowed < best) {
                    best = allowed;
                    target = restriction;
                    targetDistance = Math.max(0, restriction == 0 ? d - MARGIN : d);
                }
                if (acts) {
                    bestEnforced = Math.min(bestEnforced, allowed);
                    bestHeld = Math.min(bestHeld, restriction == 0 && d - MARGIN > 0 ? Math.max(INCH, curve(0, d - MARGIN)) : allowed);
                    double v = speed / 3.6;
                    emergency |= restriction == 0 && speed > 2 * INCH && v * v / 2 / Math.max(d - MARGIN, 0.25) > SERVICE;
                }
            }
        }
        redAhead = redNow;
        clientLine = line;
        permitted = best == Double.MAX_VALUE ? line : (int) Math.floor(best);
        enforced = bestEnforced == Double.MAX_VALUE ? lineEnforced : (int) Math.floor(bestEnforced);
        held = tripped ? 0 : bestHeld == Double.MAX_VALUE ? -1 : bestHeld;
        shown = new Ahead(target, targetDistance, nextLimit, limitDistance, signal, signalDistance, route, routeDistance);
    }

    /** The limit of the line where the train is now, without the curves, in km/h; 0 if there is none. */
    public int lineLimit() {
        return clientLine;
    }

    private int clientLine;
    private double instant = Double.NaN;
    /**
     * The signals ahead that were at stop the last time it looked. Each place in the look ahead counts on its own: on a
     * loop of track the same signal comes again a lap later.
     */
    private java.util.Set<LookAhead.Target> redAhead = java.util.Set.of();

    /** The line speed shown to the driver, in km/h; 0 if there is no limit. */
    private int linePermitted() {
        if (isolated())
            return 0;
        if (tripped)
            return 0;
        int shown = speedControl() ? limit : 0;
        if (caution && signalling())
            shown = shown == 0 ? RELEASE : Math.min(shown, RELEASE);
        return shown;
    }

    /** The line speed it enforces, in km/h; -1 if it enforces none. */
    private int lineEnforced() {
        if (isolated())
            return -1;
        if (tripped)
            return 0;
        int enforced = -1;
        if (limitActs && limit > 0 && speedControl())
            enforced = limit;
        if (caution && cautionActs && signalling())
            enforced = enforced < 0 ? RELEASE : Math.min(enforced, RELEASE);
        return enforced;
    }

    public boolean tripped() {
        return tripped;
    }

    public boolean warning() {
        return warning;
    }

    public boolean braking() {
        return brake > 0;
    }

    /** How hard it brakes through redstone, from 0 to 15. */
    public int brake() {
        return brake;
    }

    /** How fast the train goes, in km/h. */
    public double speed() {
        return speed;
    }

    public Telegram last() {
        return last;
    }

    @Override
    public void tick() {
        super.tick();
        if (level.isClientSide)
            return;
        Vec3 now = SableCompanion.INSTANCE.projectOutOfSubLevel(level, Vec3.atCenterOf(worldPosition));
        double raw = lastPos == null ? 0 : now.distanceTo(lastPos) * 20 * 3.6;
        lastPos = now;
        travelled += raw / 3.6 / 20;
        speed = speed * 0.75 + raw * 0.25;
        if (speed < 0.2)
            speed = 0;
        instant = raw;
        supervise(speed);
        regulates = held >= 0 && LOCONAUTICS && TractionControl.hold((net.minecraft.server.level.ServerLevel) level, worldPosition, held);
        // A radio that was taken away or switched off tells no more.
        if (heardBy >= 0 && level.getGameTime() - toldAt > 4 * com.clau.catenary.radio.Radio.EVERY)
            heardBy = -1;
        if ((Math.abs(speed - sent) > 0.5 || !shown.equals(sentShown) || permitted != sentPermitted || heardBy != sentHeardBy) && level.getGameTime() % 5 == 0) {
            sentHeardBy = heardBy;
            sent = speed;
            sentShown = shown;
            sentPermitted = permitted;
            sendData();
        }
    }

    /** Checks the speed against what it enforces. Public for the tests, which cannot move a block. */
    public void supervise(double kmh) {
        speed = kmh;
        // The brake is let go by the speed of this very tick: a handbrake stops a train in a moment, and the smoothed
        // speed would see it too late.
        double now = Double.isNaN(instant) ? kmh : instant;
        instant = Double.NaN;
        evaluate();
        if (isolated()) {
            warning = false;
            brake(0);
            return;
        }
        if (tripped) {
            still = kmh < 0.5 ? still + 1 : 0;
            if (still >= STANDSTILL) {
                // Released, but with an announcement of stop: the driver goes on at sight up to the next signal.
                tripped = false;
                caution = cautionActs = true;
                evaluate();
                notifyUpdate();
            }
        }
        int enforced = enforced();
        boolean warn = enforced >= 0 && kmh > enforced + WARN;
        // A train it holds by its traction slows down on its own, with no jerk: the brake is for when it does not.
        boolean over = enforced == 0 ? now >= 1 : enforced > 0 && (braking() ? now > enforced + 0.5 : kmh > enforced + BRAKE);
        unruly = over ? unruly + 1 : 0;
        boolean trusted = regulates && unruly < PATIENCE && !emergency;
        int force = 0;
        if (tripped || emergency)
            force = 15;
        else if (enforced == 0)
            // At the stopping point it holds the brake on, as the motor may still pull.
            force = over && trusted ? 0 : 15;
        else if (over && !trusted)
            // Harder the more it is over: against a motor that pulls all the time it finds its balance a little over the
            // limit, where full brake, on and off, would make the train lurch.
            force = Math.clamp((int) Math.ceil((now - enforced) * 1.5), 1, 15);
        if (warn && !warning)
            level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 0.8f, 1.6f);
        if (warn != warning) {
            warning = warn;
            notifyUpdate();
        }
        brake(force);
    }

    private void brake(int force) {
        if (force == brake)
            return;
        brake = force;
        if (level != null) {
            level.updateNeighborsAt(worldPosition, getBlockState().getBlock());
            notifyUpdate();
        }
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putBoolean("SignalsOff", !signalling());
        tag.putBoolean("SpeedOff", !speedControl());
        tag.putBoolean("Etcs", etcs);
        tag.putBoolean("Tripped", tripped);
        tag.putBoolean("Caution", caution);
        tag.putBoolean("CautionActs", cautionActs);
        tag.putInt("Limit", limit);
        tag.putBoolean("LimitActs", limitActs);
        tag.putInt("Brake", brake);
        if (last != null)
            tag.put("Last", last.write());
        tag.put("Ahead", LookAhead.write(ahead));
        tag.putDouble("Travelled", travelled);
        if (clientPacket) {
            tag.putDouble("Speed", speed);
            tag.putBoolean("Warning", warning);
            tag.putInt("Permitted", permitted);
            tag.putInt("Line", clientLine);
            tag.putInt("Enforced", enforced);
            tag.put("Shown", shown.write());
            tag.putInt("HeardBy", heardBy);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        // Before it had two switches it had one, for both.
        boolean off = EvcSwitch.ISOLATED.name().equals(tag.getString("Switch"));
        signals = off || tag.getBoolean("SignalsOff") ? EvcSwitch.ISOLATED : EvcSwitch.IN_SERVICE;
        speeds = off || tag.getBoolean("SpeedOff") ? EvcSwitch.ISOLATED : EvcSwitch.IN_SERVICE;
        etcs = tag.getBoolean("Etcs");
        tripped = tag.getBoolean("Tripped");
        caution = tag.getBoolean("Caution");
        cautionActs = tag.getBoolean("CautionActs");
        limit = tag.getInt("Limit");
        limitActs = tag.getBoolean("LimitActs");
        brake = tag.getInt("Brake");
        last = tag.contains("Last") ? Telegram.read(tag.getCompound("Last")) : null;
        ahead = LookAhead.read(tag.getList("Ahead", net.minecraft.nbt.Tag.TAG_COMPOUND));
        travelled = tag.getDouble("Travelled");
        if (clientPacket) {
            speed = tag.getDouble("Speed");
            warning = tag.getBoolean("Warning");
            permitted = tag.getInt("Permitted");
            clientLine = tag.getInt("Line");
            enforced = tag.getInt("Enforced");
            shown = Ahead.read(tag.getCompound("Shown"));
            heardBy = tag.contains("HeardBy") ? tag.getInt("HeardBy") : -1;
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(Component.translatable(mode().key())).withStyle(isolated() ? ChatFormatting.GOLD : ChatFormatting.AQUA));
        if (isolated())
            return true;
        if (!signalling())
            tooltip.add(line("signals_off").withStyle(ChatFormatting.GOLD));
        if (!speedControl())
            tooltip.add(line("speed_off").withStyle(ChatFormatting.GOLD));
        else
            tooltip.add(line(heardBy < 0 ? "radio.none" : heardBy == 0 ? "radio.silent" : "radio.heard").withStyle(heardBy > 0 ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY));
        tooltip.add(line("speed", SpeedUnit.shown(speed)).withStyle(ChatFormatting.GRAY));
        int permitted = permitted();
        tooltip.add(line(permitted > 0 ? "permitted" : "no_limit", SpeedUnit.shown(permitted))
                .withStyle(enforced() >= 0 ? ChatFormatting.WHITE : ChatFormatting.GRAY));
        if (last != null)
            tooltip.add(line("last", last.describe()).withStyle(ChatFormatting.DARK_GRAY));
        if (braking())
            tooltip.add(line("braking").withStyle(ChatFormatting.RED));
        return true;
    }

    private static net.minecraft.network.chat.MutableComponent line(String key, Object... args) {
        return Component.literal("     ").append(Component.translatable("powergrid_catenary.evc." + key, args));
    }

    /** Others link to it; it takes nothing itself. */
    @Override
    public Boolean link(BlockPos pos, net.minecraft.world.level.block.entity.BlockEntity other) {
        return null;
    }
}
