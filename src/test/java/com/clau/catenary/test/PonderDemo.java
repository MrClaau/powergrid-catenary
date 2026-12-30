package com.clau.catenary.test;

import com.clau.catenary.PowerGridCatenary;
import net.createmod.ponder.foundation.PonderIndex;
import net.createmod.ponder.foundation.PonderScene;
import net.createmod.ponder.foundation.ui.PonderUI;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.renderer.block.model.ItemTransform;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.nio.file.Files;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;

/**
 * Started with -Pdemo=mano: pictures of items as they are held, and of every ponder scene of the mod from start to
 * end, and out. With -Pdemo=ponder, the scenes only; -Dcatenary.scenes=a,b picks the items whose scenes are shown.
 */
@EventBusSubscriber(modid = PowerGridCatenary.ID, value = Dist.CLIENT)
public class PonderDemo {
    private record Step(int after, Runnable action) {
    }

    /** A pose to try for the track in the hand: turns, shift in sixteenths and size. */
    private record Pose(String name, float rx, float ry, float rz, float tx, float ty, float tz, float size) {
    }

    /** Poses to try on top of the one of the model: none now that it is chosen. */
    private static final Pose[] FIRST = {};
    /** The same for the track as others see it in the hand: lying like a block, or on edge like the flat items. */
    private static final Pose[] THIRD = {
            new Pose("de-canto", 70, 0, 0, 0, 2.5f, 1, .2f),
            new Pose("de-canto-grande", 80, 0, 0, 0, 3, 1, .28f),
            new Pose("inclinada", 60, 30, 0, 0, 2.5f, .5f, .24f),
    };
    private static final String[] HELD = {"railway_track", "coverage_meter", "point_machine", "line_signal"};

    private static final ArrayDeque<Step> QUEUE = new ArrayDeque<>();
    private static final Set<ResourceLocation> SHOT = new HashSet<>();
    private static List<String> chosen = List.of();
    private static int ticks = -1, pause;
    private static PonderUI ui;

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        // "mano", "ponder", or either followed by the scenes to look at: ponder.balises.radio
        String[] demo = System.getProperty("catenary.demo", "").split("\\.");
        if (!"mano".equals(demo[0]) && !"ponder".equals(demo[0]))
            return;
        if (ticks < 0 && mc.screen instanceof TitleScreen && mc.getOverlay() == null) {
            ticks = 0;
            chosen = List.of(demo).subList(1, demo.length);
            mc.options.pauseOnLostFocus = false;
            GameRules rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("demo" + System.currentTimeMillis(),
                    new LevelSettings("demo", GameType.CREATIVE, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(1, false, false),
                    reg -> reg.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.level == null)
            return;
        if (ticks++ == 0)
            plan(mc, "mano".equals(demo[0]));
        if (pause-- > 0 || QUEUE.isEmpty())
            return;
        Step step = QUEUE.poll();
        try {
            step.action.run();
        } catch (RuntimeException e) {
            System.out.println("PONDERDEMO failed: " + e);
            e.printStackTrace();
        }
        pause = QUEUE.isEmpty() ? 0 : QUEUE.peek().after;
    }

    private static void then(int after, Runnable action) {
        QUEUE.add(new Step(after, action));
    }

    private static void shot(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, "plan-" + name + ".png", mc.getMainRenderTarget(), m -> {});
    }

    private static void plan(Minecraft mc, boolean hands) {
        var c = mc.player.connection;
        then(20, () -> c.sendCommand("gamerule sendCommandFeedback false"));
        then(20, () -> {
            c.sendCommand("time set 6000");
            c.sendCommand("tp @s 0.5 -60 0.5 0 8");
            for (int i = 0; i < HELD.length; i++)
                c.sendCommand("item replace entity @s hotbar." + i + " with powergrid_catenary:" + HELD[i] + (i == 0 ? " 16" : ""));
            c.sendCommand("summon minecraft:item_frame 2 -59 3 {Facing:2b,Item:{id:\"powergrid_catenary:railway_track\",count:1}}");
            c.sendCommand("setblock 2 -59 4 minecraft:smooth_stone");
            c.sendCommand("summon minecraft:item -1.5 -59.5 3.5 {Item:{id:\"powergrid_catenary:railway_track\",count:1},PickupDelay:32767,Age:-32768}");
            mc.options.hideGui = false;
        });
        then(30, () -> mc.gui.getChat().clearMessages(true));
        if (hands)
            hands(mc);
        List<ResourceLocation> items = new ArrayList<>();
        for (var entry : PonderIndex.getSceneAccess().getRegisteredEntries())
            if (entry.getKey().getNamespace().equals(PowerGridCatenary.ID) && !items.contains(entry.getKey()))
                items.add(entry.getKey());
        for (ResourceLocation item : items)
            then(5, () -> open(mc, item));
        // Last: asking for the words registers every scene once more.
        then(10, PonderDemo::words);
        then(10, () -> {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.stop();
        });
    }

