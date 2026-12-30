package com.clau.catenary.client.ponder;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.client.HiddenRails;
import com.clau.catenary.client.TrackLooks;
import com.clau.catenary.interlocking.PointMachineBlockEntity;
import com.clau.catenary.signal.Aspect;
import com.clau.catenary.signal.LineSignalBlock;
import com.clau.catenary.signal.LineSignalHeadBlock;
import com.clau.catenary.thirdrail.RailLayout;
import com.clau.catenary.thirdrail.ThirdRailEntity;
import com.simibubi.create.foundation.blockEntity.SyncedBlockEntity;
import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.createmod.ponder.api.element.ElementLink;
import net.createmod.ponder.api.element.WorldSectionElement;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.foundation.PonderScene;
import net.createmod.ponder.foundation.element.ElementLinkImpl;
import net.createmod.ponder.foundation.ui.PonderUI;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.patryk3211.powergrid.collections.ModdedItems;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;
import org.patryk3211.powergrid.electricity.wire.HangingWireEntity;
import org.patryk3211.powergrid.ponder.base.CreateWireInstruction;
import org.patryk3211.powergrid.ponder.base.WireElement;

import java.io.IOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;

/**
 * What the scenes share: wires between terminals, and the blocks of this mod shown as their server would leave them.
 * A scene has no server, so what a block only learns from one is told to it here.
 */
@EventBusSubscriber(modid = PowerGridCatenary.ID, value = Dist.CLIENT)
final class Kit {
    /** What a point machine tells its clients about the turnout of the scenarios: written by tools/ponder/sets.py. */
    private static final ResourceLocation TOLD = ResourceLocation.fromNamespaceAndPath(PowerGridCatenary.ID, "ponder/point_machine_told.nbt");
    private static CompoundTag told;
    /**
     * The rails that are hidden under blades, and the looks of the sleepers, are kept by place and not by world: what a
     * scene put there is written down here, and taken back when the scene starts again or is left.
     */
    private static final Set<BlockPos> MACHINES = new HashSet<>();
    private static final Map<BlockPos, Optional<BlockState>> SLEEPERS = new HashMap<>();

    private Kit() {
    }

    /** How long words stay: longer the more there is to read. */
    static int time(String words) {
        return Mth.clamp(40 + words.length() * 6 / 10, 60, 115);
    }

    /** Words beside a place, and the wait until they are read. */
    static void say(SceneBuilder scene, Vec3 at, String words) {
        scene.overlay().showText(time(words)).text(words).pointAt(at).placeNearTarget();
        scene.idle(time(words) + 8);
    }

    /** The same where a new part of the scene begins: the reader can jump to it. */
    static void chapter(SceneBuilder scene, Vec3 at, String words) {
        scene.overlay().showText(time(words)).text(words).pointAt(at).placeNearTarget().attachKeyFrame();
        scene.idle(time(words) + 8);
    }

    /** Words of warning, in red. */
    static void warn(SceneBuilder scene, Vec3 at, String words) {
        scene.overlay().showText(time(words)).text(words).colored(PonderPalette.RED).pointAt(at).placeNearTarget().attachKeyFrame();
        scene.idle(time(words) + 8);
    }

    /** A right click with an item in the hand. */
    static void click(SceneBuilder scene, Vec3 at, Pointing from, ItemLike item, int ticks) {
        scene.overlay().showControls(at, from, ticks).rightClick().withItem(new ItemStack(item));
    }

    /** The pieces of a straight track along x come down one after the other, from the far end. */
    static void lay(SceneBuilder scene, SceneBuildingUtil util, int from, int to, int z) {
        for (int x = to; x >= from; x--) {
            scene.world().showSection(util.select().position(x, 1, z), Direction.DOWN);
            scene.idle(1);
        }
    }

    /** A wagon of the scenario moves along its track, with its wheels turning. */
    static void run(CreateSceneBuilder scene, ElementLink<WorldSectionElement> train, double blocks, int ticks, BlockPos... bogeys) {
        scene.world().moveSection(train, new Vec3(blocks, 0, 0), ticks);
        for (BlockPos bogey : bogeys)
            scene.world().animateBogey(bogey, (float) -blocks, ticks);
    }

    /** A wire or cable of this item between two terminals, which comes down into the scene. */
    static ElementLink<WireElement> wire(SceneBuilder scene, BlockPos from, int terminal, BlockPos to, int other, ItemLike item) {
        ElementLinkImpl<WireElement> link = new ElementLinkImpl<>(WireElement.class);
        WireElement element = new WireElement(level -> {
            HangingWireEntity wire = HangingWireEntity.create(level, new BlockWireEndpoint(from, terminal), new BlockWireEndpoint(to, other), new ItemStack(item), null);
            wire.updateCurveParams();
            return wire;
        });
        scene.addInstruction(new CreateWireInstruction(12, Direction.DOWN, element));
        scene.addInstruction(ponder -> ponder.linkElement(element, link));
        return link;
    }

    /** A third rail from a post to another, straight between two places of its top, which comes down into the scene. Its shoes find it. */
    static ElementLink<WireElement> thirdRail(SceneBuilder scene, BlockPos from, BlockPos to, Vec3 start, Vec3 end) {
        ElementLinkImpl<WireElement> link = new ElementLinkImpl<>(WireElement.class);
        WireElement element = new WireElement(level -> {
            Vec3 out = new Vec3(0, 0, -1);
            ThirdRailEntity rail = ThirdRailEntity.create(level, from, to, List.of(new RailLayout.Point(start, start, out, 0, true),
                    new RailLayout.Point(end, end, out, start.distanceTo(end), true)), (int) Math.ceil(start.distanceTo(end)));
            rail.show();
            return rail;
        });
        scene.addInstruction(new CreateWireInstruction(12, Direction.DOWN, element));
        scene.addInstruction(ponder -> ponder.linkElement(element, link));
        return link;
    }

