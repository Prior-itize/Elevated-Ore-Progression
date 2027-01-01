package io.github.prioritize.oredeposits.worldgen;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

import io.github.prioritize.oredeposits.mineral.Mineral;
import io.github.prioritize.oredeposits.deposit.BottomlessDepositBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.material.FluidState;

/**
 * Bottomless deposits under cave lava lakes. In a few chunks (config chance) this looks for a lava lake underground,
 * counts its connected lava source blocks, and if there are at least {@code minLavaBlocks} it turns one stone block
 * of the lake bed, near the middle of the lake, into a bottomless deposit. To drill it you have to deal with the
 * lava first.
 */
public class LavaPoolDepositFeature extends Feature<NoneFeatureConfiguration> {
    /** How far the lake count may reach from the chunk centre; stays inside the 3x3 chunks a feature may read. */
    private static final int REACH = 22;
    private static final int MAX_COUNT = 2048;

    public LavaPoolDepositFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        if (context.level().getLevel().dimension() != Level.OVERWORLD)
            return false; // added to every biome so custom world types (Archipelago World) are covered; overworld only
        if (!io.github.prioritize.oredeposits.Config.get(io.github.prioritize.oredeposits.Config.LAVA_LAKE_DEPOSITS))
            return false;
        WorldgenConfig.LavaPools cfg = WorldgenConfig.get().lavaPools();
        if (cfg.ores().isEmpty() || random.nextDouble() >= cfg.chancePerChunk())
            return false;
        ChunkPos chunk = new ChunkPos(context.origin());
        if (!DepositRolls.farFromSpawn(level.getLevel().getSharedSpawnPos(), chunk.getMiddleBlockX(), chunk.getMiddleBlockZ(), DepositRolls.MARGIN))
            return false;
        int minY = Math.max(cfg.minY(), level.getMinBuildHeight() + 1);
        int maxY = Math.min(cfg.maxY(), level.getMaxBuildHeight() - 1);

        // Find the surface of a lava lake: a lava source with something that isn't lava above it.
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        Set<BlockPos> tried = new HashSet<>();
        int ox = random.nextInt(2), oz = random.nextInt(2);
        for (int dx = ox; dx < 16; dx += 2) {
            for (int dz = oz; dz < 16; dz += 2) {
                int x = chunk.getMinBlockX() + dx, z = chunk.getMinBlockZ() + dz;
                for (int y = maxY; y >= minY; y--) {
                    p.set(x, y, z);
                    if (isLavaSource(level.getFluidState(p)) && !level.getFluidState(p.above()).is(FluidTags.LAVA)) {
                        if (tried.contains(p))
                            break; // part of a lake already counted
                        if (tryLake(level, random, p.immutable(), chunk, cfg, tried))
                            return true;
                        y -= 8; // skip the rest of this lake's depth
                    }
                }
            }
        }
        return false;
    }

    private static boolean tryLake(WorldGenLevel level, RandomSource random, BlockPos start, ChunkPos chunk,
                                   WorldgenConfig.LavaPools cfg, Set<BlockPos> tried) {
        int cx = chunk.getMiddleBlockX(), cz = chunk.getMiddleBlockZ();
        Set<BlockPos> lava = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(start);
        long sx = 0, sz = 0;
        while (!queue.isEmpty() && lava.size() < MAX_COUNT) {
            BlockPos pos = queue.poll();
            if (lava.contains(pos) || Math.abs(pos.getX() - cx) > REACH || Math.abs(pos.getZ() - cz) > REACH
                    || Math.abs(pos.getY() - start.getY()) > 12 || !isLavaSource(level.getFluidState(pos)))
                continue;
            lava.add(pos);
            sx += pos.getX();
            sz += pos.getZ();
            for (Direction d : Direction.values())
                queue.add(pos.relative(d));
        }
        tried.addAll(lava);
        if (lava.size() < cfg.minLavaBlocks())
            return false;

        // The lake bed under the lava column nearest the lake's middle, as long as that is inside this chunk.
        double mx = (double) sx / lava.size(), mz = (double) sz / lava.size();
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (BlockPos pos : lava) {
            if (!chunk.equals(new ChunkPos(pos)))
                continue;
            BlockPos below = pos.below();
            if (!isBed(level.getBlockState(below)) || below.getY() <= level.getMinBuildHeight())
                continue;
            double d = (pos.getX() - mx) * (pos.getX() - mx) + (pos.getZ() - mz) * (pos.getZ() - mz);
            if (d < bestDist) {
                bestDist = d;
                best = below;
            }
        }
        if (best == null)
            return false;
        Mineral mineral = WorldgenConfig.pickWeighted(cfg.ores(), random);
        if (mineral == null)
            return false;
        return BottomlessPlacer.place(level, best, mineral, BottomlessDepositBlock.Palette.BLACKSTONE);
    }

    private static boolean isLavaSource(FluidState fluid) {
        return fluid.is(FluidTags.LAVA) && fluid.isSource();
    }

    private static boolean isBed(BlockState state) {
        return state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(BlockTags.DIRT) || state.is(BlockTags.SAND)
                || state.is(net.minecraft.world.level.block.Blocks.GRAVEL)
                || state.is(net.minecraft.world.level.block.Blocks.BEDROCK); // not the bottom layer: checked by the caller
    }
}
