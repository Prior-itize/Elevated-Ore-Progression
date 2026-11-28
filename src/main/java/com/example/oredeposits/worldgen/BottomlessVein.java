package com.example.oredeposits.worldgen;

import com.example.oredeposits.deposit.BottomlessDepositBlock;
import com.example.oredeposits.deposit.BottomlessDepositBlock.Palette;
import com.example.oredeposits.mineral.Mineral;
import com.example.oredeposits.registry.ModBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A bottomless deposit and the vein under it. The vein runs straight down to the layer above the world's bottom
 * block, replacing solid rock and any bedrock on the way, so the deposit is never cut off by bedrock. The bottom
 * layer (y -64 in the overworld) is never touched, so nobody can reach the void through a vein. Caves, water and
 * lava the vein passes through are left alone.
 */
public final class BottomlessVein {
    private BottomlessVein() {}

    public static void place(WorldGenLevel level, BlockPos top, Mineral mineral, Palette source) {
        var block = (BottomlessDepositBlock) ModBlocks.BOTTOMLESS_DEPOSITS.get(mineral).get();
        int floor = level.getMinBuildHeight(); // the bottom layer stays as it is
        BlockPos.MutableBlockPos p = top.mutable();
        if (p.getY() <= floor)
            return;
        // the deposit itself shows where it came from (tuff trench, blackstone lava lake) unless it sits in bedrock
        Palette topPalette = level.getBlockState(p).is(Blocks.BEDROCK) ? Palette.BEDROCK : source;
        level.setBlock(p, block.withPalette(topPalette), Block.UPDATE_CLIENTS);
        for (p.move(0, -1, 0); p.getY() > floor; p.move(0, -1, 0)) {
            BlockState here = level.getBlockState(p);
            if (here.isAir() || !here.getFluidState().isEmpty() || !here.isSolid())
                continue;
            level.setBlock(p, block.withPalette(paletteFor(here, p.getY(), source)), Block.UPDATE_CLIENTS);
        }
    }

    private static Palette paletteFor(BlockState replaced, int y, Palette source) {
        if (replaced.is(Blocks.BEDROCK))
            return Palette.BEDROCK;
        if (replaced.is(Blocks.DEEPSLATE) || replaced.is(BlockTags.DEEPSLATE_ORE_REPLACEABLES) && y < 0)
            return Palette.DEEPSLATE;
        return source;
    }
}
