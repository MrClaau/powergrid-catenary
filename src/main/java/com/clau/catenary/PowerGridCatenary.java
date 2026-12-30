package com.clau.catenary;

import com.clau.catenary.client.MenuHints;
import com.clau.catenary.jumper.JumperBlock;
import com.clau.catenary.jumper.JumperBlockEntity;
import com.clau.catenary.light.LightColor;
import com.clau.catenary.light.HeadlightBlock;
import com.clau.catenary.light.LightKind;
import com.clau.catenary.light.TrainLightBlock;
import com.clau.catenary.light.TrainLightBlockEntity;
import com.clau.catenary.light.TrainLightItem;
import com.clau.catenary.link.LightControl;
import com.clau.catenary.link.LinkPacket;
import com.clau.catenary.link.PanelLinks;
import com.clau.catenary.pantograph.PantographBlock;
import com.clau.catenary.pantograph.PantographBlockEntity;
import com.clau.catenary.pantograph.PantographItem;
import com.clau.catenary.rail.RailBondBlock;
import com.clau.catenary.rail.RailBondBlockEntity;
import com.clau.catenary.rail.RailContactBlock;
import com.clau.catenary.rail.RailContactBlockEntity;
import com.clau.catenary.support.CantileverBlock;
import com.clau.catenary.support.CantileverBlockEntity;
import com.clau.catenary.thirdrail.Anchor;
import com.clau.catenary.thirdrail.RailPostBlock;
import com.clau.catenary.thirdrail.RailPostBlockEntity;
import com.clau.catenary.thirdrail.ShoeBlock;
import com.clau.catenary.thirdrail.ShoeBlockEntity;
import com.clau.catenary.thirdrail.ThirdRailEntity;
import com.clau.catenary.thirdrail.ThirdRailItem;
import com.clau.catenary.transformer.RoofTransformerBlock;
import com.clau.catenary.transformer.RoofTransformerBlockEntity;
import com.mojang.serialization.Codec;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import com.clau.catenary.gauge.GaugeRange;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.patryk3211.powergrid.electricity.wire.WireItem;

