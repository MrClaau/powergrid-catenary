package com.clau.catenary.control;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.interlocking.PlanPeripheral;
import com.clau.catenary.signal.LineSignalBlockEntity;
import dan200.computercraft.api.ComputerCraftAPI;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.network.wired.WiredElement;
import dan200.computercraft.api.network.wired.WiredElementCapability;
import dan200.computercraft.api.network.wired.WiredNetworkChange;
import dan200.computercraft.api.network.wired.WiredNode;
import dan200.computercraft.api.peripheral.IPeripheral;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** Only loaded with CC:Tweaked: see {@link WiredLink}. */
public final class Wired {
    /** A peripheral that is a block of this mod. */
    public interface Ours {
        BlockEntity block();
    }

    private static final Map<Level, Map<BlockEntity, Device>> DEVICES = new WeakHashMap<>();

    private Wired() {
    }

    public static void register(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(WiredElementCapability.get(), PowerGridCatenary.LINE_SIGNAL_BE.get(), (be, side) -> device(be));
        event.registerBlockEntity(WiredElementCapability.get(), PowerGridCatenary.CABINET_BE.get(), (be, side) -> device(be));
        event.registerBlockEntity(WiredElementCapability.get(), PowerGridCatenary.CONTROL_DESK_BE.get(), (be, side) -> device(be));
        event.registerBlockEntity(WiredElementCapability.get(), PowerGridCatenary.TRACK_ANTENNA_BE.get(), (be, side) -> device(be));
        event.registerBlockEntity(dan200.computercraft.api.peripheral.PeripheralCapability.get(), PowerGridCatenary.TRACK_ANTENNA_BE.get(), (be, side) -> new Antenna(be));
        // The upper half of a signal or of a manager is as good as the lower one.
        event.registerBlock(WiredElementCapability.get(), (level, pos, state, be, side) -> {
            BlockEntity below = level.getBlockEntity(pos.below());
            return below instanceof LineSignalBlockEntity || below instanceof com.clau.catenary.interlocking.CabinetBlockEntity ? device(below) : null;
        }, PowerGridCatenary.LINE_SIGNAL_HEAD.get(), PowerGridCatenary.CABINET_TOP.get());
        // And any of the six blocks of an antenna by the track is the antenna.
        event.registerBlock(WiredElementCapability.get(), (level, pos, state, be, side) -> {
            var antenna = com.clau.catenary.radio.TrackAntennaPartBlock.antenna(level, pos, state);
            return antenna == null ? null : device(antenna);
        }, PowerGridCatenary.TRACK_ANTENNA_PART.get());
        event.registerBlock(dan200.computercraft.api.peripheral.PeripheralCapability.get(), (level, pos, state, be, side) -> {
            var antenna = com.clau.catenary.radio.TrackAntennaPartBlock.antenna(level, pos, state);
            return antenna == null ? null : new Antenna(antenna);
        }, PowerGridCatenary.TRACK_ANTENNA_PART.get());
        event.registerBlockEntity(dan200.computercraft.api.peripheral.PeripheralCapability.get(), PowerGridCatenary.LINE_SIGNAL_BE.get(), (be, side) -> new Signal(be));
    }

    /** A light signal as a computer sees it. */
    public static final class Signal implements IPeripheral, Ours {
        private final LineSignalBlockEntity signal;

        Signal(LineSignalBlockEntity signal) {
            this.signal = signal;
        }

        @Override
        public String getType() {
            return "railway_signal";
        }

        @Override
        public Object getTarget() {
            return signal;
        }

        @Override
        public BlockEntity block() {
            return signal;
        }

        @Override
        public boolean equals(IPeripheral other) {
            return other instanceof Signal that && that.signal == signal;
        }

        /** What it shows: "clear", "caution", "stop" or "off". */
        @LuaFunction(mainThread = true)
        public final String getAspect() {
            return signal.aspect().getSerializedName();
        }

        @LuaFunction(mainThread = true)
        public final boolean isPowered() {
            return signal.powered();
        }

        /** Whether a signal manager works it. */
        @LuaFunction(mainThread = true)
        public final boolean isManaged() {
            return signal.cabinet() != null;
        }
    }

    /** A radio antenna by the track as a computer sees it. */
    public static final class Antenna implements IPeripheral, Ours {
        private final com.clau.catenary.radio.TrackAntennaBlockEntity antenna;

        Antenna(com.clau.catenary.radio.TrackAntennaBlockEntity antenna) {
            this.antenna = antenna;
        }