    /** The track in the hand, from the eyes and from outside, then the other items as they are. */
    private static void hands(Minecraft mc) {
        ItemStack track = new ItemStack(PowerGridCatenary.RAILWAY_TRACK);
        then(5, () -> {
            mc.player.getInventory().selected = 0;
            mc.options.setCameraType(CameraType.FIRST_PERSON);
        });
        then(12, () -> shot(mc, "mano-via"));
        for (Pose pose : FIRST) {
            then(1, () -> {
                var all = mc.getItemRenderer().getModel(track, mc.level, mc.player, 0).getTransforms();
                set(all.firstPersonRightHand, pose);
                set(all.firstPersonLeftHand, pose);
            });
            then(5, () -> shot(mc, "mano-via-" + pose.name));
        }
        then(1, () -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        then(8, () -> shot(mc, "mano-via-tercera-detras"));
        then(1, () -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        then(8, () -> shot(mc, "mano-via-tercera-delante"));
        then(1, () -> mc.player.connection.sendCommand("tp @s 0.5 -60 0.5 60 8"));
        then(8, () -> shot(mc, "mano-via-tercera-de-lado"));
        for (Pose pose : THIRD) {
            then(1, () -> {
                var all = mc.getItemRenderer().getModel(track, mc.level, mc.player, 0).getTransforms();
                set(all.thirdPersonRightHand, pose);
                set(all.thirdPersonLeftHand, pose);
            });
            then(6, () -> shot(mc, "mano-via-tercera-" + pose.name + "-de-lado"));
            then(1, () -> mc.player.connection.sendCommand("tp @s 0.5 -60 0.5 0 8"));
            then(8, () -> shot(mc, "mano-via-tercera-" + pose.name + "-delante"));
            then(1, () -> mc.player.connection.sendCommand("tp @s 0.5 -60 0.5 60 8"));
        }
        then(1, () -> {
            mc.player.connection.sendCommand("tp @s 0.5 -60 0.5 0 8");
            mc.options.setCameraType(CameraType.FIRST_PERSON);
        });
        for (int i = 1; i < HELD.length; i++) {
            int slot = i;
            then(2, () -> mc.player.getInventory().selected = slot);
            then(16, () -> shot(mc, "mano-" + HELD[slot]));
        }
    }

    private static void set(ItemTransform transform, Pose pose) {
        transform.rotation.set(pose.rx, pose.ry, pose.rz);
        transform.translation.set(pose.tx / 16, pose.ty / 16, pose.tz / 16);
        transform.scale.set(pose.size, pose.size, pose.size);
    }

    /** The words of every scene as the code has them, to check them against the language files. */
    private static void words() {
        var words = new TreeMap<String, String>();
        PonderIndex.getLangAccess().provideLang(PowerGridCatenary.ID, words::put);
        var json = new com.google.gson.JsonObject();
        words.forEach(json::addProperty);
        try {
            Files.writeString(Minecraft.getInstance().gameDirectory.toPath().resolve("ponder_lang.json"),
                    new com.google.gson.GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(json));
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
        System.out.println("PONDERDEMO words: " + words.size());
    }

    /** Opens the scenes of an item and looks at the first one; that one asks for the next. */
    private static void open(Minecraft mc, ResourceLocation item) {
        ui = PonderUI.of(new ItemStack(BuiltInRegistries.ITEM.get(item)));
        mc.setScreen(ui);
        scene(mc, item.getPath(), 0);
    }

    /** Pictures of the scene that is open, unless another item already showed it, and then on to the next of the item. */
    private static void scene(Minecraft mc, String item, int index) {
        List<Step> steps = new ArrayList<>();
        steps.add(new Step(8, () -> {
            PonderScene scene = ui.getActiveScene();
            ResourceLocation id = scene.getId();
            List<Step> shots = new ArrayList<>();
            boolean ours = id.getNamespace().equals(PowerGridCatenary.ID) && (chosen.isEmpty() || chosen.contains(id.getPath()));
            if (ours && SHOT.add(id)) {
                int total = scene.getTotalTime();
                System.out.println("PONDERDEMO scene '" + id + "' (" + item + " " + index + "): " + total + " ticks, " + scene.getKeyframeCount() + " keyframes");
                int count = Math.max(2, Math.min(24, total / 45));
                for (int i = 0; i < count; i++) {
                    int time = Math.max(1, total * (i + 1) / count - 14);
                    int number = i;
                    shots.add(new Step(2, () -> ui.seekToTime(time)));
                    shots.add(new Step(10, () -> shot(mc, String.format("ponder-%s-%02d", id.getPath(), number))));
                }
            } else if (ours)
                System.out.println("PONDERDEMO scene '" + id + "' also for " + item);
            shots.add(new Step(2, () -> {
                boolean more;
                try {
                    var scroll = PonderUI.class.getDeclaredMethod("scroll", boolean.class);
                    scroll.setAccessible(true);
                    more = (boolean) scroll.invoke(ui, true);
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
                if (more)
                    scene(mc, item, index + 1);
                else
                    mc.setScreen(null);
            }));
            for (int i = shots.size() - 1; i >= 0; i--)
                QUEUE.addFirst(shots.get(i));
        }));
        for (int i = steps.size() - 1; i >= 0; i--)
            QUEUE.addFirst(steps.get(i));
    }
}
