package com.clau.catenary.client;

import com.clau.catenary.interlocking.CabinetBlockEntity.State;
import com.clau.catenary.interlocking.PlanPackets;
import com.clau.catenary.speed.SpeedUnit;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The track diagram of a signal manager or of a control desk, as the panel of a signal box: level lines and slants,
 * the stations with their name on a plate, the signals as lamps beside the track, the trains as coloured bars with
 * their name. Click a signal and then where the train is to go, and the route is set. Click a train, and what is known
 * of it stands below: its schedule, and what it tells over the radio. Drag to move over it, and turn the wheel to come
 * nearer. Places are in cells of the diagram.
 */
public class PlanScreen extends Screen {
    private static final int HEADER = 24, FOOTER = 60, LOOK = 500;
    private static final int FREE = 0xFF8A95A2, TAKEN = 0xFFD8443A, SET = 0xFF3FD060, SETTING = 0xFFFFE04A, WAITING = 0xFFFF9A2E, AIMED = 0xFFFFFFFF;
    private static final int BACK = 0xFF0E1216, PLATE = 0xFF1B222B, EDGE = 0xFF8FA3B8;
    /** The colours of the trains: each one keeps its own. */
    private static final int[] TRAINS = {0xFF4AA3FF, 0xFFFF9F43, 0xFFE56BD6, 0xFF3FD6C6, 0xFFF2D34A, 0xFFA78BFA};
    /** How long a train is drawn at least, in pixels. */
    private static final float SHORTEST = 18;
    /** How many pixels a cell takes at least and at most. */
    private static final double SMALLEST = 5, LARGEST = 72;
    /** "Central 2", "Central-3" and "Central B" are tracks of one station. */
    private static final java.util.regex.Pattern TRACK = java.util.regex.Pattern.compile("(.*\\S)[\\s\\-_.#]+(\\d{1,2}[A-Za-z]?|[A-Za-z])");

    private final BlockPos at;
    private final Plan plan;
    /** What is in the middle of the diagram, in cells, and how many pixels a cell takes. */
    private double middleX, middleZ, zoom = 20;
    private boolean placed;
    private BlockPos chosen;
    /** The train that was clicked on, if one was. */
    private Integer train;
    private int age;
    private double pressX, pressY;
    private boolean pressed, dragged;
    /** What the buttons were made for: they are made again when it changes. */
    private String made = "";
    private final List<RouteButton> routeButtons = new ArrayList<>();

    private record RouteButton(Button button, String key) {
    }

    private PlanScreen(BlockPos at) {
        super(Component.translatable(Minecraft.getInstance().level.getBlockState(at).getBlock().getDescriptionId()));
        this.at = at;
        plan = Plan.of(at);
    }

    public static void open(BlockPos at) {
        PlanScreen screen = new PlanScreen(at);
        screen.plan.then = () -> {
            if (Minecraft.getInstance().screen == screen)
                screen.told();
        };
        Minecraft.getInstance().setScreen(screen);
        screen.told();
        screen.plan.ask(0);
    }

    /** The trains go on while it is open. */
    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // --- What the server tells ---

    private void told() {
        float[] shown = placed ? null : plan.bounds();
        if (shown != null) {
            placed = true;
            middleX = (shown[0] + shown[1]) / 2;
            middleZ = (shown[2] + shown[3]) / 2;
            // Room around it for the plates of the stations and the names of the trains.
            zoom = Math.clamp(Math.min((width - 90) / Math.max(shown[1] - shown[0], 1.0), (height - HEADER - FOOTER - 90) / Math.max(shown[3] - shown[2], 1.0)), SMALLEST, 44);
        }
        buttons();
    }

    // --- Buttons ---

    private Plan.Signal chosen() {
        return chosen == null ? null : plan.signals.stream().filter(s -> s.pos().equals(chosen)).findFirst().orElse(null);
    }

    private List<Plan.Way> waysOf(Plan.Signal signal) {
        return signal == null ? List.of() : plan.ways.stream().filter(w -> w.from().equals(signal.pos())).toList();
    }

    private void order(PlanPackets.Order order, int cabinet, String key, BlockPos signal) {
        if (cabinet >= 0 && cabinet < plan.cabinets.size())
            PacketDistributor.sendToServer(new PlanPackets.Command(at, plan.cabinets.get(cabinet), order, key, signal == null ? BlockPos.ZERO : signal));
    }

