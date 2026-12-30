package com.clau.catenary.test;

import com.clau.catenary.PowerGridCatenary;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.patryk3211.powergrid.electricity.base.IElectric;
import org.patryk3211.powergrid.electricity.base.ITerminalPlacement;

import java.util.ArrayList;
import java.util.List;

/**
 * Every terminal of every block of the mod has to be reachable with a wire: the player clicks the block, and the point
 * the click lands on has to be inside that terminal. A terminal sunk in the block, even by half a pixel, cannot be
 * wired at all.
 */
@GameTestHolder(PowerGridCatenary.ID)
@PrefixGameTestTemplate(false)
public class ReachTests {
    @GameTest(template = "line", timeoutTicks = 100)
    public static void everyTerminalCanBeClicked(GameTestHelper t) {
        var level = t.getLevel();
        BlockPos pos = t.absolutePos(new BlockPos(8, 6, 8));
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-3, -3, -3), pos.offset(3, 3, 3)))
            level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        List<String> unreachable = new ArrayList<>();
        int checked = 0;
        for (Block block : BuiltInRegistries.BLOCK) {
            if (!BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals(PowerGridCatenary.ID) || !(block instanceof IElectric electric))
                continue;
            for (BlockState state : turns(block)) {
                level.setBlock(pos, state, Block.UPDATE_CLIENTS);
                for (int i = 0; i < electric.terminalCount(); i++) {
                    ITerminalPlacement terminal = electric.terminal(state, i);
                    if (terminal == null)
                        continue;
                    checked++;
                    if (!reachable(t, pos, state, electric, i, terminal))
                        unreachable.add(BuiltInRegistries.BLOCK.getKey(block).getPath() + " " + facing(state) + " #" + i);
                }
            }
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        if (!unreachable.isEmpty())
            t.fail(unreachable.size() + " of " + checked + " terminals cannot be clicked: " + String.join(", ", unreachable));
        System.out.println("REACH all " + checked + " terminals can be clicked");
        t.succeed();
    }

    /** From all round, on a sphere about the terminal, a ray to its middle: one has to land on it. */
    private static boolean reachable(GameTestHelper t, BlockPos pos, BlockState state, IElectric electric, int index, ITerminalPlacement terminal) {
        Vec3 target = Vec3.atLowerCornerOf(pos).add(terminal.getOrigin());
        int steps = 12;
        for (int a = 0; a <= steps; a++) {
            double polar = Math.PI * a / steps;
            int around = Math.max(1, (int) Math.round(2 * steps * Math.sin(polar)));
            for (int b = 0; b < around; b++) {
                double azimuth = 2 * Math.PI * b / around;
                Vec3 from = target.add(Math.sin(polar) * Math.cos(azimuth) * 2.5, Math.cos(polar) * 2.5, Math.sin(polar) * Math.sin(azimuth) * 2.5);
                Vec3 to = target.add(target.subtract(from).scale(0.2));
                BlockHitResult hit = t.getLevel().clip(new ClipContext(from, to, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, CollisionContext.empty()));
                if (hit.getType() != HitResult.Type.BLOCK || !hit.getBlockPos().equals(pos))
                    continue;
                Vec3 local = hit.getLocation().subtract(pos.getX(), pos.getY(), pos.getZ());
                if (electric.terminalIndexAt(state, local) == index)
                    return true;
            }
        }
        return false;
    }

    /** Each way the block can look, with its other properties as they come. */
    private static List<BlockState> turns(Block block) {
        List<BlockState> states = new ArrayList<>();
        BlockState plain = block.defaultBlockState();
        for (BlockState state : block.getStateDefinition().getPossibleStates()) {
            boolean turnOnly = true;
            for (Property<?> property : state.getProperties())
                if (!(property instanceof DirectionProperty) && !state.getValue(property).equals(plain.getValue(property)))
                    turnOnly = false;
            if (turnOnly)
                states.add(state);
        }
        return states;
    }

    private static String facing(BlockState state) {
        StringBuilder text = new StringBuilder();
        for (Property<?> property : state.getProperties())
            if (property instanceof DirectionProperty)
                text.append(state.getValue(property));
        return text.toString();
    }
}
