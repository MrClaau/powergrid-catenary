package com.clau.catenary.light;

import com.clau.catenary.PowerGridCatenary;
import com.mojang.logging.LogUtils;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.state.BlockState;

import org.slf4j.Logger;

import java.util.function.ToIntFunction;

/** Passes the lit lights off as a block of the same colour that the shader pack does know. */
public final class ShaderLights {
    private static final Logger LOGGER = LogUtils.getLogger();

    private ShaderLights() {
    }

    /** @param listed number that the pack gives to a block by its name, or -1. The block need not be installed. */
    public static void add(ToIntFunction<String> listed, Object2IntMap<BlockState> numbers) {
        for (LightColor color : LightColor.values()) {
            int number = number(color, listed, numbers);
            LOGGER.debug("The shader pack draws {} lights as its block {}", color, number);
            if (number < 0)
                continue;
            for (Block block : new Block[]{PowerGridCatenary.MARKER_LIGHT.get(), PowerGridCatenary.HEADLIGHT.get()})
                for (BlockState state : block.getStateDefinition().getPossibleStates())
                    if (state.getValue(TrainLightBlock.COLOR) == color && state.getValue(TrainLightBlock.GLOW) > 0)
                        numbers.putIfAbsent(state, number);
        }
    }

    private static int number(LightColor color, ToIntFunction<String> listed, Object2IntMap<BlockState> numbers) {
        if (color == LightColor.WARM)
            return numbers.getOrDefault(Blocks.REDSTONE_LAMP.defaultBlockState().setValue(RedstoneLampBlock.LIT, true), -1);
        // Euphoria Patches has a group of plain lights for each colour. Other packs at least know candles.
        int number = listed.applyAsInt("blockus:" + color.getSerializedName() + "_redstone_lamp_lit");
        return number >= 0 ? number : numbers.getOrDefault(candle(color).defaultBlockState().setValue(CandleBlock.LIT, true), -1);
    }

    private static Block candle(LightColor color) {
        return switch (color) {
            case WHITE -> Blocks.WHITE_CANDLE;
            case WARM -> Blocks.YELLOW_CANDLE;
            case ORANGE -> Blocks.ORANGE_CANDLE;
            case RED -> Blocks.RED_CANDLE;
            case GREEN -> Blocks.GREEN_CANDLE;
            case BLUE -> Blocks.BLUE_CANDLE;
            case PURPLE -> Blocks.PURPLE_CANDLE;
        };
    }
}