    @Override
    protected void init() {
        made = "";
        buttons();
    }

    private void buttons() {
        Plan.Signal signal = chosen();
        StringBuilder now = new StringBuilder(width + "x" + height + plan.powered + plan.desk + plan.cabinets.size() + signal);
        for (Plan.Way way : waysOf(signal))
            now.append(way.key()).append(way.state());
        if (now.toString().equals(made))
            return;
        made = now.toString();
        clearWidgets();
        routeButtons.clear();
        int x = width - 4;
        if (!plan.cabinets.isEmpty()) {
            x = right(x, text("all_by_hand"), "all_by_hand.tip", () -> all(PlanPackets.Order.ALL_BY_HAND));
            right(x, text("all_automatic"), "all_automatic.tip", () -> all(PlanPackets.Order.ALL_AUTOMATIC));
        }
        if (signal == null)
            return;
        x = 6;
        int y = height - 25;
        if (signal.cabinet() >= 0) {
            x = left(x, y, text(signal.automatic() ? "mode.automatic" : "mode.by_hand").withStyle(signal.automatic() ? ChatFormatting.AQUA : ChatFormatting.YELLOW),
                    "mode.tip", true, () -> order(signal.automatic() ? PlanPackets.Order.BY_HAND : PlanPackets.Order.AUTOMATIC, signal.cabinet(), "", signal.pos())).getRight() + 8;
            int n = 0;
            for (Plan.Way way : waysOf(signal)) {
                n++;
                boolean used = way.state() == State.USED, asked = way.state() != State.IDLE;
                Button button = left(x, y, text(used ? "way.used" : asked ? "way.cancel" : "way.set", n, where(way)), null, !used,
                        () -> order(PlanPackets.Order.ROUTE, way.cabinet(), way.key(), null));
                routeButtons.add(new RouteButton(button, way.key()));
                x = button.getRight() + 4;
            }
        }
    }

    private void all(PlanPackets.Order order) {
        for (int i = 0; i < plan.cabinets.size(); i++)
            order(order, i, "", null);
    }

    private int right(int x, MutableComponent label, String tip, Runnable does) {
        int w = font.width(label) + 10;
        addRenderableWidget(Button.builder(label, b -> does.run()).bounds(x - w, 3, w, 18)
                .tooltip(net.minecraft.client.gui.components.Tooltip.create(text(tip))).build());
        return x - w - 3;
    }

    private Button left(int x, int y, MutableComponent label, String tip, boolean active, Runnable does) {
        var builder = Button.builder(label, b -> does.run()).bounds(x, y, font.width(label) + 12, 20);
        if (tip != null)
            builder.tooltip(net.minecraft.client.gui.components.Tooltip.create(text(tip)));
        Button button = builder.build();
        button.active = active;
        return addRenderableWidget(button);
    }

    /** Where a route goes, as the driver sees it at each switch. */
    private static Component where(Plan.Way way) {
        if (way.ways().isEmpty())
            return text("ahead");
        MutableComponent out = Component.empty();
        for (int i = 0; i < way.ways().size(); i++) {
            if (i > 0)
                out.append(", ");
            out.append(Component.translatable(way.ways().get(i)));
        }
        return out;
    }

    // --- Mouse ---

    private float x(double blockX) {
        return (float) (width / 2.0 + (blockX - middleX) * zoom);
    }

    private float y(double blockZ) {
        return (float) (HEADER + (height - HEADER - FOOTER) / 2.0 + (blockZ - middleZ) * zoom);
    }

    private boolean onMap(double y) {
        return y >= HEADER && y < height - FOOTER;
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (super.mouseClicked(x, y, button))
            return true;
        if (!onMap(y))
            return false;
        pressed = true;
        dragged = false;
        pressX = x;
        pressY = y;
        return true;
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (!pressed)
            return super.mouseDragged(x, y, button, dx, dy);
        dragged |= Math.hypot(x - pressX, y - pressY) > 3;
        if (dragged) {
            middleX -= dx / zoom;
            middleZ -= dy / zoom;
        }
        return true;
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        if (!pressed)
            return super.mouseReleased(x, y, button);
        pressed = false;
        if (!dragged)
            click(x, y);
        return true;
    }