        @Override
        public String getType() {
            return "railway_antenna";
        }

        @Override
        public Object getTarget() {
            return antenna;
        }

        @Override
        public BlockEntity block() {
            return antenna;
        }

        @Override
        public boolean equals(IPeripheral other) {
            return other instanceof Antenna that && that.antenna == antenna;
        }

        @LuaFunction(mainThread = true)
        public final boolean isPowered() {
            return antenna.powered();
        }

        /** How far it hears a train, in blocks. */
        @LuaFunction
        public final double getRange() {
            return com.clau.catenary.radio.Radio.RANGE;
        }

        /** How many other antennas by the track it talks to on its frequency. */
        @LuaFunction(mainThread = true)
        public final int getLinked() {
            return antenna.linked();
        }

        /** How far apart two antennas may be to talk to each other, in blocks. */
        @LuaFunction
        public final double getLinkRange() {
            return com.clau.catenary.radio.Radio.LINK;
        }

        /** The two items of its frequency, by name; "minecraft:air" for an empty box. */
        @LuaFunction(mainThread = true)
        public final List<String> getFrequency() {
            return antenna.frequencyNames();
        }

        /**
         * What the trains in range told it lately, one table each: "speed", "permitted" (0 without a limit) and
         * "enforced" (-1 if none) in km/h, the "mode" of its EVC, and whether it is "braking" or "warning".
         */
        @LuaFunction(mainThread = true)
        public final List<Map<String, Object>> getTrains() {
            List<Map<String, Object>> out = new ArrayList<>();
            for (var report : antenna.heard())
                out.add(Map.of("speed", report.speed(), "permitted", report.permitted(), "enforced", report.enforced(), "mode", report.mode(),
                        "braking", report.braking(), "warning", report.warning()));
            return out;
        }
    }

    /** A block of this mod as a node of a wired network, with its peripheral on it. */
    private static final class Device implements WiredElement {
        private final BlockEntity block;
        private final String name;
        private final WiredNode node;
        /** What else is on its network. */
        private final Map<String, IPeripheral> seen = new HashMap<>();

        Device(BlockEntity block, IPeripheral peripheral) {
            this.block = block;
            BlockPos pos = block.getBlockPos();
            // A name that stays the same and that no other block has.
            name = (peripheral.getType() + "_" + pos.getX() + "_" + pos.getY() + "_" + pos.getZ()).replace('-', 'm');
            node = ComputerCraftAPI.createWiredNodeForElement(this);
            node.updatePeripherals(Map.of(name, peripheral));
        }

        @Override
        public WiredNode getNode() {
            return node;
        }

        @Override
        public Level getLevel() {
            return block.getLevel();
        }

        @Override
        public Vec3 getPosition() {
            return Vec3.atCenterOf(block.getBlockPos());
        }

        @Override
        public String getSenderID() {
            return name;
        }

        @Override
        public void networkChanged(WiredNetworkChange change) {
            seen.keySet().removeAll(change.peripheralsRemoved().keySet());
            seen.putAll(change.peripheralsAdded());
        }
    }

    private static Device device(BlockEntity block) {
        if (!(block.getLevel() instanceof ServerLevel level) || block.isRemoved())
            return null;
        Map<BlockEntity, Device> devices = DEVICES.computeIfAbsent(level, l -> new IdentityHashMap<>());
        Device device = devices.get(block);
        if (device == null) {
            IPeripheral peripheral = block instanceof LineSignalBlockEntity signal ? new Signal(signal)
                    : block instanceof com.clau.catenary.radio.TrackAntennaBlockEntity antenna ? new Antenna(antenna) : PlanPeripheral.of(block);
            if (peripheral == null)
                return null;
            device = new Device(block, peripheral);
            devices.put(block, device);
        }
        return device;
    }

    static List<BlockEntity> seen(BlockEntity block) {
        Device device = DEVICES.getOrDefault(block.getLevel(), Map.of()).get(block);
        if (device == null)
            return List.of();
        List<BlockEntity> found = new ArrayList<>();
        for (IPeripheral peripheral : device.seen.values())
            if (peripheral instanceof Ours ours && ours.block() != block && !ours.block().isRemoved() && !found.contains(ours.block()))
                found.add(ours.block());
        return found;
    }

    static void gone(BlockEntity block) {
        var devices = DEVICES.get(block.getLevel());
        Device device = devices == null ? null : devices.remove(block);
        if (device != null)
            device.node.remove();
    }
}