    /** The two wires of the supply, from a source to the red and blue terminals of a block. */
    static void power(SceneBuilder scene, BlockPos source, BlockPos load) {
        wire(scene, source, 0, load, 0, ModdedItems.WIRE.get());
        wire(scene, source, 1, load, 1, ModdedItems.WIRE.get());
    }

    /**
     * A line signal at this aspect: its lower half says which, and its head lights up. A lamp is a few pixels in a
     * scene, so a frame of its colour goes round the signal for a moment.
     */
    static void aspect(SceneBuilder scene, BlockPos signal, Aspect aspect) {
        scene.world().modifyBlock(signal, state -> state.setValue(LineSignalBlock.ASPECT, aspect), false);
        scene.world().modifyBlock(signal.above(), state -> state.setValue(LineSignalHeadBlock.LIT, aspect != Aspect.OFF), false);
        PonderPalette colour = switch (aspect) {
            case STOP -> PonderPalette.RED;
            case CAUTION -> PonderPalette.OUTPUT;
            case CLEAR -> PonderPalette.GREEN;
            case OFF -> null;
        };
        if (colour != null)
            scene.overlay().chaseBoundingBoxOutline(colour, signal, new AABB(signal).expandTowards(0, 1, 0).deflate(.125, 0, .125), 30);
    }

    /**
     * The scene seen more from the west than Ponder shows it: signals look at the trains that come to them, and from
     * where Ponder stands the hoods of their lamps hide the lamps.
     */
    static void fromTheWest(SceneBuilder scene) {
        turn(scene, 115);
    }

    /** The scene seen from another side: Ponder itself stands at 145 degrees, with the north faces towards it. */
    static void turn(SceneBuilder scene, float degrees) {
        scene.addInstruction(ponder -> ponder.getTransform().yRotation.startWithValue(degrees));
    }

    /** Tells a block what its server would: its own state as it is, with these changes. */
    static void tell(SceneBuilder scene, BlockPos pos, Consumer<CompoundTag> change) {
        scene.addInstruction(ponder -> {
            if (!(ponder.getWorld().getBlockEntity(pos) instanceof SyncedBlockEntity block))
                return;
            var registries = ponder.getWorld().registryAccess();
            CompoundTag tag = block.writeClient(new CompoundTag(), registries);
            change.accept(tag);
            block.readClient(tag, registries);
        });
    }

    /** A block beside the track with its supply on or off, as its server would tell it. */
    /** The two items of the frequency of an antenna by the track, as if someone had put them in its two boxes. */
    static void tune(SceneBuilder scene, BlockPos antenna, ItemLike first, ItemLike second) {
        tell(scene, antenna, tag -> {
            tag.put("FrequencyFirst", stack(first));
            tag.put("FrequencyLast", stack(second));
        });
    }

    private static CompoundTag stack(ItemLike item) {
        CompoundTag tag = new CompoundTag();
        if (item != null) {
            tag.putString("id", net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item.asItem()).toString());
            tag.putInt("count", 1);
        }
        return tag;
    }

    static void powered(SceneBuilder scene, BlockPos pos, boolean on) {
        tell(scene, pos, tag -> supply(tag, on));
    }

    private static void supply(CompoundTag tag, boolean on) {
        tag.putDouble("Voltage", on ? 120 : 0);
        tag.putBoolean("Powered", on);
    }

    /**
     * The point machine of the turnout of the scenarios, told its blades and which way they lie. From then on the
     * rails under the blades are not drawn, as in the world.
     */
    static void machine(SceneBuilder scene, BlockPos pos, boolean reverse, boolean on) {
        scene.addInstruction(ponder -> {
            if (!(ponder.getWorld().getBlockEntity(pos) instanceof PointMachineBlockEntity machine))
                return;
            CompoundTag tag = told().copy();
            if (tag.isEmpty())
                return;
            String position = reverse ? "REVERSE" : "NORMAL";
            tag.putString("Position", position);
            tag.putString("Chosen", position);
            supply(tag, on);
            boolean first = MACHINES.add(pos.immutable());
            machine.readClient(tag, ponder.getWorld().registryAccess());
            if (first)
                redraw(ponder);
        });
    }

    /** Sleepers that take the look of a block, as when a player clicks the track with it; {@code null} gives them back their own. */
    static void sleepers(SceneBuilder scene, Iterable<BlockPos> pieces, BlockState look) {
        scene.addInstruction(ponder -> {
            for (BlockPos pos : pieces) {
                BlockState before = TrackLooks.show(pos, look);
                SLEEPERS.putIfAbsent(pos.immutable(), Optional.ofNullable(before));
            }
            redraw(ponder);
        });
    }

    private static void redraw(PonderScene ponder) {
        ponder.forEach(WorldSectionElement.class, WorldSectionElement::queueRedraw);
    }

    private static CompoundTag told() {
        if (told == null || told.isEmpty())
            try (var in = Minecraft.getInstance().getResourceManager().open(TOLD)) {
                told = NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap());
            } catch (IOException e) {
                told = new CompoundTag();
            }
        return told;
    }

    /** Takes back what the scenes left in what is kept by place. */
    static void release() {
        for (BlockPos pos : MACHINES)
            HiddenRails.set(pos, null);
        MACHINES.clear();
        SLEEPERS.forEach((pos, before) -> TrackLooks.show(pos, before.orElse(null)));
        SLEEPERS.clear();
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        if ((!MACHINES.isEmpty() || !SLEEPERS.isEmpty()) && !(Minecraft.getInstance().screen instanceof PonderUI))
            release();
    }
}