    private void click(double x, double y) {
        Plan.Way way = wayAt(x, y);
        if (way != null) {
            if (way.state() == State.IDLE)
                order(PlanPackets.Order.ROUTE, way.cabinet(), way.key(), null);
            return;
        }
        Plan.Train clicked = trainAt(x, y);
        Plan.Signal signal = clicked == null ? signalAt(x, y) : null;
        train = clicked == null || train != null && train == clicked.id ? null : Integer.valueOf(clicked.id);
        chosen = signal == null || signal.pos().equals(chosen) ? null : signal.pos();
        buttons();
    }

    /** The route from the chosen signal whose end is under the mouse. */
    private Plan.Way wayAt(double x, double y) {
        for (Plan.Way way : waysOf(chosen()))
            if (way.path().length >= 2 && Math.hypot(x(way.path()[way.path().length - 2]) - x, y(way.path()[way.path().length - 1]) - y) < 9)
                return way;
        return null;
    }

    private Plan.Train train() {
        return train == null ? null : plan.trains.stream().filter(t -> t.id == train).findFirst().orElse(null);
    }

    private Plan.Train trainAt(double x, double y) {
        for (Plan.Train train : plan.trains) {
            int[] plate = plate(train);
            float[] block = block(train);
            // Its block on the track, or its plate.
            if (Math.hypot(block[0] - x, block[1] - y) < reach() + 4
                    || x >= plate[0] - 3 && x <= plate[0] + plate[2] + 3 && y >= plate[1] - 2 && y <= plate[1] + 9)
                return train;
        }
        return null;
    }

    private Plan.Signal signalAt(double x, double y) {
        Plan.Signal best = null;
        double least = 11;
        for (Plan.Signal signal : plan.signals) {
            double distance = Math.hypot(lampX(signal) - x, lampY(signal) - y);
            // What can be worked from here goes first.
            if (signal.cabinet() < 0)
                distance += 3;
            if (distance < least) {
                least = distance;
                best = signal;
            }
        }
        return best;
    }

    /** How far a lamp stands from its track, in pixels: never as far as the next track. */
    private float aside() {
        return (float) Math.min(9, zoom * 0.42);
    }

    /** The lamp stands to the right of its track, as the driver sees it. */
    private float lampX(Plan.Signal signal) {
        return x(signal.x()) - signal.dz() * aside();
    }

    private float lampY(Plan.Signal signal) {
        return y(signal.z()) + signal.dx() * aside();
    }