@Mod(PowerGridCatenary.ID)
public class PowerGridCatenary {
    public static final String ID = "powergrid_catenary";

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ID);
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);

    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ID);

    /** On a switch or a lever for a panel: what it controls of the lamp it is linked to. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<LightControl>> LIGHT_CONTROL =
            COMPONENTS.registerComponentType("light_control", b -> b.persistent(LightControl.CODEC).networkSynchronized(LightControl.STREAM_CODEC));
    /** On a third rail: where the piece that is being laid starts. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Anchor>> RAIL_START =
            COMPONENTS.registerComponentType("rail_start", b -> b.persistent(Anchor.CODEC).networkSynchronized(Anchor.STREAM_CODEC));
    /** What each switch controls, for everything on a panel, see {@link PanelLinks}. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Integer>> PANEL_CONTROLS =
            ATTACHMENTS.register("panel_controls", () -> AttachmentType.builder(() -> 0).serialize(Codec.INT).build());

    /** In a chunk: what the sleepers of its pieces of track look like, where a player has chosen. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<com.clau.catenary.track.Sleepers.Chosen>> SLEEPERS =
            ATTACHMENTS.register("sleepers", () -> AttachmentType.builder(com.clau.catenary.track.Sleepers.Chosen::new)
                    .serialize(com.clau.catenary.track.Sleepers.CODEC, chosen -> !chosen.isEmpty()).build());

    public static final DeferredBlock<PantographBlock> PANTOGRAPH =
            BLOCKS.registerBlock("pantograph", PantographBlock::new, metal());
    public static final DeferredBlock<PantographBlock> DIAMOND_PANTOGRAPH =
            BLOCKS.registerBlock("diamond_pantograph", p -> new PantographBlock(p, true), metal());
    public static final DeferredBlock<RailContactBlock> RAIL_CONTACT =
            BLOCKS.registerBlock("rail_contact", RailContactBlock::new, metal());
    public static final DeferredBlock<RailBondBlock> RAIL_BOND =
            BLOCKS.registerBlock("rail_bond", RailBondBlock::new, metal());

    public static final DeferredBlock<CantileverBlock> CANTILEVER =
            BLOCKS.registerBlock("cantilever", CantileverBlock::new, metal());
    /** The same arm painted dark, with brown insulators. */
    public static final DeferredBlock<CantileverBlock> DARK_CANTILEVER =
            BLOCKS.registerBlock("dark_cantilever", CantileverBlock::new, metal());
    public static final DeferredBlock<com.clau.catenary.rigid.RigidMountBlock> RIGID_MOUNT =
            BLOCKS.registerBlock("rigid_catenary_mount", com.clau.catenary.rigid.RigidMountBlock::new, metal());

    public static final DeferredBlock<RoofTransformerBlock> ROOF_TRANSFORMER =
            BLOCKS.registerBlock("roof_transformer", RoofTransformerBlock::new, metal());

    public static final DeferredBlock<TrainLightBlock> MARKER_LIGHT =
            BLOCKS.registerBlock("marker_light", p -> new TrainLightBlock(p, LightKind.MARKER), metal());
    public static final DeferredBlock<TrainLightBlock> HEADLIGHT =
            BLOCKS.registerBlock("headlight", HeadlightBlock::new, metal());

    /** Signalling, see {@link com.clau.catenary.control.ControlNetworks}. */
    public static final DeferredBlock<com.clau.catenary.signal.LineSignalBlock> LINE_SIGNAL =
            BLOCKS.registerBlock("line_signal", com.clau.catenary.signal.LineSignalBlock::new, metal());
    public static final DeferredBlock<com.clau.catenary.signal.LineSignalHeadBlock> LINE_SIGNAL_HEAD =
            BLOCKS.registerBlock("line_signal_head", com.clau.catenary.signal.LineSignalHeadBlock::new, metal());
    public static final DeferredBlock<com.clau.catenary.signal.LeuBlock> LEU =
            BLOCKS.registerBlock("leu", com.clau.catenary.signal.LeuBlock::new, metal());
    public static final DeferredBlock<com.clau.catenary.balise.BaliseBlock> FIXED_BALISE =
            BLOCKS.registerBlock("fixed_balise", p -> new com.clau.catenary.balise.BaliseBlock(p, false), metal());
    public static final DeferredBlock<com.clau.catenary.balise.BaliseBlock> SWITCHABLE_BALISE =
            BLOCKS.registerBlock("switchable_balise", p -> new com.clau.catenary.balise.BaliseBlock(p, true), metal());
    public static final com.simibubi.create.content.trains.graph.EdgePointType<com.clau.catenary.balise.BaliseEdgePoint> BALISE_POINT =
            com.simibubi.create.content.trains.graph.EdgePointType.register(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(ID, "balise"),
                    com.clau.catenary.balise.BaliseEdgePoint::new);

    /** Speed signs, switches and the equipment of the trains. */
    public static final DeferredBlock<com.clau.catenary.speed.SpeedSignBlock> SPEED_SIGN =
            BLOCKS.registerBlock("speed_sign", com.clau.catenary.speed.SpeedSignBlock::new, metal());
    public static final DeferredBlock<com.clau.catenary.speed.DynamicSpeedSignBlock> DYNAMIC_SPEED_SIGN =
            BLOCKS.registerBlock("dynamic_speed_sign", com.clau.catenary.speed.DynamicSpeedSignBlock::new, metal());
    public static final DeferredBlock<com.clau.catenary.interlocking.PointMachineBlock> POINT_MACHINE =
            BLOCKS.registerBlock("point_machine", com.clau.catenary.interlocking.PointMachineBlock::new, metal());
    public static final DeferredBlock<com.clau.catenary.interlocking.CabinetBlock> CABINET =
            BLOCKS.registerBlock("signal_manager", com.clau.catenary.interlocking.CabinetBlock::new, metal());
    public static final DeferredBlock<com.clau.catenary.interlocking.CabinetTopBlock> CABINET_TOP =
            BLOCKS.registerBlock("signal_manager_top", com.clau.catenary.interlocking.CabinetTopBlock::new, metal());
    public static final DeferredBlock<com.clau.catenary.control.ConcentratorBlock> CONCENTRATOR =
            BLOCKS.registerBlock("signal_concentrator", com.clau.catenary.control.ConcentratorBlock::new, metal());
    public static final DeferredBlock<com.clau.catenary.interlocking.ControlDeskBlock> CONTROL_DESK =
            BLOCKS.registerBlock("control_desk", com.clau.catenary.interlocking.ControlDeskBlock::new, metal());
    public static final DeferredBlock<com.clau.catenary.interlocking.RouteIndicatorBlock> ROUTE_INDICATOR =
            BLOCKS.registerBlock("route_indicator", com.clau.catenary.interlocking.RouteIndicatorBlock::new, metal());
    public static final DeferredBlock<com.clau.catenary.onboard.OnboardBlock<com.clau.catenary.onboard.AntennaBlockEntity>> BALISE_ANTENNA =
            BLOCKS.registerBlock("balise_antenna", p -> new com.clau.catenary.onboard.OnboardBlock<>(p, com.clau.catenary.onboard.AntennaBlockEntity.class,
                    () -> PowerGridCatenary.ANTENNA_BE.get(), d -> net.minecraft.world.level.block.Block.box(2, 12, 2, 14, 16, 14), false), metal());
    public static final DeferredBlock<com.clau.catenary.onboard.OnboardBlock<com.clau.catenary.onboard.EvcBlockEntity>> EVC =
            BLOCKS.registerBlock("evc", p -> new com.clau.catenary.onboard.OnboardBlock<>(p, com.clau.catenary.onboard.EvcBlockEntity.class,
                    () -> PowerGridCatenary.EVC_BE.get(), d -> com.clau.catenary.onboard.Shapes.EVC.get(d), true), metal());
    public static final DeferredBlock<com.clau.catenary.onboard.DmiBlock> DMI =
            BLOCKS.registerBlock("dmi", com.clau.catenary.onboard.DmiBlock::new, metal().lightLevel(s -> 3).noOcclusion());
    /** The radio, see {@link com.clau.catenary.radio.Radio}: an antenna on the train and the ones by the track that hear it. */
    public static final DeferredBlock<com.clau.catenary.onboard.OnboardBlock<com.clau.catenary.onboard.RadioBlockEntity>> TRAIN_RADIO =
            BLOCKS.registerBlock("train_radio", p -> new com.clau.catenary.onboard.OnboardBlock<>(p, com.clau.catenary.onboard.RadioBlockEntity.class,
                    () -> PowerGridCatenary.TRAIN_RADIO_BE.get(), d -> d.getAxis() == net.minecraft.core.Direction.Axis.Z
                            ? net.minecraft.world.level.block.Block.box(5.5, 0, 3.5, 10.5, 6, 12.5) : net.minecraft.world.level.block.Block.box(3.5, 0, 5.5, 12.5, 6, 10.5), false), metal());
    public static final DeferredBlock<com.clau.catenary.radio.TrackAntennaBlock> TRACK_ANTENNA =
            BLOCKS.registerBlock("track_antenna", com.clau.catenary.radio.TrackAntennaBlock::new, metal().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK));
    /** The five other blocks of a track antenna: they have no item and drop nothing of their own. */
    public static final DeferredBlock<com.clau.catenary.radio.TrackAntennaPartBlock> TRACK_ANTENNA_PART =
            BLOCKS.registerBlock("track_antenna_part", com.clau.catenary.radio.TrackAntennaPartBlock::new,
                    metal().noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK));
    public static final com.simibubi.create.content.trains.graph.EdgePointType<com.clau.catenary.interlocking.PointsEdgePoint> POINTS_POINT =
            com.simibubi.create.content.trains.graph.EdgePointType.register(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(ID, "points"),
                    com.clau.catenary.interlocking.PointsEdgePoint::new);

    /** The track of this mod: a track of Create in everything but its looks. */
    public static final DeferredBlock<com.clau.catenary.track.RailwayTrackBlock> RAILWAY_TRACK =
            BLOCKS.register("railway_track", () -> new com.clau.catenary.track.RailwayTrackBlock(
                    BlockBehaviour.Properties.ofFullCopy(com.simibubi.create.AllBlocks.TRACK.get()), com.clau.catenary.track.Railway.TRACK));
    public static final DeferredBlock<JumperBlock> JUMPER =
            BLOCKS.registerBlock("jumper", JumperBlock::new, metal());

    public static final DeferredBlock<RailPostBlock> RAIL_POST =
            BLOCKS.registerBlock("rail_post", RailPostBlock::new, metal().noLootTable());
    public static final DeferredBlock<ShoeBlock> SHOE =
            BLOCKS.registerBlock("third_rail_shoe", ShoeBlock::new, metal());
    public static final DeferredHolder<EntityType<?>, EntityType<ThirdRailEntity>> THIRD_RAIL_ENTITY =
            ENTITIES.register("third_rail", () -> EntityType.Builder.<ThirdRailEntity>of(ThirdRailEntity::new, MobCategory.MISC)
                    .sized(0.25f, 0.25f).clientTrackingRange(12).updateInterval(Integer.MAX_VALUE).fireImmune().build(ID + ":third_rail"));
    public static final DeferredItem<ThirdRailItem> THIRD_RAIL = ITEMS.registerItem("third_rail", ThirdRailItem::new);

    // Their electrical data lives in data/powergrid_catenary/powergrid/wire_types/
    public static final DeferredItem<WireItem> CONTACT_WIRE = ITEMS.registerItem("contact_wire", WireItem::new);
    /** A messenger wire and two contact wires in one, as over Spanish 3 kV lines. */
    public static final DeferredItem<WireItem> CATENARY_WIRE = ITEMS.registerItem("catenary_wire", WireItem::new);
    /** Black, with a worse conductor than copper. Hung and drawn like the copper one. */
    public static final DeferredItem<WireItem> IRON_CATENARY_WIRE = ITEMS.registerItem("iron_catenary_wire", WireItem::new);
    /** An aluminium bar with the contact wire under it, for tunnels: short spans between mounts on the roof, no sag. */
    public static final DeferredItem<WireItem> RIGID_CATENARY = ITEMS.registerItem("rigid_catenary", WireItem::new);
    /** Thin and insulated, for signalling: it carries the channels of {@link com.clau.catenary.control.ControlNetworks}. */
    public static final DeferredItem<WireItem> CONTROL_CABLE = ITEMS.registerItem("control_cable", WireItem::new);
    public static final DeferredItem<com.clau.catenary.linking.LinkerItem> LINKER = ITEMS.registerItem("signal_linker", com.clau.catenary.linking.LinkerItem::new);
    /** Tells whether the radio reaches a place, and from which antenna by the track. */
    public static final DeferredItem<com.clau.catenary.radio.CoverageMeterItem> COVERAGE_METER = ITEMS.registerItem("coverage_meter", com.clau.catenary.radio.CoverageMeterItem::new);
    public static final java.util.List<DeferredItem<WireItem>> CATENARY_STYLES = java.util.List.of(IRON_CATENARY_WIRE);

    /** Whether it is a catenary wire, with messenger and droppers: the copper one or the iron one. */
    public static boolean isCatenaryWire(net.minecraft.world.item.Item item) {
        if (item == CATENARY_WIRE.get())
            return true;
        for (var style : CATENARY_STYLES)
            if (item == style.get())
                return true;
        return false;
    }

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PantographBlockEntity>> PANTOGRAPH_BE =
            BLOCK_ENTITIES.register("pantograph", () ->
                    BlockEntityType.Builder.of(PantographBlockEntity::new, PANTOGRAPH.get(), DIAMOND_PANTOGRAPH.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RailContactBlockEntity>> RAIL_CONTACT_BE =
            BLOCK_ENTITIES.register("rail_contact", () ->
                    BlockEntityType.Builder.of(RailContactBlockEntity::new, RAIL_CONTACT.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RailBondBlockEntity>> RAIL_BOND_BE =
            BLOCK_ENTITIES.register("rail_bond", () ->
                    BlockEntityType.Builder.of(RailBondBlockEntity::new, RAIL_BOND.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CantileverBlockEntity>> CANTILEVER_BE =
            BLOCK_ENTITIES.register("cantilever", () ->
                    BlockEntityType.Builder.of(CantileverBlockEntity::new, CANTILEVER.get(), DARK_CANTILEVER.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.clau.catenary.rigid.RigidMountBlockEntity>> RIGID_MOUNT_BE =
            BLOCK_ENTITIES.register("rigid_catenary_mount", () ->
                    BlockEntityType.Builder.of(com.clau.catenary.rigid.RigidMountBlockEntity::new, RIGID_MOUNT.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RoofTransformerBlockEntity>> ROOF_TRANSFORMER_BE =
            BLOCK_ENTITIES.register("roof_transformer", () ->
                    BlockEntityType.Builder.of(RoofTransformerBlockEntity::new, ROOF_TRANSFORMER.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TrainLightBlockEntity>> TRAIN_LIGHT_BE =
            BLOCK_ENTITIES.register("train_light", () ->
                    BlockEntityType.Builder.of(TrainLightBlockEntity::new, MARKER_LIGHT.get(), HEADLIGHT.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RailPostBlockEntity>> RAIL_POST_BE =
            BLOCK_ENTITIES.register("rail_post", () ->
                    BlockEntityType.Builder.of(RailPostBlockEntity::new, RAIL_POST.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ShoeBlockEntity>> SHOE_BE =
            BLOCK_ENTITIES.register("third_rail_shoe", () ->
                    BlockEntityType.Builder.of(ShoeBlockEntity::new, SHOE.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<JumperBlockEntity>> JUMPER_BE =
            BLOCK_ENTITIES.register("jumper", () ->
                    BlockEntityType.Builder.of(JumperBlockEntity::new, JUMPER.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.clau.catenary.signal.LineSignalBlockEntity>> LINE_SIGNAL_BE =
            BLOCK_ENTITIES.register("line_signal", () ->
                    BlockEntityType.Builder.of(com.clau.catenary.signal.LineSignalBlockEntity::new, LINE_SIGNAL.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.clau.catenary.control.ConcentratorBlockEntity>> CONCENTRATOR_BE =
            BLOCK_ENTITIES.register("signal_concentrator", () ->
                    BlockEntityType.Builder.of(com.clau.catenary.control.ConcentratorBlockEntity::new, CONCENTRATOR.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.clau.catenary.signal.LeuBlockEntity>> LEU_BE =
            BLOCK_ENTITIES.register("leu", () ->
                    BlockEntityType.Builder.of(com.clau.catenary.signal.LeuBlockEntity::new, LEU.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.clau.catenary.balise.BaliseBlockEntity>> BALISE_BE =
            BLOCK_ENTITIES.register("balise", () ->
                    BlockEntityType.Builder.of(com.clau.catenary.balise.BaliseBlockEntity::new, FIXED_BALISE.get(), SWITCHABLE_BALISE.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.clau.catenary.speed.SpeedSignBlockEntity>> SPEED_SIGN_BE =
            BLOCK_ENTITIES.register("speed_sign", () ->
                    BlockEntityType.Builder.of(com.clau.catenary.speed.SpeedSignBlockEntity::new, SPEED_SIGN.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.clau.catenary.speed.DynamicSpeedSignBlockEntity>> DYNAMIC_SPEED_SIGN_BE =
            BLOCK_ENTITIES.register("dynamic_speed_sign", () ->
                    BlockEntityType.Builder.of(com.clau.catenary.speed.DynamicSpeedSignBlockEntity::new, DYNAMIC_SPEED_SIGN.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.clau.catenary.interlocking.PointMachineBlockEntity>> POINT_MACHINE_BE =
            BLOCK_ENTITIES.register("point_machine", () ->
                    BlockEntityType.Builder.of(com.clau.catenary.interlocking.PointMachineBlockEntity::new, POINT_MACHINE.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.clau.catenary.interlocking.CabinetBlockEntity>> CABINET_BE =
            BLOCK_ENTITIES.register("signal_manager", () ->
                    BlockEntityType.Builder.of(com.clau.catenary.interlocking.CabinetBlockEntity::new, CABINET.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.clau.catenary.interlocking.ControlDeskBlockEntity>> CONTROL_DESK_BE =
            BLOCK_ENTITIES.register("control_desk", () ->
                    BlockEntityType.Builder.of(com.clau.catenary.interlocking.ControlDeskBlockEntity::new, CONTROL_DESK.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.clau.catenary.interlocking.RouteIndicatorBlockEntity>> ROUTE_INDICATOR_BE =
            BLOCK_ENTITIES.register("route_indicator", () ->
                    BlockEntityType.Builder.of(com.clau.catenary.interlocking.RouteIndicatorBlockEntity::new, ROUTE_INDICATOR.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.clau.catenary.onboard.AntennaBlockEntity>> ANTENNA_BE =
            BLOCK_ENTITIES.register("balise_antenna", () ->
                    BlockEntityType.Builder.of(com.clau.catenary.onboard.AntennaBlockEntity::new, BALISE_ANTENNA.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.clau.catenary.onboard.EvcBlockEntity>> EVC_BE =
            BLOCK_ENTITIES.register("evc", () ->
                    BlockEntityType.Builder.of(com.clau.catenary.onboard.EvcBlockEntity::new, EVC.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.clau.catenary.onboard.DmiBlockEntity>> DMI_BE =
            BLOCK_ENTITIES.register("dmi", () ->
                    BlockEntityType.Builder.of(com.clau.catenary.onboard.DmiBlockEntity::new, DMI.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.clau.catenary.onboard.RadioBlockEntity>> TRAIN_RADIO_BE =
            BLOCK_ENTITIES.register("train_radio", () ->
                    BlockEntityType.Builder.of(com.clau.catenary.onboard.RadioBlockEntity::new, TRAIN_RADIO.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.clau.catenary.radio.TrackAntennaBlockEntity>> TRACK_ANTENNA_BE =
            BLOCK_ENTITIES.register("track_antenna", () ->
                    BlockEntityType.Builder.of(com.clau.catenary.radio.TrackAntennaBlockEntity::new, TRACK_ANTENNA.get()).build(null));

    static {
        ITEMS.registerSimpleBlockItem(SPEED_SIGN);
        ITEMS.registerSimpleBlockItem(DYNAMIC_SPEED_SIGN);
        ITEMS.registerItem("point_machine", p -> new com.simibubi.create.content.trains.track.TrackTargetingBlockItem(POINT_MACHINE.get(), p, POINTS_POINT));
        ITEMS.registerSimpleBlockItem(ROUTE_INDICATOR);
        ITEMS.registerSimpleBlockItem(BALISE_ANTENNA);
        ITEMS.registerSimpleBlockItem(EVC);
        ITEMS.registerSimpleBlockItem(DMI);
        ITEMS.registerSimpleBlockItem(TRAIN_RADIO);
        ITEMS.registerSimpleBlockItem(TRACK_ANTENNA);
        ITEMS.registerSimpleBlockItem(SHOE);
        ITEMS.registerItem("line_signal", p -> new com.simibubi.create.content.trains.track.TrackTargetingBlockItem(LINE_SIGNAL.get(), p,
                com.simibubi.create.content.trains.graph.EdgePointType.SIGNAL));
        ITEMS.registerSimpleBlockItem(LEU);
        ITEMS.registerSimpleBlockItem(CABINET);
        ITEMS.registerSimpleBlockItem(CONCENTRATOR);
        ITEMS.registerSimpleBlockItem(CONTROL_DESK);
        ITEMS.registerItem("fixed_balise", p -> new com.simibubi.create.content.trains.track.TrackTargetingBlockItem(FIXED_BALISE.get(), p, BALISE_POINT));
        ITEMS.registerItem("switchable_balise", p -> new com.simibubi.create.content.trains.track.TrackTargetingBlockItem(SWITCHABLE_BALISE.get(), p, BALISE_POINT));
        ITEMS.registerSimpleBlockItem(JUMPER);
        ITEMS.registerItem("railway_track", p -> new com.simibubi.create.content.trains.track.TrackBlockItem(RAILWAY_TRACK.get(), p) {
            @Override
            public void appendHoverText(net.minecraft.world.item.ItemStack stack, TooltipContext context, java.util.List<net.minecraft.network.chat.Component> tooltip,
                                        net.minecraft.world.item.TooltipFlag flag) {
                super.appendHoverText(stack, context, tooltip, flag);
                tooltip.add(net.minecraft.network.chat.Component.translatable("powergrid_catenary.track.hint").withStyle(net.minecraft.ChatFormatting.GRAY));
                tooltip.add(net.minecraft.network.chat.Component.translatable("powergrid_catenary.track.wide").withStyle(net.minecraft.ChatFormatting.GRAY));
            }
        });
        ITEMS.registerItem("marker_light", p -> new TrainLightItem(MARKER_LIGHT.get(), p));
        ITEMS.registerItem("headlight", p -> new TrainLightItem(HEADLIGHT.get(), p));
        ITEMS.registerItem("pantograph", p -> new PantographItem(PANTOGRAPH.get(), p));
        ITEMS.registerItem("diamond_pantograph", p -> new PantographItem(DIAMOND_PANTOGRAPH.get(), p));
        ITEMS.registerSimpleBlockItem(RAIL_CONTACT);
        ITEMS.registerSimpleBlockItem(RAIL_BOND);
        ITEMS.registerSimpleBlockItem(CANTILEVER);
        ITEMS.registerSimpleBlockItem(DARK_CANTILEVER);
        ITEMS.registerSimpleBlockItem(RIGID_MOUNT);
        ITEMS.registerSimpleBlockItem(ROOF_TRANSFORMER);
        TABS.register("main", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup." + ID))
                .icon(() -> PANTOGRAPH.get().asItem().getDefaultInstance())
                .displayItems((params, out) -> {
                    out.accept(CATENARY_WIRE);
                    CATENARY_STYLES.forEach(out::accept);
                    out.accept(RIGID_MOUNT);
                    out.accept(RIGID_CATENARY);
                    out.accept(CANTILEVER);
                    out.accept(DARK_CANTILEVER);
                    out.accept(CONTACT_WIRE);
                    out.accept(PANTOGRAPH.get().stack(DyeColor.WHITE));
                    out.accept(DIAMOND_PANTOGRAPH.get().stack(DyeColor.WHITE));
                    out.accept(THIRD_RAIL);
                    out.accept(SHOE);
                    out.accept(ROOF_TRANSFORMER);
                    out.accept(RAIL_CONTACT);
                    out.accept(RAIL_BOND);
                    out.accept(JUMPER);
                    out.accept(CONTROL_CABLE);
                    out.accept(LINE_SIGNAL);
                    out.accept(LEU);
                    out.accept(FIXED_BALISE);
                    out.accept(SWITCHABLE_BALISE);
                    out.accept(SPEED_SIGN);
                    out.accept(DYNAMIC_SPEED_SIGN);
                    out.accept(POINT_MACHINE);
                    out.accept(ROUTE_INDICATOR);
                    out.accept(CABINET);
                    out.accept(CONTROL_DESK);
                    out.accept(CONCENTRATOR);
                    out.accept(TRACK_ANTENNA);
                    out.accept(COVERAGE_METER);
                    out.accept(RAILWAY_TRACK);
                    out.accept(LINKER);
                    out.accept(BALISE_ANTENNA);
                    out.accept(EVC);
                    out.accept(DMI);
                    out.accept(TRAIN_RADIO);
                    for (DyeColor color : DyeColor.values())
                        if (color != DyeColor.WHITE)
                            out.accept(PANTOGRAPH.get().stack(color));
                    for (DyeColor color : DyeColor.values())
                        if (color != DyeColor.WHITE)
                            out.accept(DIAMOND_PANTOGRAPH.get().stack(color));
                    for (LightColor color : LightColor.values())
                        out.accept(HEADLIGHT.get().stack(color));
                    for (LightColor color : LightColor.values())
                        out.accept(MARKER_LIGHT.get().stack(color));
                })
                .build());
    }

    public PowerGridCatenary(IEventBus modBus, net.neoforged.fml.ModContainer container) {
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.CLIENT, com.clau.catenary.speed.SpeedUnit.SPEC);
        com.clau.catenary.track.Railway.init();
        if (FMLEnvironment.dist.isClient())
            com.clau.catenary.client.TrackLooks.init();
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        ENTITIES.register(modBus);
        TABS.register(modBus);
        COMPONENTS.register(modBus);
        ATTACHMENTS.register(modBus);
        modBus.addListener(LinkPacket::register);
        modBus.addListener(com.clau.catenary.interlocking.PlanPackets::register);
        modBus.addListener(com.clau.catenary.track.Sleepers::register);
        NeoForge.EVENT_BUS.addListener(com.clau.catenary.track.Sleepers::onWatch);
        NeoForge.EVENT_BUS.addListener(com.clau.catenary.interlocking.Interlockings::onTick);
        if (ModList.get().isLoaded("computercraft"))
            modBus.addListener(com.clau.catenary.interlocking.PlanPeripheral::register);
        if (ModList.get().isLoaded("loconautics")) {
            NeoForge.EVENT_BUS.addListener(GaugeRange::onUse);
            NeoForge.EVENT_BUS.addListener(PanelLinks::onUse);
            if (FMLEnvironment.dist.isClient()) {
                NeoForge.EVENT_BUS.addListener(MenuHints::onTick);
                NeoForge.EVENT_BUS.addListener(MenuHints::onTooltip);
            }
        }
    }

    private static BlockBehaviour.Properties metal() {
        return BlockBehaviour.Properties.of().strength(2.0f, 6.0f).sound(SoundType.NETHERITE_BLOCK).noOcclusion();
    }
}
