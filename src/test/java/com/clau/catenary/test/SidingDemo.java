package com.clau.catenary.test;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.linking.Linkable;
import com.clau.catenary.onboard.AntennaBlockEntity;
import com.clau.catenary.onboard.DmiBlockEntity;
import com.clau.catenary.onboard.EvcBlockEntity;
import com.lycoris.loconautics.common.sable.SubLevelBlocks;
import com.lycoris.loconautics.registry.LoconauticsRegistries;
import com.lycoris.loconautics.trainphysics.SableTrain;
import com.lycoris.loconautics.trainphysics.spawn.SableTrainSpawner;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.trains.track.TrackShape;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.patryk3211.powergrid.collections.ModdedBlocks;
import org.patryk3211.powergrid.collections.ModdedItems;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.creative.CreativeSourceBlockEntity;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;
import org.patryk3211.powergrid.electricity.wire.HangingWireEntity;

import java.util.Comparator;
import java.util.function.Consumer;

/**
 * Started with -Pdemo=apartadero: an oval of Create track with a passing loop under catenary, with light signals
 * that each tell a switchable balise through a LEU what they show, a switch machine with its route indicator, a dynamic
 * speed sign, and two trains of Loconautics. Their motors are always on: only the EVC, through the handbrake, holds
 * them at the signals and keeps them to the limits. Left open for the player.
 *
 * The station is worked by an interlocking cabinet, which found its signals and its switch by itself and sends the
 * trains through on its own; beside it a control desk shows the whole line, where the player can take it in hand.
 * With -Pdemo=apartadero-mirar it works the desk by itself, takes pictures of its screen and closes.
 */
@EventBusSubscriber(modid = PowerGridCatenary.ID, value = Dist.CLIENT)
public class SidingDemo {
    static final boolean ON = System.getProperty("catenary.demo", "").startsWith("apartadero");
    private static final boolean LOOK = System.getProperty("catenary.demo", "").startsWith("apartadero-mirar");
    /** Only the first pictures, of the blocks by the track, and out. */
    private static final boolean BRIEF = "apartadero-mirar-poco".equals(System.getProperty("catenary.demo"));
    /** With -Pdemo=apartadero-via: the same, with the turnout, the crossings and the slopes of the pictures, and track in the hand to lay some. */
    private static final boolean TRACK = "apartadero-via".equals(System.getProperty("catenary.demo"));
    /** With -Pdemo=apartadero-fotos: the same line dressed for a picture, see {@link PhotoShoot}. */
    static final boolean PHOTO = "apartadero-fotos".equals(System.getProperty("catenary.demo"));
    /** How high the arms of the catenary are over the track: more for the tall train of the pictures. */
    private static final int HIGH = PHOTO ? 8 : 6;
    private static final boolean CC = net.neoforged.fml.ModList.get().isLoaded("computercraft");
    static final int Y = -60;
    /** The antenna of the radio, on a short mast of girders. */
    private static final BlockPos ANTENNA = new BlockPos(-34, Y + 2, 7);
    /**
     * The signal of the far straight, D, has no cable to the manager: it goes to a concentrator beside it, the
     * concentrator to an antenna of its own, and that antenna talks to the one of the manager on their frequency.
     */
    private static final BlockPos FAR_BOX = new BlockPos(8, Y, 36), FAR_ANTENNA = new BlockPos(5, Y + 2, 36);
    /** The antenna of the row of blocks to look at, and the concentrator before it. */
    private static final BlockPos SHOW_ANTENNA = new BlockPos(-44, Y + 2, 22), SHOW_BOX = new BlockPos(-42, Y, 20);
    static final BlockPos FORK = new BlockPos(-24, Y, 0), MACHINE = new BlockPos(-28, Y, 3),
            CABINET = new BlockPos(-30, Y, 7), DESK = new BlockPos(-28, Y, 7), COMPUTER = new BlockPos(-26, Y, 7),
            ROUTE = new BlockPos(-26, Y + 2, 3), DYNAMIC = new BlockPos(-40, Y + 2, 3), DYNAMIC_BALISE = new BlockPos(-40, Y, 3),
            START_BLUE = new BlockPos(-35, Y, 3), START_RED = new BlockPos(56, Y, 3);

    /** A light signal with the switchable balise that tells of it: x of each, the side they stand on, the track, the way. */
    private record Signal(String name, int x, int baliseX, int z, int trackZ, boolean east) {
        BlockPos pos() {
            return new BlockPos(x, Y + 1, z);
        }

        BlockPos balise() {
            return new BlockPos(baliseX, Y, z);
        }

        BlockPos leu() {
            return new BlockPos(baliseX, Y, z + (z > trackZ ? 1 : -2));
        }
    }

    private static final Signal A = new Signal("A", -34, -45, 3, 0, true), MAIN_IN = new Signal("Min", -6, -16, 3, 0, true),
            LOOP_IN = new Signal("Sin", 6, 1, -3, -5, true), MAIN_OUT = new Signal("B", 36, 26, 3, 0, true),
            LOOP_OUT = new Signal("C", 18, 12, -3, -5, true), TOP = new Signal("D", 10, 22, 38, 40, false);
    private static final Signal[] SIGNALS = {A, MAIN_IN, LOOP_IN, MAIN_OUT, LOOP_OUT, TOP};
    private static boolean created, armed;
    private static int clientTicks;
    static int t;
    private static SableTrain red, blue;

    @SubscribeEvent
    static void client(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (!ON)
            return;
        if (!created && mc.screen instanceof TitleScreen && mc.getOverlay() == null) {
            created = true;
            mc.options.pauseOnLostFocus = false;
            GameRules rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            String name = "Prueba apartadero " + System.currentTimeMillis() / 1000;
            mc.createWorldOpenFlows().createFreshLevel(name,
                    new LevelSettings(name, GameType.CREATIVE, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(1, false, false),
                    reg -> reg.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), mc.screen);
            return;
        }
        if (mc.player == null || mc.level == null)
            return;
        clientTicks++;
        if (clientTicks == 40) {
            mc.player.connection.sendCommand("time set 6000");
            mc.player.connection.sendCommand("forceload add -72 -16 80 48");
            if (PHOTO)
                mc.player.connection.sendCommand("forceload add 104 -32 120 16");
        }
        if (clientTicks == 80)
            armed = true;
        if (LOOK)
            look(mc);
        else if (PHOTO)
            PhotoShoot.client(mc, t);
        else if (t > 300 && t < 3000 && t % 300 == 0)
            net.minecraft.client.Screenshot.grab(mc.gameDirectory, "siding" + t + ".png", mc.getMainRenderTarget(), m -> {});
    }

    private static int looked;

    /** Works the desk as a player does, and takes a picture after each step. */
    private static void look(Minecraft mc) {
        if (t < 260)
            return;
        looked++;
        if (BRIEF) {
            brief(mc);
            return;
        }
        var plan = mc.screen instanceof com.clau.catenary.client.PlanScreen p ? p : null;
        switch (looked) {
            case 1 -> {
                mc.options.hideGui = true;
                stand(mc, -34.5, 12.6, 180, -8);
            }
            case 10 -> picture(mc, "antena");
            case 11 -> stand(mc, -27, 9.4, 180, 38);
            case 20 -> picture(mc, "mesa");
            case 22 -> stand(mc, -24.8, 10.4, 140, 30);
            case 33 -> picture(mc, "mesa-lado");
            case 35 -> stand(mc, -23.5, 10.6, 180, -8);
            case 60 -> {
                picture(mc, "monitor");
                mc.options.hideGui = false;
            }
            case 200 -> picture(mc, "monitor-s1");
            case 300 -> picture(mc, "monitor-paso");
            case 330 -> {
                stand(mc, -27.5, 10.2, 180, 25);
                sampling = true;
            }
            case 335 -> mc.gameMode.useItemOn(mc.player, net.minecraft.world.InteractionHand.MAIN_HAND,
                    new net.minecraft.world.phys.BlockHitResult(DESK.getCenter(), Direction.SOUTH, DESK, false));
            case 370 -> picture(mc, "plano");
            case 375 -> said("click train " + plan.clickTrain("Azul"));
            case 395 -> {
                picture(mc, "tren");
                said("says " + plan.shown());
            }
            case 400 -> said("click train " + plan.clickTrain("Rojo"));
            case 420 -> {
                picture(mc, "tren-rojo");
                said("says " + plan.shown());
            }
            case 600 -> {
                sampling = false;
                glide();
            }
            case 605 -> said("click S1 " + plan.clickSignal("S1"));
            case 620 -> picture(mc, "s1-auto");
            case 625 -> said("by hand " + (plan.clickButton("Mode:") || plan.clickButton("Modo:")));
            case 650 -> picture(mc, "s1-mano");
            case 700 -> picture(mc, "s1-espera");
            case 705 -> said("way 2 " + plan.clickWay(2));
            case 725 -> picture(mc, "s1-moviendo");
            case 780 -> picture(mc, "s1-paso");
            case 900 -> picture(mc, "s1-usado");
            case 1100 -> picture(mc, "s1-despues");
            case 1110 -> {
                mc.setScreen(null);
                mc.gameMode.useItemOn(mc.player, net.minecraft.world.InteractionHand.MAIN_HAND,
                        new net.minecraft.world.phys.BlockHitResult(CABINET.getCenter(), Direction.SOUTH, CABINET, false));
            }
            case 1140 -> picture(mc, "armario");
            // The blades of the switch, from above and from beside the track, each way.
            case 1145 -> {
                mc.setScreen(null);
                mc.options.hideGui = true;
                mc.player.connection.sendCommand("gamemode spectator");
                hold = com.clau.catenary.interlocking.Route.Setting.NORMAL;
            }
            case 1150 -> fly(mc, FORK.getX() + 9.3, Y + 3, FORK.getZ() + 0.2, 180, 90);
            case 1200 -> picture(mc, "aguja-directa");
            case 1202 -> hold = com.clau.catenary.interlocking.Route.Setting.REVERSE;
            case 1275 -> picture(mc, "aguja-desviada");
            case 1277 -> fly(mc, FORK.getX() + 12.5, Y + 0.9, FORK.getZ() + 3.4, 131, 25);
            case 1300 -> picture(mc, "aguja-lado-desviada");
            case 1302 -> hold = com.clau.catenary.interlocking.Route.Setting.NORMAL;
            case 1370 -> {
                picture(mc, "aguja-lado-directa");
                if (mc.level.getBlockEntity(MACHINE) instanceof com.clau.catenary.interlocking.PointMachineBlockEntity machine)
                    said("blades: gauge %s, normal %d points, reverse %d points, %s".formatted(machine.gauge(),
                            machine.line(com.clau.catenary.interlocking.Route.Setting.NORMAL).length / 3,
                            machine.line(com.clau.catenary.interlocking.Route.Setting.REVERSE).length / 3, machine.position()));
            }
            case 1380 -> mc.stop();
            default -> {
            }
        }
        if (plan != null && looked % 50 == 0)
            said(plan.shown());
    }