    @Override
    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        if (!onMap(y))
            return false;
        double beforeX = middleX + (x - width / 2.0) / zoom, middleY = HEADER + (height - HEADER - FOOTER) / 2.0, beforeZ = middleZ + (y - middleY) / zoom;
        zoom = Math.clamp(zoom * Math.pow(1.2, dy), SMALLEST, LARGEST);
        middleX = beforeX - (x - width / 2.0) / zoom;
        middleZ = beforeZ - (y - middleY) / zoom;
        return true;
    }

    @Override
    public void tick() {
        super.tick();
        age++;
        var level = Minecraft.getInstance().level;
        if (level == null || !(level.getBlockEntity(at) instanceof com.clau.catenary.signal.LinesideBlockEntity)) {
            onClose();
            return;
        }
        plan.ask(LOOK);
    }

    // --- Drawing ---

    /** The diagram is the background: the buttons go over it. */
    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
        graphics.fill(0, 0, width, height, BACK);
        int bottom = height - FOOTER;
        graphics.enableScissor(0, HEADER, width, bottom);
        drawPlan(graphics, mouseX, mouseY);
        graphics.flush();
        graphics.disableScissor();

        graphics.fill(0, 0, width, HEADER, 0xFF262D35);
        graphics.fill(0, HEADER - 1, width, HEADER, 0xFF48525D);
        graphics.fill(0, bottom, width, height, 0xFF262D35);
        graphics.fill(0, bottom, width, bottom + 1, 0xFF48525D);
        graphics.drawString(font, title, 6, 8, 0xFFFFFF);
        legend(graphics, bottom - 12);

        int line = bottom + 6;
        for (Component said : says())
            for (var part : font.split(said, width - 12)) {
                graphics.drawString(font, part, 6, line, 0xE8ECF0);
                line += 10;
            }
        Component wrong = wrong();
        if (wrong != null) {
            int y = HEADER + 10;
            for (var part : font.split(wrong, width - 40)) {
                int w = font.width(part);
                graphics.fill((width - w) / 2 - 4, y - 2, (width + w) / 2 + 4, y + 10, 0xE0501A16);
                graphics.drawString(font, part, (width - w) / 2, y, 0xFFFFFF);
                y += 12;
            }
        }
    }

    /** What keeps it from working, if anything. */
    private Component wrong() {
        if (!plan.told)
            return null;
        if (!plan.powered)
            return text(plan.desk ? "no_power.desk" : "no_power");
        if (plan.tracks.isEmpty())
            return text("no_track");
        if (plan.desk && plan.cabinets.isEmpty())
            return text("no_cabinets");
        if (!plan.desk && plan.signals.stream().noneMatch(s -> s.cabinet() >= 0))
            return text("no_signals");
        return null;
    }

    /** What the player can do now, or what is known of the train that was clicked on: each a line of its own. */
    private List<Component> says() {
        Plan.Signal signal = chosen();
        if (signal == null)
            return train() == null ? List.of(text("say.choose")) : says(train());
        if (signal.cabinet() < 0)
            return List.of(text(signal.other() ? "say.other" : signal.ours() ? "say.line" : "say.create"));
        for (Plan.Way way : waysOf(signal))
            if (way.state() != State.IDLE)
                return List.of(text("say." + way.state().name().toLowerCase(Locale.ROOT), signal.name(), where(way)));
        if (waysOf(signal).isEmpty())
            return List.of(text("say.nowhere", signal.name()));
        return List.of(text(signal.automatic() ? "say.automatic" : "say.by_hand", signal.name()));
    }

    /**
     * What a traffic control knows of a train. From the track: where it is and what signal it comes to. From its
     * schedule: where it is bound. And only while an antenna hears its radio: how fast it goes and what its EVC does.
     */
    private List<Component> says(Plan.Train train) {
        List<Component> lines = new ArrayList<>();
        MutableComponent name = (train.name.isBlank() ? text("train") : Component.literal(train.name)).withStyle(ChatFormatting.BOLD);
        Plan.Signal next = train.next == null ? null : plan.signals.stream().filter(s -> s.pos().equals(train.next)).findFirst().orElse(null);
        Component ahead = next == null ? text("train.no_signal") : text(next.name().isEmpty() ? "train.signal.line" : "train.signal",
                Component.translatable("powergrid_catenary.signal.aspect." + next.aspect()), next.name());
        lines.add(text("train.head", name, Math.max(1, train.cars), ahead));
        lines.add(train.stops == 0 ? text("train.no_service").withStyle(ChatFormatting.GRAY)
                : text(train.bound.isBlank() ? "train.service.nowhere" : "train.service", train.stop, train.stops, text("train.doing." + train.doing), train.bound));
        if (!train.radio) {
            lines.add(text("train.no_radio").withStyle(ChatFormatting.GOLD));
            return lines;
        }
        MutableComponent radio = text(train.permitted > 0 ? "train.radio" : "train.radio.no_limit", SpeedUnit.shown(train.speed), SpeedUnit.shown(train.permitted),
                text("train.mode." + train.mode.toLowerCase(Locale.ROOT)));
        if (next != null)
            radio.append(text("train.radio.distance", Math.round(train.distance)));
        if (train.braking)
            radio.append(text("train.radio.braking").withStyle(ChatFormatting.RED));
        else if (train.warning)
            radio.append(text("train.radio.warning").withStyle(ChatFormatting.YELLOW));
        lines.add(radio.withStyle(ChatFormatting.AQUA));
        return lines;
    }

    private void legend(GuiGraphics graphics, int y) {
        int x = 6;
        for (var entry : new Object[][]{{"free", FREE}, {"taken", TAKEN}, {"set", SET}}) {
            Component label = text("legend." + entry[0]);
            graphics.fill(x, y + 3, x + 10, y + 6, (int) entry[1]);
            graphics.drawString(font, label, x + 13, y, 0xA8B0B8);
            x += 21 + font.width(label);
        }
    }

    private void drawPlan(GuiGraphics graphics, int mouseX, int mouseY) {
        // The corners of the cells, as the holes of a panel.
        if (zoom >= 14) {
            int left = (int) Math.floor(middleX - width / 2.0 / zoom), right = (int) Math.ceil(middleX + width / 2.0 / zoom);
            int top = (int) Math.floor(middleZ - height / 2.0 / zoom), bottom = (int) Math.ceil(middleZ + height / 2.0 / zoom);
            if ((right - left) * (bottom - top) < 6000)
                for (int cx = left; cx <= right; cx++)
                    for (int cz = top; cz <= bottom; cz++)
                        square(graphics, x(cx), y(cz), 0.5f, 0xFF1D242C);
        }
        float wide = (float) Math.clamp(zoom / 6, 2, 3.5);
        for (Plan.Track track : plan.tracks)
            if (!plan.taken.contains(track.block()))
                path(graphics, track.path(), wide, FREE);
        for (Plan.Track track : plan.tracks)
            if (plan.taken.contains(track.block()))
                path(graphics, track.path(), wide + 0.5f, TAKEN);
        boolean blink = age / 6 % 2 == 0;
        for (Plan.Way way : plan.ways)
            switch (way.state()) {
                case SET -> path(graphics, way.path(), wide + 1, SET);
                case SETTING -> path(graphics, way.path(), wide + 1, blink ? SETTING : 0xFF8A7A2A);
                case WAITING -> path(graphics, way.path(), wide + 1, blink ? WAITING : FREE);
                case USED -> path(graphics, way.path(), wide + 1, 0xFFFF5546);
                default -> {
                }
            }
        Plan.Signal chosenSignal = chosen();
        Plan.Way aimed = onMap(mouseY) ? wayAt(mouseX, mouseY) : null;
        for (RouteButton button : routeButtons)
            if (button.button.isHovered())
                aimed = plan.ways.stream().filter(w -> w.key().equals(button.key)).findFirst().orElse(null);
        if (aimed != null)
            path(graphics, aimed.path(), 2.5f, AIMED);
        if (train() != null)
            path(graphics, train().ahead, 1, AIMED);
        for (Plan.Switch s : plan.switches)
            drawSwitch(graphics, s, blink, wide);
        graphics.flush();

        drawStations(graphics);
        for (Plan.Portal portal : plan.portals)
            drawPortal(graphics, portal);
        for (Plan.Switch s : plan.switches)
            if (zoom > 12)
                label(graphics, s.name(), x(s.x()), y(s.z()) - 14, s.locked() ? 0x3FD060 : 0xB8C0C8);
        for (Plan.Signal signal : plan.signals)
            drawSignal(graphics, signal, chosenSignal == signal);
        for (Plan.Train train : plan.trains)
            drawTrain(graphics, train);
        graphics.flush();

        // Where the chosen signal can send a train, with the number of its button.
        int n = 0;
        for (Plan.Way way : waysOf(chosenSignal)) {
            n++;
            if (way.path().length < 2)
                continue;
            int x = Math.round(x(way.path()[way.path().length - 2])), y = Math.round(y(way.path()[way.path().length - 1]));
            int colour = way == aimed ? 0xFFFFFFFF : blink ? 0xFF3FD060 : 0xFF2C8F45;
            graphics.fill(x - 7, y - 7, x + 7, y + 7, colour);
            graphics.fill(x - 6, y - 6, x + 6, y + 6, BACK);
            graphics.drawString(font, String.valueOf(n), x - font.width(String.valueOf(n)) / 2, y - 4, 0xFFFFFF);
        }
    }

    /** A station with several tracks is named once, on a plate above them, and each of its tracks has its number. */
    private void drawStations(GuiGraphics graphics) {
        record Stop(String station, String track, float x, float y) {
        }
        List<List<Stop>> stations = new ArrayList<>();
        for (Plan.Station station : plan.stations) {
            var named = TRACK.matcher(station.name().trim());
            Stop stop = named.matches() ? new Stop(named.group(1).trim(), named.group(2), x(station.x()), y(station.z()))
                    : new Stop(station.name().trim(), "", x(station.x()), y(station.z()));
            // The tracks of one station stand near each other.
            List<Stop> of = stations.stream().filter(l -> l.getFirst().station().equalsIgnoreCase(stop.station())
                    && Math.abs(l.getFirst().x() - stop.x()) < 8 * zoom && Math.abs(l.getFirst().y() - stop.y()) < 10 * zoom).findFirst().orElse(null);
            if (of == null)
                stations.add(of = new ArrayList<>());
            of.add(stop);
        }
        for (List<Stop> station : stations) {
            float left = Float.MAX_VALUE, right = -Float.MAX_VALUE, top = Float.MAX_VALUE;
            for (Stop stop : station) {
                left = Math.min(left, stop.x());
                right = Math.max(right, stop.x());
                top = Math.min(top, stop.y());
                if (stop.track().isEmpty() || zoom < 12)
                    square(graphics, stop.x(), stop.y(), 3, 0xFFE8ECF0);
            }
            graphics.flush();
            for (Stop stop : station)
                if (!stop.track().isEmpty() && zoom >= 12) {
                    int w = Math.max(9, font.width(stop.track()) + 4), x = Math.round(stop.x()), y = Math.round(stop.y());
                    graphics.fill(x - w / 2 - 1, y - 6, x - w / 2 + w + 1, y + 6, EDGE);
                    graphics.fill(x - w / 2, y - 5, x - w / 2 + w, y + 5, PLATE);
                    graphics.drawString(font, stop.track(), x - font.width(stop.track()) / 2f + 0.5f, y - 4, 0xFFFFFF, false);
                }
            String name = station.getFirst().station().toUpperCase(Locale.ROOT);
            int w = font.width(name) + 10, x = Math.round((left + right) / 2), y = Math.round(top - (float) Math.min(zoom, 26) - 8);
            graphics.fill(x - w / 2 - 1, y - 7, x - w / 2 + w + 1, y + 8, EDGE);
            graphics.fill(x - w / 2, y - 6, x - w / 2 + w, y + 7, PLATE);
            graphics.drawString(font, name, x - w / 2 + 5, y - 3, 0xFFFFFF, false);
        }
    }

    /** The way that is closed has a gap at the fork; while it moves, both have. */
    private void drawSwitch(GuiGraphics graphics, Plan.Switch s, boolean blink, float wide) {
        float x = x(s.x()), y = y(s.z());
        for (boolean open : new boolean[]{false, true})
            for (boolean reverse : new boolean[]{false, true}) {
                float[] end = reverse ? s.reverse() : s.normal();
                if (end.length < 2 || open != (reverse == s.reversed() && !s.moving()))
                    continue;
                float dx = x(end[0]) - x, dy = y(end[1]) - y;
                if (open)
                    line(graphics, x, y, x + dx, y + dy, wide + 0.5f, s.locked() ? SET : 0xFFE8ECF0);
                else
                    line(graphics, x + dx * 0.25f, y + dy * 0.25f, x + dx * 0.85f, y + dy * 0.85f, wide + 2.5f, s.moving() && blink ? SETTING : BACK);
            }
    }

    private void drawSignal(GuiGraphics graphics, Plan.Signal signal, boolean isChosen) {
        boolean worked = signal.cabinet() >= 0;
        float x = lampX(signal), y = lampY(signal), size = worked ? 4 : 2.5f;
        int lamp = switch (signal.aspect()) {
            case "clear" -> 0xFF35E05A;
            case "caution" -> 0xFFFFD83A;
            case "stop" -> 0xFFFF3B30;
            default -> 0xFF3A3F45;
        };
        int edge = isChosen ? 0xFFFFFFFF : worked ? signal.automatic() ? 0xFF4FC3FF : 0xFFFFC24A : 0xFF6A737D;
        // Its foot on the track, the lamp, and a point the way its trains go.
        line(graphics, x(signal.x()), y(signal.z()), x, y, 1, edge);
        float tip = size + (worked ? 6 : 4);
        triangle(graphics, x + signal.dx() * tip, y + signal.dz() * tip, x - signal.dz() * size, y + signal.dx() * size, x + signal.dz() * size, y - signal.dx() * size, edge);
        square(graphics, x, y, size + 1, edge);
        square(graphics, x, y, size, BACK);
        square(graphics, x, y, size - 1, lamp);
        if (worked)
            // Behind it, where neither its own track nor the next one runs.
            label(graphics, signal.name(), x - signal.dx() * (size + 4 + font.width(signal.name()) / 2f), y - signal.dz() * 12 - 4, signal.automatic() ? 0x4FC3FF : 0xFFC24A);
    }

    /** How long the block of a train is drawn from its middle to an end, in pixels. */
    private float reach() {
        return (float) Math.clamp(zoom * 0.3, 6, 11);
    }

    /** The middle of the block of a train on the screen, and the way it goes: it stands in the middle of its section. */
    private float[] block(Plan.Train train) {
        float[] shown = train.shown();
        return new float[]{x(shown[0]), y(shown[1]), shown[2], shown[3]};
    }

    /**
     * A train as a traffic control panel shows it: a block of its own colour in the middle of the section it is in,
     * with a point the way it goes, and its name on a plate beside it. The rest stands below when it is clicked on.
     */
    private void drawTrain(GuiGraphics graphics, Plan.Train train) {
        float[] block = block(train);
        float x = block[0], y = block[1], dx = block[2], dz = block[3];
        boolean isChosen = this.train != null && this.train == train.id;
        int own = TRAINS[Math.floorMod(train.id, TRAINS.length)];
        for (int layer = 0; layer < 2; layer++) {
            float wide = layer == 0 ? 11 : 8, half = wide / 2, reach = reach() + (layer == 0 ? 1.5f : 0), tip = layer == 0 ? 7 : 5;
            int colour = layer == 0 ? isChosen ? 0xFFFFFFFF : BACK : own;
            line(graphics, x - dx * reach, y - dz * reach, x + dx * reach, y + dz * reach, wide, colour);
            if (train.heads)
                triangle(graphics, x + dx * (reach + tip), y + dz * (reach + tip), x + dx * reach - dz * half, y + dz * reach + dx * half,
                        x + dx * reach + dz * half, y + dz * reach - dx * half, colour);
        }
        graphics.flush();
        int[] plate = plate(train);
        graphics.fill(plate[0] - 3, plate[1] - 2, plate[0] + plate[2] + 3, plate[1] + 9, isChosen ? 0xFFFFFFFF : own);
        graphics.drawString(font, words(train), plate[0], plate[1], 0xFF10141A, false);
    }

    /** What stands on the plate of a train: its name, and no more. */
    private String words(Plan.Train train) {
        return train.name.isBlank() ? text("train").getString() : train.name;
    }

    /** Where the name of a train stands: left, top and width. Beside its block, clear of the track whichever way that runs. */
    private int[] plate(Plan.Train train) {
        float[] block = block(train);
        int w = font.width(words(train));
        return new int[]{Math.round(block[0] + block[3] * (11 + w / 2f) - w / 2f), Math.round(block[1] - Math.abs(block[2]) * 16 - 4), w};
    }

    /** The name at an end of a track that was cut: the track goes on where the same name stands. */
    private void drawPortal(GuiGraphics graphics, Plan.Portal portal) {
        int w = Math.max(9, font.width(portal.name()) + 4), x = Math.round(x(portal.x())), y = Math.round(y(portal.z()));
        graphics.fill(x - w / 2 - 1, y - 6, x - w / 2 + w + 1, y + 6, 0xFFFFD23A);
        graphics.fill(x - w / 2, y - 5, x - w / 2 + w, y + 5, PLATE);
        graphics.drawString(font, portal.name(), x - font.width(portal.name()) / 2f + 0.5f, y - 4, 0xFFFFD23A, false);
    }

    private void label(GuiGraphics graphics, String text, float x, float y, int colour) {
        int w = font.width(text), left = Math.round(x - w / 2f), top = Math.round(y);
        graphics.fill(left - 1, top - 1, left + w + 1, top + 8, 0xC00E1216);
        graphics.drawString(font, text, left, top, colour, false);
    }

    /** A line of the diagram; where the track is cut, it is not drawn across the cut. */
    private void path(GuiGraphics graphics, float[] path, float wide, int colour) {
        for (int i = 0; i + 3 < path.length; i += 2)
            if (!Float.isNaN(path[i]) && !Float.isNaN(path[i + 2]))
                line(graphics, x(path[i]), y(path[i + 1]), x(path[i + 2]), y(path[i + 3]), wide, colour);
    }

    private static void square(GuiGraphics graphics, float x, float y, float half, int colour) {
        quad(graphics, x - half, y - half, x - half, y + half, x + half, y + half, x + half, y - half, colour);
    }

    private static void triangle(GuiGraphics graphics, float x1, float y1, float x2, float y2, float x3, float y3, int colour) {
        quad(graphics, x1, y1, x2, y2, x3, y3, x3, y3, colour);
        quad(graphics, x1, y1, x3, y3, x2, y2, x2, y2, colour);
    }

    private static void line(GuiGraphics graphics, float x1, float y1, float x2, float y2, float wide, int colour) {
        float dx = x2 - x1, dy = y2 - y1, length = (float) Math.hypot(dx, dy);
        if (length < 1e-3)
            return;
        float nx = -dy / length * wide / 2, ny = dx / length * wide / 2, ex = dx / length * wide / 4, ey = dy / length * wide / 4;
        // A bit longer at both ends, so that the pieces of a curve leave no gaps.
        quad(graphics, x1 - nx - ex, y1 - ny - ey, x1 + nx - ex, y1 + ny - ey, x2 + nx + ex, y2 + ny + ey, x2 - nx + ex, y2 - ny + ey, colour);
    }

    private static void quad(GuiGraphics graphics, float x1, float y1, float x2, float y2, float x3, float y3, float x4, float y4, int colour) {
        var matrix = graphics.pose().last().pose();
        VertexConsumer buffer = graphics.bufferSource().getBuffer(RenderType.gui());
        buffer.addVertex(matrix, x1, y1, 0).setColor(colour);
        buffer.addVertex(matrix, x2, y2, 0).setColor(colour);
        buffer.addVertex(matrix, x3, y3, 0).setColor(colour);
        buffer.addVertex(matrix, x4, y4, 0).setColor(colour);
    }

    private static MutableComponent text(String key, Object... args) {
        return Component.translatable("powergrid_catenary.plan." + key, args);
    }

    // --- For the tests that look at it ---

    /** Clicks on a train by its name, as a player does. */
    public boolean clickTrain(String name) {
        for (Plan.Train train : plan.trains)
            if (train.name.equals(name)) {
                float[] block = block(train);
                mouseClicked(block[0], block[1], 0);
                mouseReleased(block[0], block[1], 0);
                return true;
            }
        return false;
    }

    /** Where the front of a train is drawn now, in cells of the diagram, or {@code null}. */
    public float[] frontOf(String name) {
        return plan.trains.stream().filter(t -> t.name.equals(name)).findFirst().map(Plan.Train::shown).orElse(null);
    }

    /** The names at the ends of the tracks that were cut to lay the diagram out straight. */
    public List<String> portals() {
        return plan.portals.stream().map(Plan.Portal::name).toList();
    }

    /** Clicks on a signal of a cabinet by its name, as a player does. */
    public boolean clickSignal(String name) {
        for (Plan.Signal signal : plan.signals)
            if (signal.name().equals(name)) {
                mouseClicked(lampX(signal), lampY(signal), 0);
                mouseReleased(lampX(signal), lampY(signal), 0);
                return true;
            }
        return false;
    }

    /** Clicks on the end of a route of the chosen signal, by its number. */
    public boolean clickWay(int number) {
        var found = waysOf(chosen());
        if (number < 1 || number > found.size())
            return false;
        float[] path = found.get(number - 1).path();
        mouseClicked(x(path[path.length - 2]), y(path[path.length - 1]), 0);
        mouseReleased(x(path[path.length - 2]), y(path[path.length - 1]), 0);
        return true;
    }

    /** Clicks on the button with this text in it. */
    public boolean clickButton(String part) {
        for (var child : children())
            if (child instanceof Button button && button.visible && button.active && button.getMessage().getString().contains(part)) {
                mouseClicked(button.getX() + 5, button.getY() + 5, 0);
                mouseReleased(button.getX() + 5, button.getY() + 5, 0);
                return true;
            }
        return false;
    }

    public String shown() {
        return String.join(" / ", says().stream().map(Component::getString).toList()) + (wrong() == null ? "" : " | " + wrong().getString()) + " | " + plan.ways.size() + " routes, " + plan.trains.size() + " trains, " + plan.tracks.size() + " tracks";
    }
}
