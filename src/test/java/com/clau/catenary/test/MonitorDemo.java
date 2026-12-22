package com.clau.catenary.test;

import dan200.computercraft.shared.ModRegistry;
import dan200.computercraft.shared.computer.blocks.ComputerBlockEntity;
import dan200.computercraft.shared.peripheral.monitor.MonitorBlock;
import dan200.computercraft.shared.peripheral.monitor.MonitorBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Only used with CC:Tweaked: a computer beside the control desk of the demo, and a wall of monitors over it that runs "mando". */
final class MonitorDemo {
    static final int WIDE = 5, HIGH = 3;
    private static BlockPos computer;

    /** @param at of the computer, that looks south: the monitors are over it and to its right */
    static void build(ServerLevel level, ServerPlayer player, BlockPos at) throws IOException {
        computer = at;
        var block = ModRegistry.Blocks.COMPUTER_ADVANCED.get();
        level.setBlockAndUpdate(at, block.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
        for (int x = 1; x < WIDE; x++)
            level.setBlockAndUpdate(at.east(x), Blocks.SMOOTH_STONE.defaultBlockState());
        for (int y = 1; y <= HIGH; y++)
            for (int x = 0; x < WIDE; x++) {
                BlockPos pos = at.offset(x, y, 0);
                var state = ModRegistry.Blocks.MONITOR_ADVANCED.get().defaultBlockState()
                        .setValue(MonitorBlock.FACING, Direction.SOUTH).setValue(MonitorBlock.ORIENTATION, Direction.NORTH);
                level.setBlockAndUpdate(pos, state);
                state.getBlock().setPlacedBy(level, pos, state, player, ItemStack.EMPTY);
            }
        Path disk = level.getServer().getWorldPath(LevelResource.ROOT).resolve("computercraft/computer/0");
        Files.createDirectories(disk);
        // What a player types at the computer.
        Files.writeString(disk.resolve("startup.lua"), "shell.run(\"" + (SidingDemo.PHOTO ? "railplan" : "mando") + "\")\n");
        if (level.getBlockEntity(at) instanceof ComputerBlockEntity be) {
            be.setComputerID(0);
            be.createServerComputer().turnOn();
        }
    }

    private static MonitorBlockEntity screen(ServerLevel level) {
        for (int y = 1; y <= HIGH; y++)
            for (int x = 0; x < WIDE; x++)
                if (level.getBlockEntity(computer.offset(x, y, 0)) instanceof MonitorBlockEntity be && be.getXIndex() == 0 && be.getYIndex() == 0)
                    return be;
        return null;
    }

    /** What the monitor shows, or what the computer says if the monitor shows nothing. */
    static String text(ServerLevel level) {
        MonitorBlockEntity screen = screen(level);
        if (screen == null || screen.getCachedServerMonitor() == null || screen.getCachedServerMonitor().getTerminal() == null)
            return "no monitor";
        var terminal = screen.getCachedServerMonitor().getTerminal();
        StringBuilder all = new StringBuilder(screen.getWidth() + "x" + screen.getHeight() + " blocks, " + terminal.getWidth() + "x" + terminal.getHeight() + "\n");
        for (int y = 0; y < terminal.getHeight(); y++)
            all.append(terminal.getLine(y).toString().replaceAll("[^ -~\\u00a0-\\u00ff]", "#").stripTrailing()).append('\n');
        return all.toString();
    }

    /** Touches the monitor where it says so, as the hand of a player does. */
    static boolean touch(ServerLevel level, String what) {
        MonitorBlockEntity screen = screen(level);
        if (screen == null || screen.getCachedServerMonitor() == null || screen.getCachedServerMonitor().getTerminal() == null
                || !(level.getBlockEntity(computer) instanceof ComputerBlockEntity be) || be.getServerComputer() == null)
            return false;
        var terminal = screen.getCachedServerMonitor().getTerminal();
        for (int y = 0; y < terminal.getHeight(); y++) {
            int x = terminal.getLine(y).toString().indexOf(what);
            if (x >= 0) {
                be.getServerComputer().queueEvent("monitor_touch", new Object[]{"top", x + 1, y + 1});
                return true;
            }
        }
        return false;
    }
}