    private static int told = -1;
    /** Which way the switch is held for a picture of its blades, if any. */
    private static volatile com.clau.catenary.interlocking.Route.Setting hold;

    /** Only the pictures of the blocks: each of the row that {@link #showroom} sets out, from near, and out. */
    private static void brief(Minecraft mc) {
        Object[][] shots = {
                {"muestra-antenas", -42.5, SHOW - 4.2, 0f, -12f}, {"muestra-antena-cerca", -43.6, SHOW - 2.4, 0f, -32f}, {"muestra-radio", -40.5, SHOW - 1.3, 0f, 42f},
                {"muestra-antena-lado", -48.5, SHOW + 0.5, 270f, -22f}, {"muestra-antena-sesgo", -46.5, SHOW - 3.2, 322f, -24f},
                // The two boxes of its frequency, filled as a player fills them, and the concentrator before it.
                {"!item replace entity @s weapon.mainhand with minecraft:gold_ingot"}, {"#slot first"},
                {"!item replace entity @s weapon.mainhand with minecraft:lapis_lazuli"}, {"#slot second"},
                {"!item replace entity @s weapon.mainhand with minecraft:air"}, {"#wait"}, {"#wait"}, {"#frequency"},
                {"muestra-frecuencia", -43.5, SHOW - 1.7, 0f, -33f}, {"muestra-frecuencia-lejos", -42.6, SHOW - 5.2, 14f, -14f},
                {"muestra-concentrador", -41.5, SHOW - 4.4, 0f, 30f}, {"muestra-concentrador-lado", -39.6, SHOW - 3.6, 48f, 26f},
                {"muestra-concentrador-atras", -43.4, SHOW + 0.4, 218f, 30f}, {"~muestra-concentrador-alto", -41.5, SHOW - 1.5, 180f, 90f, 2.2},
                {"~muestra-lejana", 9.5, 31.5, 20f, 22f, 2.4}, {"~muestra-lejana-lado", 12.5, 39.0, 122f, 14f, 1.2},
                {"muestra-semaforo", -37.5, SHOW - 2.4, 0f, -9f}, {"muestra-semaforo-lado", -35.9, SHOW - 1.6, 48f, -8f}, {"muestra-semaforo-atras", -36.2, SHOW + 2.6, 143f, -8f},
                {"muestra-senal", -34.5, SHOW - 1.5, 0f, 4f}, {"muestra-senal-luminosa", -32.5, SHOW - 1.5, 0f, 4f}, {"muestra-senales-atras", -32.0, SHOW + 2.4, 121f, 2f},
                {"muestra-balizas", -28.5, SHOW - 1.4, 0f, 48f}, {"muestra-balizas-lado", -30.6, SHOW + 1.9, 225f, 38f},
                {"muestra-pantografos", -24.0, SHOW - 3.6, 0f, -6f}, {"muestra-pantografo-cerca", -25.5, SHOW - 1.5, 0f, 6f}, {"muestra-pantografo-cabeza", -25.5, SHOW - 2.6, 0f, -38f},
                {"muestra-a-bordo", -17.5, SHOW - 1.6, 0f, 30f}, {"muestra-a-bordo-atras", -17.5, SHOW + 2.6, 180f, 30f},
                {"antena", -34.5, 12.6, 180f, -8f},
                // The track: beside the one of Create, each of its shapes, and the turnout and a curve of the line.
                {"via-recta", -36.5, RAILS - 3.6, 0f, 45f, 2.0}, {"via-recta-cerca", -36.0, RAILS - 2.0, 0f, 52f, 1.0}, {"via-recta-lado", -45.5, RAILS + 0.5, 270f, 24f, 1.5},
                {"via-diagonal", -29.0, RAILS - 4.5, 0f, 42f, 4.0}, {"via-rampa", -18.0, RAILS - 6.0, 0f, 18f, 3.0}, {"via-rampa-lado", -14.5, RAILS - 4.5, 40f, 24f, 4.0},
                {"via-cruces", -5.0, RAILS - 5.0, 0f, 48f, 5.0}, {"via-cruces-2", 7.0, RAILS - 5.0, 0f, 48f, 5.0},
                {"~lejos", -3.0, 56.0, 180f, 90f, 9.0}, {"#wait"}, {"#wait"},
                {"via-desvio-alto@", -3.6, -0.9, 180f, 90f, 9.2}, {"via-desvio-sesgo@", 5.5, 4.2, 122f, 30f, 2.6},
                {"via-corazon-directa-alto@", 0.3, -0.5, 180f, 90f, 2.4}, {"via-agujas-directa-alto@", -8.4, 0.7, 180f, 90f, 2.6},
                {"#set REVERSE"}, {"#wait"}, {"#wait"}, {"#wait"},
                {"via-agujas-desviada-alto@", -8.4, 0.7, 180f, 90f, 2.6}, {"via-agujas-desviada-lado@", -5.6, 3.6, 131f, 25f, 0.6},
                {"via-corazon-alto@", 0.3, -0.5, 180f, 90f, 2.4}, {"via-corazon-cerca@", 1.6, 2.4, 146f, 28f, 0.0}, {"via-corazon-lado@", -2.4, 2.4, 225f, 28f, 0.0},
                {"via-corazon-cabina@", -4.5, 0.97, 270f, 27f, 0.0}, {"via-corazon-desde-la-curva@", 3.5, -1.6, 100f, 30f, 0.0}, {"via-traviesas-largas@", -1.0, -1.0, 180f, 90f, 5.8},
                {"#set NORMAL"},
                {"~via-cruce-alto", 30.5, 68.5, 180f, 90f, 2.6}, {"~via-cruce-cerca", 32.9, 70.9, 135f, 30f, 0.2}, {"~via-cruce-sesgado-alto", 48.5, 68.5, 180f, 90f, 4.4},
                {"~via-cruce-sesgado-cerca", 52.0, 70.6, 122f, 30f, 0.4},
                {"via-curva", 62.0, 6.0, 300f, 35f, 5.0}, {"via-curva-cerca", 66.0, 0.5, 290f, 30f, 1.6},
                {"via-apartadero", 14.0, 1.5, 180f, 40f, 3.0}, {"via-apartadero-curva", -3.0, -1.0, 250f, 35f, 3.0}, {"via-curva-pintada", -6.0, -8.5, 45f, 30f, 2.0},
                {"via-desvio-con-hilo", -15.0, 2.9, 200f, 34f, 1.2},
                {"~via-rampa-cerca", -17.4, RAILS - 2.6, 48f, 22f, 0.0}, {"~via-rampa-arriba", -22.0, RAILS + 5.5, 234f, 9f, 2.6}, {"~via-rampa-entera", -24.5, RAILS - 0.5, 285f, 10f, 1.4},
                {"~via-rampa-de-frente", -18.5, RAILS - 5.0, 0f, 6f, 0.4},
                {"~lejos", 0.5, -35.0, 180f, 2f, 2.6}, {"#wait"}, {"#wait"}, {"#wait"},
                {"~via-cuestas-lado", 0.5, -35.0, 180f, 2f, 2.6}, {"~via-cuestas", -36.0, -73.0, 270f, 12f, 4.5}, {"~via-cuesta-nuestra", -34.0, -66.5, 285f, 6f, 0.6},
                {"~lejos", -94.0, -29.0, 180f, 90f, 60.0}, {"#wait"}, {"#wait"}, {"#wait"},
                {"~via-curvas-alto", -94.0, -29.0, 180f, 90f, 60.0}, {"via-curva-amplia", -70.0, -12.5, 100f, 22f, 7.0},
                {"~lejos", 13.5, 98.0, 180f, 90f, 34.0}, {"#wait"}, {"#wait"}, {"#wait"},
                {"~via-eses-alto", 13.5, 98.0, 180f, 90f, 34.0}, {"~via-ese-corta-alto", -1.0, 98.0, 180f, 90f, 19.0}, {"~via-ese-larga-alto", 27.0, 98.0, 180f, 90f, 22.0},
                {"~via-ese-create", -13.0, 90.5, 285f, 24f, 3.2}, {"~via-ese-nuestra", -13.0, 100.5, 285f, 24f, 3.2},
                {"~via-ese-create-baja", -11.0, 90.5, 270f, 12f, 0.9}, {"~via-ese-nuestra-baja", -11.0, 100.5, 270f, 12f, 0.9},
                // The same turnout worked by a switch stand of Steam 'n' Rails, if that mod is there.
                {"~otro-lejos", -3.0, 114.0, 180f, 90f, 9.0}, {"#wait"}, {"#wait"},
                {"~otro-desvio-alto", -2.63, 114.63, 180f, 90f, 9.2}, {"~otro-agujas-directa-alto", -7.43, 116.23, 180f, 90f, 2.6}, {"~otro-palanca-directa", -5.0, 120.5, 126f, 22f, 1.2},
                {"#stand REVERSE_LEFT"}, {"#wait"}, {"#wait"}, {"#wait"},
                {"~otro-agujas-desviada-alto", -7.43, 116.23, 180f, 90f, 2.6}, {"~otro-palanca-desviada", -5.0, 120.5, 126f, 22f, 1.2}, {"~otro-corazon-alto", 1.27, 115.03, 180f, 90f, 2.4},
                {"~otro-desvio-sesgo", 6.47, 119.73, 122f, 30f, 2.6},
                // The same without instances, as a shader pack has it.
                {"!flywheel backend flywheel:off"},
                {"~lejos", -3.0, 56.0, 180f, 90f, 9.0}, {"#wait"}, {"#wait"},
                {"sin-instancias-desvio-alto@", -3.6, -0.9, 180f, 90f, 9.2}, {"sin-instancias-corazon-cerca@", 1.6, 2.4, 146f, 28f, 0.0},
                {"sin-instancias-curva-pintada", -6.0, -8.5, 45f, 30f, 2.0}, {"~sin-instancias-rampa-entera", -24.5, RAILS - 0.5, 285f, 10f, 1.4},
                {"#hold NORMAL"}, {"#wait"}, {"#wait"}, {"#wait"}, {"sin-instancias-agujas-directa-alto", -21.5, -0.4, 180f, 90f, 5.4}, {"#free"},
                {"~otro-lejos", -3.0, 114.0, 180f, 90f, 9.0}, {"#wait"}, {"#wait"},
                {"~sin-instancias-otro-agujas-desviada-alto", -7.43, 116.23, 180f, 90f, 2.6}, {"#stand NORMAL"}, {"#wait"}, {"#wait"}, {"#wait"},
                {"~sin-instancias-otro-desvio-alto", -2.63, 114.63, 180f, 90f, 9.2}};
        if (looked == 1) {
            mc.options.hideGui = true;
            // A longer lens, to see the paint from where the whole block still fits.
            mc.options.fov().set(50);
        }
        int shot = (looked - 1) / 12, step = (looked - 1) % 12;
        if (shot >= shots.length) {
            mc.options.fov().set(70);
            mc.stop();
            return;
        }
        if (shots[shot].length == 1) {
            // An order to the game instead of a picture, or to the switch, or a wait.
            String order = (String) shots[shot][0];
            if (step == 0 && order.startsWith("!"))
                mc.player.connection.sendCommand(order.substring(1));
            else if (step == 0 && order.startsWith("#hold "))
                hold = com.clau.catenary.interlocking.Route.Setting.valueOf(order.substring(6));
            else if (step == 0 && order.equals("#free"))
                hold = null;
            else if (step == 0 && order.startsWith("#set "))
                clean = order.substring(5);
            else if (step == 0 && order.startsWith("#stand "))
                stand = order.substring(7);
            else if (order.startsWith("#slot "))
                slot(mc, order.endsWith("first"), step);
            else if (step == 0 && order.equals("#frequency") && mc.level.getBlockEntity(SHOW_ANTENNA) instanceof com.clau.catenary.radio.TrackAntennaBlockEntity antenna)
                said("frequency of the antenna of the row: tuned " + antenna.tuned() + ", it says: " + antenna.linkLine().getString());
            return;
        }
        String name = (String) shots[shot][0];
        double x = (double) shots[shot][1], z = (double) shots[shot][2];
        boolean hover = name.startsWith("~") || name.endsWith("@");
        if (name.startsWith("~"))
            name = name.substring(1);
        if (name.endsWith("@")) {
            // Told from the nose of the frog of the turnout with nothing over it, wherever the curve puts it; x along the main line.
            name = name.substring(0, name.length() - 1);
            if (mc.level.getBlockEntity(CLEAN) instanceof com.clau.catenary.interlocking.PointMachineBlockEntity machine && machine.turnout() != null && machine.turnout().frog != null) {
                var turnout = machine.turnout();
                Vec3 nose = turnout.main.rail(turnout.frog.noseMain(), turnout.side * com.clau.catenary.interlocking.Turnout.GAUGE);
                if (step == 0 && shot != told) {
                    told = shot;
                    System.out.printf("DEMO frog: nose at %.2f %.2f, blades %s, %s%n", CLEAN.getX() + nose.x, CLEAN.getZ() + nose.z, machine.blades(), turnout.frog);
                }
                x += CLEAN.getX() + nose.x;
                z += CLEAN.getZ() + nose.z;
            } else {
                if (step == 0)
                    System.out.println("DEMO frog: none at the turnout for the pictures");
                x += 0;
                z += 57.5;
            }
        }
        if (hover) {
            // Stays where it is put: otherwise it falls for the half second before the picture.
            mc.player.getAbilities().flying = true;
            mc.player.setDeltaMovement(Vec3.ZERO);
        }
        if (step == 0 && shots[shot].length > 5)
            fly(mc, x, Y + (double) shots[shot][5], z, (float) shots[shot][3], (float) shots[shot][4]);
        else if (step == 0)
            stand(mc, x, z, (float) shots[shot][3], (float) shots[shot][4]);
        if (step == 11)
            picture(mc, name);
    }

