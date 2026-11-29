package io.github.prioritize.oredeposits.worldgen;

import io.github.prioritize.oredeposits.deposit.BottomlessDepositBlock;
import io.github.prioritize.oredeposits.deposit.BottomlessDepositBlock.Palette;
import io.github.prioritize.oredeposits.mineral.Mineral;
import io.github.prioritize.oredeposits.registry.ModBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * Places a bottomless deposit block. If the spot is bedrock (lava lakes near the bottom of the world often sit on
 * the bedrock layer) the deposit replaces it instead of being skipped or left as bedrock, using the bedrock palette.
 * The world's bottom layer (y -64 in the overworld) is never replaced, so nobody can reach the void.
 */
public final class BottomlessPlacer {
    private BottomlessPlacer() {}

    /** Returns false if {@code pos} is the bottom layer or below. */
    public static boolean place(WorldGenLevel level, BlockPos pos, Mineral mineral, Palette source) {
        if (pos.getY() <= level.getMinBuildHeight())
            return false;
        var block = (BottomlessDepositBlock) ModBlocks.BOTTOMLESS_DEPOSITS.get(mineral).get();
        Palette palette = level.getBlockState(pos).is(Blocks.BEDROCK) ? Palette.BEDROCK : source;
        level.setBlock(pos, block.withPalette(palette), Block.UPDATE_CLIENTS);
        return true;
    }
}
