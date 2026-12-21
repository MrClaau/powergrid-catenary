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
 * The European Vital Computer: it keeps what the balises said, works out the highest speed the train may go, and
 * brakes it, through a redstone signal, when the driver goes too fast or passes a signal at stop. What came from a
 * balise that only informs is shown on the screen but not enforced. A simple model of ETCS level 1: limits hold from the
 * balise on, with no braking curves ahead of them.
 */
public class EvcBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation, com.clau.catenary.linking.Linkable {
    private static final BehaviourType<ChoiceMenu<?>> SWITCH_MENU = new BehaviourType<>("powergrid_catenary_evc_switch");
    /** The speed it lets a train go after an announcement of stop, in km/h, as the release speed of ETCS. */
    public static final int RELEASE = 30;
    /** Over the limit by this much, it warns; by this much, it brakes. */
    public static final double WARN = 3, BRAKE = 8;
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

    private EvcSwitch toggle = EvcSwitch.IN_SERVICE;
    private boolean etcs, tripped, caution, cautionActs, limitActs, warning, braking;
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

    public EvcBlockEntity(BlockPos pos, BlockState state) {
        super(PowerGridCatenary.EVC_BE.get(), pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        behaviours.add(new ChoiceMenu<>("powergrid_catenary.menu.evc_switch", this, SWITCH_MENU, new MenuSlot(0, () -> 1),
                () -> Arrays.asList(EvcSwitch.values()), () -> toggle, s -> {
            toggle = s;
            if (s == EvcSwitch.ISOLATED)
                reset();
            notifyUpdate();
        }));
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
        setBraking(false);
    }

    public boolean isolated() {
        return toggle == EvcSwitch.ISOLATED;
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
                limit = telegram.speed();
                limitActs = telegram.acts();
            }
            case CAUTION -> {
                caution = true;
                cautionActs = telegram.acts();
            }
            case CLEAR -> caution = false;
            case STOP, DEFAULT -> {
                if (telegram.acts()) {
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
        double best = line > 0 ? line : Double.MAX_VALUE, bestEnforced = lineEnforced >= 0 ? lineEnforced : Double.MAX_VALUE;
        int target = -1, nextLimit = -1, signal = -1, route = -1;
        double targetDistance = -1, limitDistance = -1, signalDistance = -1, routeDistance = -1;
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
                            if (nextLimit < 0 && d >= 0 && said.speed() != limit) {
                                nextLimit = said.speed();
                                limitDistance = d;
                            }
                            restriction = said.speed();
                        } else if (said.kind() == Telegram.Kind.STOP || said.kind() == Telegram.Kind.DEFAULT)
                            restriction = 0;
                    }
                    case SIGNAL -> {
                        if (!(level.getBlockEntity(item.source()) instanceof com.clau.catenary.signal.LineSignalBlockEntity light))
                            continue;
                        var aspect = light.aspect();
                        if (signal < 0 && d >= 0) {
                            signal = aspect.ordinal();
                            signalDistance = d;
                        }
                        if (aspect == com.clau.catenary.signal.Aspect.STOP || aspect == com.clau.catenary.signal.Aspect.OFF)
                            restriction = 0;
                    }
                    case SWITCH -> {
                        if (route < 0 && d >= 0 && level.getBlockEntity(item.source()) instanceof com.clau.catenary.interlocking.PointMachineBlockEntity points) {
                            route = points.route().ordinal();
                            routeDistance = d;
                        }
                    }
                }
                if (restriction < 0 || restriction >= best)
                    continue;
                double allowed = restriction == 0 ? Math.max(CREEP, curve(0, d - MARGIN)) : curve(restriction, d);
                if (allowed < best) {
                    best = allowed;
                    target = restriction;
                    targetDistance = Math.max(0, restriction == 0 ? d - MARGIN : d);
                }
                if (acts && allowed < bestEnforced)
                    bestEnforced = allowed;
            }
        }
        clientLine = line;
        permitted = best == Double.MAX_VALUE ? line : (int) Math.floor(best);
        enforced = bestEnforced == Double.MAX_VALUE ? lineEnforced : (int) Math.floor(bestEnforced);
        shown = new Ahead(target, targetDistance, nextLimit, limitDistance, signal, signalDistance, route, routeDistance);
    }

    /** The limit of the line where the train is now, without the curves, in km/h; 0 if there is none. */
    public int lineLimit() {
        return clientLine;
    }

    private int clientLine;

    /** The line speed shown to the driver, in km/h; 0 if there is no limit. */
    private int linePermitted() {
        if (isolated())
            return 0;
        if (tripped)
            return 0;
        int shown = limit;
        if (caution)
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
        if (limitActs && limit > 0)
            enforced = limit;
        if (caution && cautionActs)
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
        return braking;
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
        supervise(speed);
        if ((Math.abs(speed - sent) > 0.5 || !shown.equals(sentShown) || permitted != sentPermitted) && level.getGameTime() % 5 == 0) {
            sent = speed;
            sentShown = shown;
            sentPermitted = permitted;
            sendData();
        }
    }

    /** Checks the speed against what it enforces. Public for the tests, which cannot move a block. */
    public void supervise(double kmh) {
        speed = kmh;
        evaluate();
        if (isolated()) {
            warning = false;
            setBraking(false);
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
        boolean brake = tripped || enforced >= 0 && (braking ? kmh > enforced : kmh > enforced + BRAKE);
        if (warn && !warning)
            level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 0.8f, 1.6f);
        if (warn != warning) {
            warning = warn;
            notifyUpdate();
        }
        setBraking(brake);
    }

    private void setBraking(boolean brake) {
        if (brake == braking)
            return;
        braking = brake;
        if (level != null) {
            level.updateNeighborsAt(worldPosition, getBlockState().getBlock());
            notifyUpdate();
        }
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putString("Switch", toggle.name());
        tag.putBoolean("Etcs", etcs);
        tag.putBoolean("Tripped", tripped);
        tag.putBoolean("Caution", caution);
        tag.putBoolean("CautionActs", cautionActs);
        tag.putInt("Limit", limit);
        tag.putBoolean("LimitActs", limitActs);
        tag.putBoolean("Braking", braking);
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
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        toggle = EvcSwitch.ISOLATED.name().equals(tag.getString("Switch")) ? EvcSwitch.ISOLATED : EvcSwitch.IN_SERVICE;
        etcs = tag.getBoolean("Etcs");
        tripped = tag.getBoolean("Tripped");
        caution = tag.getBoolean("Caution");
        cautionActs = tag.getBoolean("CautionActs");
        limit = tag.getInt("Limit");
        limitActs = tag.getBoolean("LimitActs");
        braking = tag.getBoolean("Braking");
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
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(Component.translatable(mode().key())).withStyle(isolated() ? ChatFormatting.GOLD : ChatFormatting.AQUA));
        if (isolated())
            return true;
        tooltip.add(line("speed", SpeedUnit.shown(speed)).withStyle(ChatFormatting.GRAY));
        int permitted = permitted();
        tooltip.add(line(permitted > 0 ? "permitted" : "no_limit", SpeedUnit.shown(permitted))
                .withStyle(enforced() >= 0 ? ChatFormatting.WHITE : ChatFormatting.GRAY));
        if (last != null)
            tooltip.add(line("last", last.describe()).withStyle(ChatFormatting.DARK_GRAY));
        if (braking)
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