    /**
     * Puts what the player holds in one of the two boxes of the frequency of the antenna of the row, as a player does:
     * looks at the box, and clicks. It is Create that takes the click, and it asks where the player looks.
     */
    private static void slot(Minecraft mc, boolean first, int step) {
        Vec3 box = Vec3.atLowerCornerOf(SHOW_ANTENNA).add(new com.clau.catenary.radio.FrequencySlot(first).getLocalOffset(mc.level, SHOW_ANTENNA, mc.level.getBlockState(SHOW_ANTENNA)));
        Vec3 eye = new Vec3(SHOW_ANTENNA.getX() + 0.5, Y + mc.player.getEyeHeight(), SHOW_ANTENNA.getZ() - 2.5);
        if (step == 0) {
            Vec3 to = box.subtract(eye);
            fly(mc, eye.x, Y, eye.z, (float) Math.toDegrees(Math.atan2(-to.x, to.z)), (float) -Math.toDegrees(Math.atan2(to.y, Math.hypot(to.x, to.z))));
        }
        if (step != 8)
            return;
        if (mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit && hit.getBlockPos().equals(SHOW_ANTENNA)) {
            Vec3 at = hit.getLocation();
            said("frequency box %s: looks at %.3f %.3f %.3f of the antenna, %.3f from the box, and the click says %s".formatted(first ? "first" : "second",
                    at.x - SHOW_ANTENNA.getX(), at.y - SHOW_ANTENNA.getY(), at.z - SHOW_ANTENNA.getZ(), at.distanceTo(box),
                    mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, hit)));
        } else
            said("frequency box " + (first ? "first" : "second") + ": the player does not look at the antenna but at " + mc.hitResult);
    }

    /** Where the row of blocks to look at is, south of everything else. */
    private static final int SHOW = 22;
    /** And the row of pieces of track, south of it. */
    private static final int RAILS = 31;

    /** Every shape of the track of this mod, and a stretch of the one of Create joined to it to compare. */
    /**
     * For the pictures: the same climb and the same quarter turn laid twice, with the track of Create as it comes and
     * with ours. Create makes the slope and the curve the least size it allows, wherever the two clicks are; ours takes
     * all the room between them.
     */
    private static void gradients(ServerLevel level, ServerPlayer player) {
        Vec3 east = new Vec3(1, 0, 0), west = new Vec3(-1, 0, 0), north = new Vec3(0, 0, -1);
        for (int k = 0; k < 2; k++) {
            var line = new CurveLine(level, player);
            line.trackId = k == 0 ? "create:track" : CurveLine.RAILWAY;
            // Six blocks up in forty-eight: ours to the south, where the pictures are taken from, on grey stone; the one of Create on red brick.
            int z = k == 0 ? -76 : -70;
            Block under = k == 0 ? Blocks.BRICKS : Blocks.STONE_BRICKS;
            BlockPos low = new BlockPos(-24, Y, z), high = new BlockPos(24, Y + 6, z);
            for (int x = 24; x <= 30; x++) {
                bank(level, x, Y + 6, z, under);
                line.track(new BlockPos(x, Y + 6, z), 1, 0, 1, TrackShape.XO);
            }
            line.track(low.west(5), 1, 0, 6, TrackShape.XO);
            for (Vec3 at : line.curve(low, east, high, east, k == 1))
                bank(level, (int) Math.floor(at.x), (int) Math.floor(at.y + 0.3), z, under);
            // A quarter turn with forty blocks to each side of the corner.
            int off = k == 0 ? 0 : 4;
            BlockPos from = new BlockPos(-72, Y, -5 - off), to = new BlockPos(-116 + off, Y, -49);
            line.track(from, 1, 0, 5, TrackShape.XO);
            line.track(to.north(4), 0, 1, 5, TrackShape.ZO);
            line.curve(from, west, to, north, k == 1);
        }
    }

    /**
     * The same two S between parallel tracks five blocks apart, one short and one longer, laid with the track of Create
     * in the row to the north and with ours in the row to the south, each with all the room between its two ends.
     */
    private static void bends(ServerLevel level, ServerPlayer player) {
        Vec3 east = new Vec3(1, 0, 0);
        for (int k = 0; k < 2; k++) {
            var line = new CurveLine(level, player);
            line.trackId = k == 0 ? "create:track" : CurveLine.RAILWAY;
            int z = k == 0 ? 90 : 100;
            for (int[] one : new int[][]{{-8, 13}, {18, 17}}) {
                BlockPos from = new BlockPos(one[0], Y, z), to = from.offset(one[1], 0, 5);
                line.track(from.west(6), 1, 0, 7, TrackShape.XO);
                line.track(to, 1, 0, 7, TrackShape.XO);
                // The track of Create uses all the room when asked to; ours does by itself.
                line.curve(from, east, to, east, true);
            }
        }
    }

    /** A turnout with no wire over it and nothing beside it but its machine, to take its picture: the branch leaves to the north. */
    private static final BlockPos CLEAN_FORK = new BlockPos(-10, Y, 58), CLEAN = new BlockPos(-14, Y, 61);
    /** Which way to throw it, when a picture asks. */
    private static volatile String clean;

    /**
     * The same turnout once more, farther south, with a switch stand of Steam 'n' Rails in place of a point machine of
     * ours, if that mod is there. The stand goes by the last piece of the trunk, which is where that mod wants it.
     */
    private static final BlockPos STAND_FORK = new BlockPos(-10, Y, 116);
    private static volatile BlockPos standAt;
    /** Which way to throw it, when a picture asks: by the name that mod has for it. */
    private static volatile String stand;

    private static void standTurnout(ServerLevel level, ServerPlayer player) {
        if (net.minecraft.core.registries.BuiltInRegistries.BLOCK.getOptional(net.minecraft.resources.ResourceLocation.parse("railways:track_switch_andesite")).isEmpty())
            return;
        var line = new CurveLine(level, player);
        line.trackId = CurveLine.RAILWAY;
        Vec3 east = new Vec3(1, 0, 0);
        line.track(STAND_FORK.west(20), 1, 0, 56, TrackShape.XO);
        line.track(STAND_FORK.offset(24, 0, -5), 1, 0, 12, TrackShape.XO);
        line.curve(STAND_FORK, east, STAND_FORK.offset(24, 0, -5), east, true);
    }

    /** Once Create knows the track: the stand, by the piece that ends at the fork and aimed at it looking east. */
    private static void standAim(ServerLevel level) {
        var stands = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getOptional(net.minecraft.resources.ResourceLocation.parse("railways:track_switch_andesite"));
        if (stands.isEmpty())
            return;
        var at = com.simibubi.create.content.trains.graph.TrackGraphHelper.getGraphLocationAt(level, STAND_FORK.west(3), Direction.AxisDirection.NEGATIVE, new Vec3(1, 0, 0));
        var junction = at == null ? null : com.clau.catenary.interlocking.Junction.find(at.graph, at.edge, at.position);
        if (junction == null) {
            System.out.println("DEMO stand: no fork to put it by");
            return;
        }
        BlockPos last = BlockPos.containing(junction.position().x - 0.5, Y, STAND_FORK.getZ());
        BlockPos pos = last.south(2);
        level.setBlockAndUpdate(pos, stands.get().defaultBlockState());
        edit(level, pos, tag -> {
            tag.put("TargetTrack", NbtUtils.writeBlockPos(last.subtract(pos)));
            tag.putBoolean("TargetDirection", false);
        });
        standAt = pos;
        System.out.println("DEMO stand: at " + pos + ", for the fork at " + junction.position());
    }

    private static void cleanTurnout(ServerLevel level, ServerPlayer player) {
        var line = new CurveLine(level, player);
        line.trackId = CurveLine.RAILWAY;
        Vec3 east = new Vec3(1, 0, 0);
        line.track(new BlockPos(-30, Y, 58), 1, 0, 56, TrackShape.XO);
        line.track(new BlockPos(14, Y, 53), 1, 0, 12, TrackShape.XO);
        line.curve(CLEAN_FORK, east, new BlockPos(14, Y, 53), east, true);
        level.setBlockAndUpdate(CLEAN, PowerGridCatenary.POINT_MACHINE.get().defaultBlockState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, net.minecraft.core.Direction.WEST));
        // And two tracks that cross on the level: square, and at half a right angle.
        var ours = PowerGridCatenary.RAILWAY_TRACK.get().defaultBlockState();
        var shape = com.simibubi.create.content.trains.track.TrackBlock.SHAPE;
        for (int i = -6; i <= 6; i++) {
            if (i == 0)
                continue;
            level.setBlockAndUpdate(new BlockPos(30 + i, Y, 68), ours.setValue(shape, TrackShape.XO));
            level.setBlockAndUpdate(new BlockPos(30, Y, 68 + i), ours.setValue(shape, TrackShape.ZO));
            level.setBlockAndUpdate(new BlockPos(48 + i, Y, 68), ours.setValue(shape, TrackShape.XO));
            level.setBlockAndUpdate(new BlockPos(48 + i, Y, 68 + i), ours.setValue(shape, TrackShape.PD));
        }
        level.setBlockAndUpdate(new BlockPos(30, Y, 68), ours.setValue(shape, TrackShape.CR_O));
        level.setBlockAndUpdate(new BlockPos(48, Y, 68), ours.setValue(shape, TrackShape.CR_PDX));
    }

    /** Stone under a piece of track up in the air, down to the ground. */
    private static void bank(ServerLevel level, int x, int y, int z, Block of) {
        for (int dz = -1; dz <= 1; dz++)
            for (int below = y - 1; below >= Y; below--)
                if (level.getBlockState(new BlockPos(x, below, z + dz)).isAir())
                    level.setBlockAndUpdate(new BlockPos(x, below, z + dz), of.defaultBlockState());
    }

    private static void trackShow(ServerLevel level) {
        var ours = PowerGridCatenary.RAILWAY_TRACK.get().defaultBlockState();
        var theirs = AllBlocks.TRACK.get().defaultBlockState();
        var shape = com.simibubi.create.content.trains.track.TrackBlock.SHAPE;
        for (int x = -44; x <= -35; x++)
            level.setBlockAndUpdate(new BlockPos(x, Y, RAILS), (x < -40 ? theirs : ours).setValue(shape, TrackShape.XO));
        // The two diagonals, ours beside the one of Create.
        for (int i = 0; i < 4; i++) {
            level.setBlockAndUpdate(new BlockPos(-32 + i, Y, RAILS - 1 + i), (i < 2 ? theirs : ours).setValue(shape, TrackShape.PD));
            level.setBlockAndUpdate(new BlockPos(-25 - i, Y, RAILS - 1 + i), (i < 2 ? theirs : ours).setValue(shape, TrackShape.ND));
        }
        // A slope of ours up to a landing, and one of Create beside it.
        for (int side = 0; side < 2; side++) {
            var state = side == 0 ? ours : theirs;
            int x = -19 + side * 4;
            level.setBlockAndUpdate(new BlockPos(x, Y, RAILS - 2), state.setValue(shape, TrackShape.ZO));
            level.setBlockAndUpdate(new BlockPos(x, Y, RAILS - 1), state.setValue(shape, TrackShape.ZO));
            for (int i = 0; i < 3; i++) {
                for (int y = Y; y < Y + i; y++)
                    level.setBlockAndUpdate(new BlockPos(x, y, RAILS + i), Blocks.STONE.defaultBlockState());
                level.setBlockAndUpdate(new BlockPos(x, Y + i, RAILS + i), state.setValue(shape, TrackShape.AS));
            }
            for (int i = 3; i < 6; i++) {
                for (int y = Y; y < Y + 3; y++)
                    level.setBlockAndUpdate(new BlockPos(x, y, RAILS + i), Blocks.STONE.defaultBlockState());
                level.setBlockAndUpdate(new BlockPos(x, Y + 3, RAILS + i), state.setValue(shape, TrackShape.ZO));
            }
        }
        // Each crossing by itself, and the end at a portal.
        TrackShape[] crossings = {TrackShape.CR_O, TrackShape.CR_D, TrackShape.CR_PDX, TrackShape.CR_PDZ, TrackShape.CR_NDX, TrackShape.CR_NDZ, TrackShape.TS};
        for (int i = 0; i < crossings.length; i++)
            level.setBlockAndUpdate(new BlockPos(-9 + i * 4, Y, RAILS), ours.setValue(shape, crossings[i]));
        // Sleepers that look like other blocks: three pieces here, and all of the passing loop with its two curves.
        Block[] looks = {Blocks.OAK_PLANKS, Blocks.POLISHED_DEEPSLATE, Blocks.STRIPPED_SPRUCE_LOG};
        for (int i = 0; i < looks.length; i++)
            com.clau.catenary.track.Sleepers.paint(level, new BlockPos(-37 + i, Y, RAILS), looks[i].defaultBlockState());
        // Create ends a curve short of where it was asked to and fills in with straight track: so the row is longer than the loop.
        for (int x = -14; x <= 34; x++)
            if (level.getBlockState(new BlockPos(x, Y, -5)).is(ours.getBlock()))
                com.clau.catenary.track.Sleepers.paint(level, new BlockPos(x, Y, -5), Blocks.SPRUCE_PLANKS.defaultBlockState());
    }

    /** A row of the blocks of the mod, each one clear of the others, for the pictures. */
    private static void showroom(ServerLevel level) {
        var facing = HorizontalElectricBlock.HORIZONTAL_FACING;
        Direction north = Direction.NORTH;
        BlockPos supply = source(level, new BlockPos(-36, Y, SHOW + 5));
        // The antenna by the track on two girders, and the one of a train on the ground, side on.
        BlockPos antenna = SHOW_ANTENNA;
        for (int y = Y; y < antenna.getY(); y++)
            level.setBlockAndUpdate(antenna.atY(y), AllBlocks.METAL_GIRDER.get().defaultBlockState());
        level.setBlockAndUpdate(antenna, PowerGridCatenary.TRACK_ANTENNA.get().defaultBlockState().setValue(facing, north));
        level.setBlockAndUpdate(new BlockPos(-41, Y, SHOW), PowerGridCatenary.TRAIN_RADIO.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.EAST));
        // A signal with its lamp lit, on its girder.
        BlockPos signal = new BlockPos(-38, Y + 1, SHOW);
        for (int y = Y; y <= Y + 3; y++)
            level.setBlockAndUpdate(signal.south().atY(y), AllBlocks.METAL_GIRDER.get().defaultBlockState());
        level.setBlockAndUpdate(signal, PowerGridCatenary.LINE_SIGNAL.get().defaultBlockState().setValue(facing, north));
        power(level, supply, signal);
        // The concentrator, with the cable of that signal at one side and its own to the antenna, which has power.
        level.setBlockAndUpdate(SHOW_BOX, PowerGridCatenary.CONCENTRATOR.get().defaultBlockState().setValue(facing, north));
        power(level, supply, antenna);
        wire(level, signal, 4, SHOW_BOX, 5, PowerGridCatenary.CONTROL_CABLE.get());
        wire(level, SHOW_BOX, 0, antenna, 2, PowerGridCatenary.CONTROL_CABLE.get());
        // The two speed signs and the indicator of a switch.
        int x = -35;
        for (Block board : new Block[]{PowerGridCatenary.SPEED_SIGN.get(), PowerGridCatenary.DYNAMIC_SPEED_SIGN.get(), PowerGridCatenary.ROUTE_INDICATOR.get()}) {
            BlockPos at = new BlockPos(x, Y + 1, SHOW);
            for (int y = Y; y <= Y + 2; y++)
                level.setBlockAndUpdate(at.south().atY(y), AllBlocks.METAL_GIRDER.get().defaultBlockState());
            BlockState state = board.defaultBlockState();
            level.setBlockAndUpdate(at, state.hasProperty(facing) ? state.setValue(facing, north) : state);
            x += 2;
        }
        // The balises and the box that drives the one that can be switched.
        x = -30;
        for (Block balise : new Block[]{PowerGridCatenary.FIXED_BALISE.get(), PowerGridCatenary.SWITCHABLE_BALISE.get(), PowerGridCatenary.LEU.get()}) {
            BlockState state = balise.defaultBlockState();
            level.setBlockAndUpdate(new BlockPos(x, Y, SHOW), state.hasProperty(facing) ? state.setValue(facing, north) : state);
            x++;
        }
        // What goes on a train, on the ground, and the machine of a switch.
        level.setBlockAndUpdate(new BlockPos(-20, Y, SHOW), PowerGridCatenary.EVC.get().defaultBlockState());
        level.setBlockAndUpdate(new BlockPos(-19, Y, SHOW), PowerGridCatenary.DMI.get().defaultBlockState());
        level.setBlockAndUpdate(new BlockPos(-18, Y + 1, SHOW), Blocks.SMOOTH_STONE.defaultBlockState());
        level.setBlockAndUpdate(new BlockPos(-18, Y, SHOW), PowerGridCatenary.BALISE_ANTENNA.get().defaultBlockState());
        level.setBlockAndUpdate(new BlockPos(-16, Y, SHOW), PowerGridCatenary.POINT_MACHINE.get().defaultBlockState());
        // The two pantographs, on a block as on a roof: they rise by themselves.
        x = -26;
        for (Block pantograph : new Block[]{PowerGridCatenary.PANTOGRAPH.get(), PowerGridCatenary.DIAMOND_PANTOGRAPH.get()}) {
            level.setBlockAndUpdate(new BlockPos(x, Y, SHOW), Blocks.SMOOTH_STONE.defaultBlockState());
            level.setBlockAndUpdate(new BlockPos(x, Y + 1, SHOW), pantograph.defaultBlockState().setValue(facing, Direction.WEST)
                    .setValue(com.clau.catenary.pantograph.PantographBlock.COLOR, x == -26 ? net.minecraft.world.item.DyeColor.RED : net.minecraft.world.item.DyeColor.WHITE));
            x += 4;
        }
    }

    private static void fly(Minecraft mc, double x, double y, double z, float yaw, float pitch) {
        mc.player.connection.sendCommand("tp @s %s %s %s %s %s".formatted(x, y, z, yaw, pitch));
    }

    static void stand(Minecraft mc, double x, double z, float yaw, float pitch) {
        mc.player.connection.sendCommand("tp @s %s %d %s %s %s".formatted(x, Y, z, yaw, pitch));
    }

    /** Where each train was shown on the diagram, in each frame. */
    private static final java.util.Map<String, java.util.List<double[]>> NOSES = new java.util.LinkedHashMap<>();
    private static boolean sampling;

    @SubscribeEvent
    static void frame(net.neoforged.neoforge.client.event.RenderFrameEvent.Post event) {
        if (!sampling || !(Minecraft.getInstance().screen instanceof com.clau.catenary.client.PlanScreen plan))
            return;
        for (String name : new String[]{"Rojo", "Azul"}) {
            float[] front = plan.frontOf(name);
            if (front != null)
                NOSES.computeIfAbsent(name, n -> new java.util.ArrayList<>()).add(new double[]{System.nanoTime() / 1e6, front[0], front[1]});
        }
    }

    /** Where each train stood on the diagram, in order, and for how many frames: it is to stand in its section and step on to the next. */
    private static void glide() {
        NOSES.forEach((name, at) -> {
            StringBuilder stood = new StringBuilder();
            int steps = 0, frames = 0;
            for (int i = 0; i < at.size(); i++) {
                frames++;
                boolean last = i + 1 == at.size();
                if (last || Math.hypot(at.get(i + 1)[1] - at.get(i)[1], at.get(i + 1)[2] - at.get(i)[2]) > 1e-4) {
                    stood.append(String.format(" (%.2f, %.2f) for %d", at.get(i)[1], at.get(i)[2], frames));
                    frames = 0;
                    if (!last)
                        steps++;
                }
            }
            said("stood %s: %d frames, %d steps:%s".formatted(name, at.size(), steps, stood.length() > 600 ? stood.substring(0, 600) + " ..." : stood));
        });
        if (Minecraft.getInstance().screen instanceof com.clau.catenary.client.PlanScreen plan)
            said("cut at " + plan.portals());
    }

    private static int touched;

    /** Works the monitor as a player does, with his hand. It goes along with {@link #look}. */
    private static void touch(ServerLevel level) {
        if (t < 260)
            return;
        touched++;
        switch (touched) {
            case 55 -> said("monitor: " + MonitorDemo.text(level));
            case 100 -> said("touch S1 " + MonitorDemo.touch(level, "S1"));
            case 120 -> said("by hand " + MonitorDemo.touch(level, "Modo:"));
            case 190 -> said("monitor: " + MonitorDemo.text(level));
            case 210 -> said("way 2 " + MonitorDemo.touch(level, "2: "));
            case 295 -> said("monitor: " + MonitorDemo.text(level));
            case 310 -> said("cancel " + MonitorDemo.touch(level, "Anular"));
            case 325 -> said("all automatic " + MonitorDemo.touch(level, "Todo autom"));
            case 345 -> said("monitor: " + MonitorDemo.text(level));
            default -> {
            }
        }
    }

    private static void said(String what) {
        System.out.println("SIDING look " + looked + " t=" + t + ": " + what);
    }

    private static void picture(Minecraft mc, String name) {
        net.minecraft.client.Screenshot.grab(mc.gameDirectory, "plan-" + name + ".png", mc.getMainRenderTarget(), m -> {});
    }

    @SubscribeEvent
    static void server(ServerTickEvent.Post event) {
        if (!ON || !armed || event.getServer().getPlayerList().getPlayers().isEmpty())
            return;
        ServerLevel level = event.getServer().overworld();
        ServerPlayer player = event.getServer().getPlayerList().getPlayers().get(0);
        t++;
        if (t == 1)
            tracks(level, player);
        if (t == 30) {
            feed(level);
            lineside(level);
            if (BRIEF) {
                showroom(level);
                trackShow(level);
                gradients(level, player);
                cleanTurnout(level, player);
                standTurnout(level, player);
                bends(level, player);
            }
            if (TRACK) {
                trackShow(level);
                gradients(level, player);
                cleanTurnout(level, player);
                standTurnout(level, player);
                bends(level, player);
                playground(level);
            }
        }
        if (t == 40 && (BRIEF || TRACK))
            aim(level, CLEAN, CLEAN_FORK.getZ(), false);
        if (t == 60 && (BRIEF || TRACK))
            standAim(level);
        if (stand != null && t > 60) {
            String to = stand;
            stand = null;
            if (standAt != null && level.getBlockEntity(standAt) instanceof com.simibubi.create.foundation.blockEntity.SmartBlockEntity block)
                System.out.println("DEMO stand: thrown to " + to + ": " + InterlockingTests.otherThrow(block, to));
        }
        // Thrown over and back by itself, to see the blades move: it has no current to be worked with.
        if (TRACK && t > 200 && t % 200 == 0)
            clean = t / 200 % 2 == 0 ? "NORMAL" : "REVERSE";
        if (clean != null && t > 40) {
            String to = clean;
            clean = null;
            // Unless whoever is trying the track has taken the machine away.
            if (level.getBlockEntity(CLEAN) != null)
                edit(level, CLEAN, tag -> tag.putString("Position", to));
        }
        if (t == 40) {
            aim(level);
            // The frequency of the two antennas of the oval: the same two items in the two boxes of each.
            for (BlockPos antenna : new BlockPos[]{ANTENNA, FAR_ANTENNA})
                if (level.getBlockEntity(antenna) instanceof com.clau.catenary.radio.TrackAntennaBlockEntity radio)
                    radio.tune(new ItemStack(net.minecraft.world.item.Items.IRON_INGOT), new ItemStack(net.minecraft.world.item.Items.REDSTONE));
        }
        if (t == 200 && level.getBlockEntity(CABINET) instanceof com.clau.catenary.interlocking.CabinetBlockEntity cabinet
                && level.getBlockEntity(FAR_ANTENNA) instanceof com.clau.catenary.radio.TrackAntennaBlockEntity far)
            System.out.println("DEMO radio link: the far antenna talks to " + far.linked() + ", has a manager " + far.wired() + "; the manager has the far signal "
                    + cabinet.signals().contains(TOP.pos()) + ", " + cabinet.signals().size() + " signals and " + cabinet.antennas().size() + " antennas");
        if (t == 70) {
            orient(level);
        }
        if (t == 120 && CC)
            try {
                MonitorDemo.build(level, player, COMPUTER);
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        if (LOOK && CC)
            touch(level);
        if (hold != null && level.getBlockEntity(MACHINE) instanceof com.clau.catenary.interlocking.PointMachineBlockEntity machine)
            machine.command(hold);
        if (t == 60)
            link(level);
        if (PHOTO) {
            PhotoShoot.server(level, player, t);
            return;
        }
        if (t == 80) {
            build(level, new BlockPos(50, Y, 0), Blocks.RED_CONCRETE.defaultBlockState());
            build(level, new BlockPos(-42, Y, 0), Blocks.BLUE_CONCRETE.defaultBlockState());
        }
        if (t == 100) {
            red = SableTrainSpawner.assembleAt(level, new BlockPos(50, Y + 2, 0), new Vec3(1, 0, 0), null, "Rojo");
            blue = SableTrainSpawner.assembleAt(level, new BlockPos(-42, Y + 2, 0), new Vec3(1, 0, 0), null, "Azul");
            System.out.println("SIDING assembled " + red + " and " + blue);
        }
        if (t == 110) {
            equip(level, red);
            equip(level, blue);
            welcome(player);
        }
        if (t == 100 && level.getBlockEntity(CABINET) instanceof com.clau.catenary.interlocking.CabinetBlockEntity cabinet)
            System.out.println("SIDING the cabinet took " + cabinet.signals() + " and " + cabinet.machines());
        if (t > 110 && t % 40 == 0)
            for (SableTrain train : new SableTrain[]{red, blue}) {
                if (train == null)
                    continue;
                var evc = evc(level, train);
                Vec3 at = at(level, train);
                System.out.printf("SIDING t=%d %s at %s speed %.2f derailed %s | EVC %s speed %.1f permitted %s enforced %s braking %s shown %s%n", t, train == red ? "red" : "blue",
                        at == null ? "?" : String.format("%.1f %.1f", at.x, at.z), train.speed(), train.isDerailed(),
                        evc == null ? "-" : evc.mode(), evc == null ? 0 : evc.speed(), evc == null ? 0 : evc.permitted(), evc == null ? 0 : evc.enforced(),
                        evc != null && evc.braking(), evc == null ? "" : evc.shown());
            }
    }

    static Vec3 mid(int x, int z) {
        return new Vec3(x + 0.5, Y, z + 0.5);
    }

    /**
     * The track, and the catenary over it: masts on the outer side of the oval, except along the passing loop, where
     * the masts of the main line stand on the inner side, so as to leave room for the loop. The loop has its own wire,
     * hung from the masts of the main line at both ends, as over a real turnout.
     */
    private static void tracks(ServerLevel level, ServerPlayer player) {
        var line = new CurveLine(level, player);
        line.trackId = CurveLine.RAILWAY;
        if (PHOTO)
            line.aside = 3.3;
        Vec3 east = new Vec3(1, 0, 0), south = new Vec3(0, 0, 1);
        line.track(new BlockPos(-50, Y, 0), 1, 0, 111, TrackShape.XO);
        line.track(new BlockPos(75, Y, 15), 0, 1, 11, TrackShape.ZO);
        line.track(new BlockPos(-50, Y, 40), 1, 0, 111, TrackShape.XO);
        line.track(new BlockPos(-65, Y, 15), 0, 1, 11, TrackShape.ZO);
        line.track(new BlockPos(0, Y, -5), 1, 0, 21, TrackShape.XO);
        var eastIn = line.curve(new BlockPos(60, Y, 0), east, new BlockPos(75, Y, 15), south, true);
        var eastOut = line.curve(new BlockPos(75, Y, 25), south, new BlockPos(60, Y, 40), east.reverse(), true);
        var westIn = line.curve(new BlockPos(-50, Y, 40), east.reverse(), new BlockPos(-65, Y, 25), south.reverse(), true);
        var westOut = line.curve(new BlockPos(-65, Y, 15), south.reverse(), new BlockPos(-50, Y, 0), east, true);
        // The passing loop, with long and gentle S bends: out of the main line at x -24, back into it at x 44.
        var out = line.curve(FORK, east, new BlockPos(0, Y, -5), east, true);
        var back = line.curve(new BlockPos(20, Y, -5), east, new BlockPos(44, Y, 0), east, true);

        var before = line.hang(CurveLine.straight(mid(-50, 0), mid(-24, 0)), 13, false, HIGH, null);
        BlockPos junction = before.getLast();
        // Along the loop: on the inner side, where nothing else stands.
        var along = CurveLine.straight(mid(-24, 0), mid(44, 0));
        BlockPos last = junction;
        for (int x : new int[]{-20, -11, -1, 9, 18, 30, 40}) {
            BlockPos arm = line.arm(along, (x + 24) * 10, true, HIGH);
            line.wire(last, arm);
            last = arm;
        }
        var after = line.hang(CurveLine.straight(mid(44, 0), mid(60, 0)), 8, false, HIGH, last);
        var round = line.hang(eastIn, 8, false, HIGH, after.getLast());
        round = line.hang(CurveLine.straight(mid(75, 15), mid(75, 25)), 10, false, HIGH, round.getLast());
        round = line.hang(eastOut, 8, false, HIGH, round.getLast());
        top = line.hang(CurveLine.straight(mid(60, 40), mid(-50, 40)), 14, false, HIGH, round.getLast());
        round = line.hang(westIn, 8, false, HIGH, top.getLast());
        round = line.hang(CurveLine.straight(mid(-65, 25), mid(-65, 15)), 10, false, HIGH, round.getLast());
        round = line.hang(westOut, 8, false, HIGH, round.getLast());
        line.wire(round.getLast(), before.getFirst());

        var loop = new java.util.ArrayList<>(out);
        loop.addAll(CurveLine.straight(mid(0, -5), mid(20, -5)));
        loop.addAll(back);
        var loopArms = line.hang(loop, 9, false, HIGH, junction);
        line.wire(loopArms.getLast(), after.get(1));
        feeders = new BlockPos[]{before.getFirst(), top.get(top.size() / 2)};
        System.out.println("SIDING catenary: worst offset " + line.worstOffset);
    }

    private static java.util.List<BlockPos> top;
    private static BlockPos[] feeders;

    /** Two feeding points, each with its own source and a bond to the rails for the return. */
    private static void feed(ServerLevel level) {
        BlockPos[][] spots = {{new BlockPos(-44, Y, 8), new BlockPos(-44, Y, 2)}, {new BlockPos(0, Y, 33), new BlockPos(0, Y, 38)}};
        for (int i = 0; i < 2; i++) {
            BlockPos source = spots[i][0], bond = spots[i][1];
            level.setBlockAndUpdate(source, ModdedBlocks.CREATIVE_VOLTAGE_SOURCE.getDefaultState());
            ((CreativeSourceBlockEntity) level.getBlockEntity(source)).setValue(150);
            level.setBlockAndUpdate(bond, PowerGridCatenary.RAIL_BOND.get().defaultBlockState());
            wire(level, source, 0, feeders[i], 0, ModdedItems.WIRE.get());
            wire(level, source, 1, bond, 0, ModdedItems.WIRE.get());
        }
    }

    /** Another voltage on the catenary, at both feeding points. */
    static void volts(ServerLevel level, int volts) {
        for (BlockPos source : new BlockPos[]{new BlockPos(-44, Y, 8), new BlockPos(0, Y, 33)})
            if (level.getBlockEntity(source) instanceof CreativeSourceBlockEntity feeder)
                feeder.setValue(volts);
    }

    static void wire(ServerLevel level, BlockPos a, int ta, BlockPos b, int tb, Item item) {
        level.addFreshEntity(HangingWireEntity.create(level, new BlockWireEndpoint(a, ta), new BlockWireEndpoint(b, tb), new ItemStack(item, 48), null));
    }

    static BlockPos source(ServerLevel level, BlockPos at) {
        level.setBlockAndUpdate(at, ModdedBlocks.CREATIVE_VOLTAGE_SOURCE.get().defaultBlockState());
        ((CreativeSourceBlockEntity) level.getBlockEntity(at)).setValue(120);
        return at;
    }

    static void power(ServerLevel level, BlockPos source, BlockPos load) {
        wire(level, source, 0, load, 0, ModdedItems.WIRE.get());
        wire(level, source, 1, load, 1, ModdedItems.WIRE.get());
    }

    static void girder(ServerLevel level, BlockPos board, int side) {
        for (int y = Y; y <= board.getY() + 1; y++)
            level.setBlockAndUpdate(new BlockPos(board.getX() + side, y, board.getZ()), AllBlocks.METAL_GIRDER.get().defaultBlockState());
    }

    private static void lineside(ServerLevel level) {
        var facing = HorizontalElectricBlock.HORIZONTAL_FACING;
        Direction west = Direction.WEST, eastward = Direction.EAST;
        for (Signal signal : SIGNALS) {
            Direction looks = signal.east ? west : eastward;
            girder(level, signal.pos(), signal.east ? 1 : -1);
            level.setBlockAndUpdate(signal.pos(), PowerGridCatenary.LINE_SIGNAL.get().defaultBlockState().setValue(facing, looks));
            level.setBlockAndUpdate(signal.balise(), PowerGridCatenary.SWITCHABLE_BALISE.get().defaultBlockState().setValue(facing, looks));
            level.setBlockAndUpdate(signal.leu(), PowerGridCatenary.LEU.get().defaultBlockState().setValue(facing, looks));
            int out = signal.z > signal.trackZ ? 1 : -1;
            // Between the main line and the loop there is no room to the side: the supply goes before the signal.
            BlockPos supply = source(level, signal.trackZ == -5 ? new BlockPos(signal.x - 3, Y, signal.z)
                    : new BlockPos(signal.x + (signal.east ? -3 : 3), Y, signal.z + 3 * out));
            power(level, supply, signal.pos());
            power(level, supply, signal.leu());
            // What the signal shows goes to its LEU, and from it to the balise before it.
            wire(level, signal.pos(), 3, signal.leu(), 2, PowerGridCatenary.CONTROL_CABLE.get());
            wire(level, signal.leu(), 2, signal.balise(), 0, PowerGridCatenary.CONTROL_CABLE.get());
        }
        // And each signal hears the next one, to show caution before a signal at stop.
        for (Signal[] pair : new Signal[][]{{A, MAIN_IN}, {MAIN_IN, MAIN_OUT}, {LOOP_IN, LOOP_OUT}, {MAIN_OUT, TOP}, {LOOP_OUT, TOP}, {TOP, A}})
            wire(level, pair[1].pos(), 3, pair[0].pos(), 2, PowerGridCatenary.CONTROL_CABLE.get());

        level.setBlockAndUpdate(MACHINE, PowerGridCatenary.POINT_MACHINE.get().defaultBlockState().setValue(facing, west));
        girder(level, ROUTE, 1);
        level.setBlockAndUpdate(ROUTE, PowerGridCatenary.ROUTE_INDICATOR.get().defaultBlockState().setValue(facing, west));
        girder(level, DYNAMIC, 1);
        level.setBlockAndUpdate(DYNAMIC, PowerGridCatenary.DYNAMIC_SPEED_SIGN.get().defaultBlockState().setValue(facing, west));
        level.setBlockAndUpdate(DYNAMIC_BALISE, PowerGridCatenary.FIXED_BALISE.get().defaultBlockState().setValue(facing, west));
        for (BlockPos start : new BlockPos[]{START_BLUE, START_RED})
            level.setBlockAndUpdate(start, PowerGridCatenary.FIXED_BALISE.get().defaultBlockState().setValue(facing, west));
        level.setBlockAndUpdate(CABINET, PowerGridCatenary.CABINET.get().defaultBlockState().setValue(facing, Direction.SOUTH));
        // Two desks that make a long one: only the first of them has a supply.
        for (BlockPos desk : new BlockPos[]{DESK, DESK.east()})
            level.setBlockAndUpdate(desk, PowerGridCatenary.CONTROL_DESK.get().defaultBlockState().setValue(facing, Direction.SOUTH));
        BlockPos supply = source(level, new BlockPos(-32, Y, 8));
        for (BlockPos load : new BlockPos[]{MACHINE, ROUTE, DYNAMIC, CABINET, DESK})
            power(level, supply, load);
        // The signals of the section go to the manager, yellow terminal to yellow terminal, and the manager to the desk.
        for (Signal signal : new Signal[]{A, MAIN_OUT, LOOP_OUT})
            wire(level, signal.pos(), 4, CABINET, 2, PowerGridCatenary.CONTROL_CABLE.get());
        wire(level, DESK, 2, CABINET, 3, PowerGridCatenary.CONTROL_CABLE.get());
        // The radio antenna of the section, joined to the manager as a signal is: it hears the trains on this side of the oval only.
        for (int y = Y; y < ANTENNA.getY(); y++)
            level.setBlockAndUpdate(ANTENNA.atY(y), AllBlocks.METAL_GIRDER.get().defaultBlockState());
        level.setBlockAndUpdate(ANTENNA, PowerGridCatenary.TRACK_ANTENNA.get().defaultBlockState().setValue(facing, Direction.SOUTH));
        power(level, supply, ANTENNA);
        wire(level, ANTENNA, 2, CABINET, 2, PowerGridCatenary.CONTROL_CABLE.get());
        // The far signal, by radio: its cable ends in the concentrator, and the concentrator in an antenna with the frequency of this one.
        level.setBlockAndUpdate(FAR_BOX, PowerGridCatenary.CONCENTRATOR.get().defaultBlockState().setValue(facing, Direction.NORTH));
        for (int y = Y; y < FAR_ANTENNA.getY(); y++)
            level.setBlockAndUpdate(FAR_ANTENNA.atY(y), AllBlocks.METAL_GIRDER.get().defaultBlockState());
        level.setBlockAndUpdate(FAR_ANTENNA, PowerGridCatenary.TRACK_ANTENNA.get().defaultBlockState().setValue(facing, Direction.SOUTH));
        power(level, new BlockPos(TOP.x + 3, Y, TOP.z - 3), FAR_ANTENNA);
        wire(level, TOP.pos(), 4, FAR_BOX, 5, PowerGridCatenary.CONTROL_CABLE.get());
        wire(level, FAR_BOX, 0, FAR_ANTENNA, 2, PowerGridCatenary.CONTROL_CABLE.get());
        // For the pictures only: the antenna of a train, on the ground beside the one of the track.
        if (LOOK)
            level.setBlockAndUpdate(new BlockPos(ANTENNA.getX() - 2, Y, ANTENNA.getZ() + 2), PowerGridCatenary.TRAIN_RADIO.get().defaultBlockState().setValue(facing, Direction.EAST));
    }

    static void edit(ServerLevel level, BlockPos pos, Consumer<CompoundTag> change) {
        BlockEntity be = level.getBlockEntity(pos);
        var tag = be.saveWithoutMetadata(level.registryAccess());
        change.accept(tag);
        be.loadWithComponents(tag, level.registryAccess());
        ((com.simibubi.create.foundation.blockEntity.SmartBlockEntity) be).notifyUpdate();
    }

    /** Points a block at the track beside it, as its item does, for the trains that go east or west. */
    static void aim(ServerLevel level, BlockPos pos, int trackZ, boolean east) {
        edit(level, pos, tag -> {
            tag.put("TargetTrack", NbtUtils.writeBlockPos(new BlockPos(pos.getX(), Y, trackZ).subtract(pos)));
            tag.putBoolean("TargetDirection", !east);
        });
    }

    private static void aim(ServerLevel level) {
        for (Signal signal : SIGNALS) {
            aim(level, signal.pos(), signal.trackZ, signal.east);
            aim(level, signal.balise(), signal.trackZ, signal.east);
        }
        aim(level, MACHINE, 0, false);
        aim(level, DYNAMIC_BALISE, 0, true);
        for (BlockPos start : new BlockPos[]{START_BLUE, START_RED}) {
            aim(level, start, 0, true);
            edit(level, start, tag -> tag.putString("Message", "ETCS_START"));
        }
        // The dynamic sign: 40 km/h straight on, 20 into the loop.
        edit(level, DYNAMIC, tag -> {
            tag.putInt("High", 7);
            tag.putInt("Low", 3);
        });
    }

    /** Whether a balise looks against the trains it is for, by the way it says it looks. */
    static boolean lookingWrong(ServerLevel level, BlockPos pos, boolean east) {
        if (!(level.getBlockEntity(pos) instanceof com.clau.catenary.balise.BaliseBlockEntity balise) || balise.facing() == null) {
            System.out.println("SIDING cannot orient " + pos);
            return false;
        }
        return balise.facing().x > 0 != east;
    }

    static void turn(ServerLevel level, BlockPos pos) {
        edit(level, pos, tag -> tag.putBoolean("TargetDirection", !tag.getBoolean("TargetDirection")));
        System.out.println("SIDING turned " + pos + " round");
    }

    private static void orient(ServerLevel level) {
        for (Signal signal : SIGNALS)
            if (lookingWrong(level, signal.balise(), signal.east)) {
                turn(level, signal.balise());
                turn(level, signal.pos());
            }
        for (BlockPos pos : new BlockPos[]{DYNAMIC_BALISE, START_BLUE, START_RED})
            if (lookingWrong(level, pos, true))
                turn(level, pos);
    }

    private static void link(ServerLevel level) {
        BlockEntity machine = level.getBlockEntity(MACHINE);
        ((Linkable) level.getBlockEntity(ROUTE)).link(MACHINE, machine);
        ((Linkable) level.getBlockEntity(DYNAMIC)).link(MACHINE, machine);
        ((Linkable) level.getBlockEntity(DYNAMIC_BALISE)).link(DYNAMIC, level.getBlockEntity(DYNAMIC));
    }

    /**
     * A train of Loconautics with a pantograph, as in the other demos, with the equipment of ETCS: the antenna under it,
     * the EVC on the floor with a handbrake beside it, and a seat with the screen before it.
     */
    static void build(ServerLevel level, BlockPos centre, BlockState paint) {
        int cx = centre.getX(), z0 = centre.getZ(), dir = 1;
        Direction ahead = Direction.EAST;
        for (int dx = -4; dx <= 4; dx++)
            for (int dz = -1; dz <= 1; dz++)
                level.setBlockAndUpdate(new BlockPos(cx + dx, Y + 2, z0 + dz), Blocks.IRON_BLOCK.defaultBlockState());
        BlockState bogey = AllBlocks.SMALL_BOGEY.getDefaultState().setValue(BlockStateProperties.HORIZONTAL_AXIS, Direction.Axis.X);
        level.setBlockAndUpdate(new BlockPos(cx - 3 * dir, Y + 1, z0), bogey);
        level.setBlockAndUpdate(new BlockPos(cx + 3 * dir, Y + 1, z0), bogey);
        level.setBlockAndUpdate(new BlockPos(cx - 2 * dir, Y + 1, z0), LoconauticsRegistries.BEARING_AXLE.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, ahead));
        BlockPos motor = new BlockPos(cx - dir, Y + 1, z0), contact = new BlockPos(cx + dir, Y + 1, z0);
        level.setBlockAndUpdate(motor, ModdedBlocks.ELECTRIC_MOTOR.getDefaultState().setValue(BlockStateProperties.FACING, ahead.getOpposite()));
        level.setBlockAndUpdate(contact, PowerGridCatenary.RAIL_CONTACT.get().defaultBlockState());
        BlockPos pantograph = new BlockPos(cx, Y + 3, z0);
        level.setBlockAndUpdate(pantograph, PowerGridCatenary.PANTOGRAPH.get().defaultBlockState().setValue(HorizontalElectricBlock.HORIZONTAL_FACING, ahead));
        TrainDemo.wire(level, pantograph, 0, motor, 0, ModdedItems.WIRE.get(), 2);
        TrainDemo.wire(level, motor, 1, contact, 0, ModdedItems.WIRE.get(), 2);
        level.setBlockAndUpdate(new BlockPos(cx + 2 * dir, Y + 1, z0), PowerGridCatenary.BALISE_ANTENNA.get().defaultBlockState()
                .setValue(HorizontalDirectionalBlock.FACING, ahead));
        level.setBlockAndUpdate(new BlockPos(cx - 3 * dir, Y + 3, z0), PowerGridCatenary.EVC.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, ahead));
        level.setBlockAndUpdate(new BlockPos(cx - 2 * dir, Y + 3, z0), LoconauticsRegistries.HANDBRAKE.get().defaultBlockState());
        level.setBlockAndUpdate(new BlockPos(cx - dir, Y + 3, z0), PowerGridCatenary.TRAIN_RADIO.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, ahead));
        level.setBlockAndUpdate(new BlockPos(cx + 2 * dir, Y + 3, z0), AllBlocks.SEATS.get(DyeColor.BLACK).getDefaultState());
        level.setBlockAndUpdate(new BlockPos(cx + 3 * dir, Y + 3, z0), PowerGridCatenary.DMI.get().defaultBlockState()
                .setValue(HorizontalDirectionalBlock.FACING, ahead.getOpposite()));
        for (int dx = -4; dx <= 4; dx++)
            for (int dz = -1; dz <= 1; dz += 2)
                level.setBlockAndUpdate(new BlockPos(cx + dx, Y + 3, z0 + dz), paint);
    }

    static dev.ryanhcode.sable.sublevel.SubLevel body(ServerLevel level, SableTrain train) {
        return train == null ? null : SubLevelContainer.getContainer(level).getSubLevel(train.car().subLevelId());
    }

    static EvcBlockEntity evc(ServerLevel level, SableTrain train) {
        var body = body(level, train);
        return body == null ? null : SubLevelBlocks.find(body, EvcBlockEntity.class);
    }

    static Vec3 at(ServerLevel level, SableTrain train) {
        var body = body(level, train);
        if (body == null)
            return null;
        var p = body.logicalPose().position();
        return new Vec3(p.x(), p.y(), p.z());
    }

    /** Joins the antenna and the screen of a train to its EVC, where they are now, as a player does with the linker. */
    static void equip(ServerLevel level, SableTrain train) {
        var body = body(level, train);
        if (body == null) {
            System.out.println("SIDING no body for " + train);
            return;
        }
        var evc = SubLevelBlocks.find(body, EvcBlockEntity.class);
        var antenna = SubLevelBlocks.find(body, AntennaBlockEntity.class);
        var dmi = SubLevelBlocks.find(body, DmiBlockEntity.class);
        System.out.println("SIDING equipment " + evc + " " + antenna + " " + dmi);
        if (evc == null)
            return;
        if (antenna != null)
            System.out.println("SIDING antenna linked " + antenna.link(evc.getBlockPos(), evc));
        if (dmi != null)
            System.out.println("SIDING screen linked " + dmi.link(evc.getBlockPos(), evc));
        var radio = SubLevelBlocks.find(body, com.clau.catenary.onboard.RadioBlockEntity.class);
        if (radio != null)
            System.out.println("SIDING radio linked " + radio.link(evc.getBlockPos(), evc));
    }

    /** For the one who comes to lay track: a slope of blocks beside the turnout, a loose piece to start from and a wall to climb to. */
    private static void playground(ServerLevel level) {
        var ours = PowerGridCatenary.RAILWAY_TRACK.get().defaultBlockState();
        var shape = com.simibubi.create.content.trains.track.TrackBlock.SHAPE;
        int x = -22, z = 64;
        level.setBlockAndUpdate(new BlockPos(x, Y, z), ours.setValue(shape, TrackShape.ZO));
        level.setBlockAndUpdate(new BlockPos(x, Y, z + 1), ours.setValue(shape, TrackShape.ZO));
        for (int i = 0; i < 3; i++) {
            for (int y = Y; y < Y + i; y++)
                level.setBlockAndUpdate(new BlockPos(x, y, z + 2 + i), Blocks.STONE_BRICKS.defaultBlockState());
            level.setBlockAndUpdate(new BlockPos(x, Y + i, z + 2 + i), ours.setValue(shape, TrackShape.AS));
        }
        for (int i = 3; i < 6; i++) {
            for (int y = Y; y < Y + 3; y++)
                level.setBlockAndUpdate(new BlockPos(x, y, z + 2 + i), Blocks.STONE_BRICKS.defaultBlockState());
            level.setBlockAndUpdate(new BlockPos(x, Y + 3, z + 2 + i), ours.setValue(shape, TrackShape.ZO));
        }
        for (int i = -4; i <= 0; i++)
            level.setBlockAndUpdate(new BlockPos(i, Y, 78), ours.setValue(shape, TrackShape.XO));
        for (int i = 50; i <= 54; i++)
            for (int y = Y; y < Y + 6; y++)
                level.setBlockAndUpdate(new BlockPos(i, y, 78), Blocks.STONE_BRICKS.defaultBlockState());
    }

    private static void welcomeTrack(ServerPlayer player) {
        var bag = player.getInventory();
        bag.clearContent();
        bag.setItem(0, new ItemStack(PowerGridCatenary.RAILWAY_TRACK.get(), 64));
        bag.setItem(1, new ItemStack(AllBlocks.TRACK.get(), 64));
        bag.setItem(2, AllItems.WRENCH.asStack());
        bag.setItem(3, new ItemStack(Blocks.SPRUCE_PLANKS, 64));
        bag.setItem(4, new ItemStack(net.minecraft.world.item.Items.IRON_AXE));
        bag.setItem(5, new ItemStack(Blocks.STONE_BRICKS, 64));
        bag.setItem(6, new ItemStack(PowerGridCatenary.COVERAGE_METER.get()));
        bag.setItem(7, new ItemStack(PowerGridCatenary.CONCENTRATOR.get(), 16));
        bag.setItem(8, new ItemStack(PowerGridCatenary.CONTROL_CABLE.get(), 64));
        bag.selected = 0;
        player.setItemSlot(EquipmentSlot.HEAD, AllItems.GOGGLES.asStack());
        player.teleportTo(player.serverLevel(), 3.5, Y, 62.5, 150, 20);
        for (String text : new String[]{
                "Delante tienes un desvío de vía ferroviaria: agujas, corazón con sus patas de liebre, contracarriles y traviesas largas. Las agujas cambian solas cada 10 segundos para que las veas moverse.",
                "Al este, en x 30 y x 48, hay dos cruces a nivel con sus huecos de pestaña: uno recto y otro a 45°. Al oeste, en x -22, una rampa de bloques con la entrada y la salida curvas.",
                "Llevas vía ferroviaria en la mano. Detrás de ti, en z 78, hay un tramo suelto: clic derecho en su extremo y luego en el suelo, lejos y girando hacia donde quieras. La curva ocupa todo el hueco entre los dos clics, hasta 128 bloques.",
                "Para una cuesta, haz el segundo clic encima del muro de piedra que hay al este de ese tramo (x 50): sube 6 bloques repartidos en los 50 de largo.",
                "Con la tecla de correr (Ctrl) pulsada sale la curva o la cuesta corta de Create. En la casilla de al lado llevas vía de Create para comparar: con ella es al revés.",
                "Con los tablones vistes las traviesas (clic derecho en la vía) y con el hacha las devuelves. Los dos trenes siguen en el óvalo, al norte; más allá (z -70) están las cuestas comparadas de las fotos.",
                "Al sur, en z 90 y z 100, la misma curva en S dos veces: arriba con vía de Create y abajo con la ferroviaria, que la traza más redonda con los mismos extremos.",
                "Más al sur, en z 116, el mismo desvío con una palanca de Steam 'n' Rails en vez de nuestro motor: clic derecho en la palanca y las agujas la siguen.",
                "En la casilla 7 llevas el medidor de cobertura: con él en la mano dice si la radio llega a donde estás y desde qué antena. La antena de vía está junto al óvalo, al norte, y ahora alcanza 128 bloques.",
                "Las animaciones: abre el inventario (E), busca la pestaña del mod, pon el ratón sobre una pieza y mantén la W. También sobre la vía que llevas en la mano.",
                "Nuevo, el enlace por radio: delante, en x 10 z 38, la señal D del óvalo no tiene cable hasta el gestor. Va a un concentrador de señales, y este a una antena de vía que lleva en sus dos casillas un lingote de hierro y redstone, como la antena del gestor.",
                "Por eso el gestor la tiene en su plano. Vacía una casilla (clic en ella con la mano vacía) y a los cinco segundos la pierde; vuelve a poner el objeto y la recupera. En las casillas 8 y 9 llevas concentradores y cable de control."})
            player.sendSystemMessage(Component.literal(text).withStyle(ChatFormatting.GOLD));
    }

    private static void welcome(ServerPlayer player) {
        if (TRACK) {
            welcomeTrack(player);
            return;
        }
        var bag = player.getInventory();
        bag.clearContent();
        bag.setItem(1, AllItems.WRENCH.asStack());
        bag.setItem(2, new ItemStack(PowerGridCatenary.LINKER.get()));
        bag.setItem(3, new ItemStack(ModdedItems.WIRE_CUTTER.get()));
        bag.setItem(4, new ItemStack(PowerGridCatenary.COVERAGE_METER.get()));
        bag.selected = 0;
        player.setItemSlot(EquipmentSlot.HEAD, AllItems.GOGGLES.asStack());
        player.teleportTo(player.serverLevel(), -27.5, Y, 10.2, 180, 25);
        for (String text : new String[]{
                "Delante tienes el puesto de mando (la mesa con pantalla). Haz clic en él: es el plano de esta vía, con sus trenes.",
                "Ahora todo va en automático. Para llevarlo tú: clic en S1, luego en el botón Modo para pasarla a mano, y clic en el 1 o en el 2 para elegir a qué vía va el siguiente tren.",
                "La caja gris de al lado es el gestor de señales, con sus tres señales unidas por cable. El mástil con un panel blanco a cada lado es la antena de vía: oye a los trenes a 128 bloques. En la casilla 5 llevas el medidor de cobertura: en la mano dice si la radio llega a donde estás, y mirando a la antena, cómo está.",
                "En el plano solo sale el nombre de cada tren. Haz clic en uno: abajo verás su horario y, mientras la antena lo oiga, su velocidad. Al otro lado del óvalo se queda sin radio.",
                "En cada tren, la caja del EVC tiene ahora dos interruptores (mantén clic derecho): protección de señales y control de velocidad. Sin el de velocidad el tren no frena por límite y el plano deja de ver su velocidad.",
                "A la derecha, el mismo plano en monitores de CC:Tweaked: en el ordenador solo se ha escrito «mando». También se toca con la mano."})
            player.sendSystemMessage(Component.literal(text).withStyle(ChatFormatting.GOLD));
    }
}
