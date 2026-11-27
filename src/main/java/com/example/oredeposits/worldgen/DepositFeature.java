package com.example.oredeposits.worldgen;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Queue;
import java.util.Set;

import com.example.oredeposits.Config;
import com.example.oredeposits.deposit.DepositBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;

/**
 * Places a deposit in a small vent crater at the placed position (the placed feature puts the origin on the surface
 * heightmap): a shallow gravel-lined bowl with a loose gravel rim, and a patch of deposit blocks in the middle of the
 * floor. The crater is only a landmark; extraction is still drill-only.
 */
public class DepositFeature extends Feature<DepositFeatureConfig> {

    public DepositFeature() {
        super(DepositFeatureConfig.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<DepositFeatureConfig> context) {
        DepositFeatureConfig config = context.config();
        RandomSource random = context.random();
        WorldGenLevel level = context.level();

        double multiplier = 1.0;
        if (config.finiteState().getBlock() instanceof DepositBlock deposit)
            multiplier = Config.SPAWN_MULTIPLIERS.get(deposit.mineral()).get();
        if (random.nextFloat() >= Math.min(1.0, config.chance() * multiplier))
            return false;

        BlockPos surface = context.origin().below();
        if (!isGround(level.getBlockState(surface)))
            return false;

        // 1. Carve a shallow vent crater: about 2 deep in the middle, 1 deep towards the edge, lined with gravel,
        //    with a broken gravel rim around it. The deposit sits on the crater floor in the centre.
        int radius = 3 + random.nextInt(2);
        if (nearFluid(level, surface, radius + 2))
            return false; // a crater next to water or lava would flood
        BlockPos floorCentre = carveCrater(level, random, surface, radius);
        if (floorCentre == null)
            return false;

        // 2. Grow the deposit patch from the crater floor, sideways and down only, so its top stays exposed.
        BlockState state = random.nextFloat() < config.bottomlessChance() ? config.bottomlessState() : config.finiteState();
        int size = config.minSize() + random.nextInt(Math.max(1, config.maxSize() - config.minSize() + 1));
        BlockPos start = floorCentre;

        Set<BlockPos> placed = new HashSet<>();
        Queue<BlockPos> frontier = new ArrayDeque<>();
        frontier.add(start);
        while (!frontier.isEmpty() && placed.size() < size) {
            BlockPos pos = frontier.poll();
            if (placed.contains(pos) || !isGround(level.getBlockState(pos)))
                continue;
            if (pos.distManhattan(start) > 3 || pos.getY() > start.getY())
                continue;
            level.setBlock(pos, state, Block.UPDATE_CLIENTS);
            placed.add(pos);
            for (Direction d : Direction.allShuffled(random))
                if (d != Direction.UP)
                    frontier.add(pos.relative(d));
        }
        return !placed.isEmpty();
    }

    /**
     * Lowers the ground in a circle around {@code surface} and lines it with gravel, then adds a loose gravel rim.
     * Columns over water, caves or steep drops are left alone so the crater never opens a hole.
     * @return the floor block at the centre, or null if the centre can't be carved
     */
    private static BlockPos carveCrater(WorldGenLevel level, RandomSource random, BlockPos surface, int radius) {
        BlockPos floorCentre = null;
        for (int dx = -radius - 1; dx <= radius + 1; dx++) {
            for (int dz = -radius - 1; dz <= radius + 1; dz++) {
                double dist = Math.sqrt(dx * dx + dz * dz);
                if (dist > radius + 1)
                    continue;
                int x = surface.getX() + dx, z = surface.getZ() + dz;
                // Find the ground within a couple of blocks of the centre height, so slopes don't get odd pits.
                // (Scanned by hand: WG heightmaps aren't kept on finished chunks, e.g. for /place feature.)
                BlockPos topPos = findGround(level, x, z, surface.getY());
                if (topPos == null)
                    continue;

                if (dist > radius) {
                    // Rim: a broken ring of gravel set flush into the ground around the crater.
                    if (random.nextFloat() < 0.6f && isSolidBelow(level, topPos)) {
                        level.setBlock(topPos, rimBlock(random), Block.UPDATE_CLIENTS);
                        clearAbove(level, topPos);
                    }
                    continue;
                }

                int depth = dist <= radius * 0.5 ? 2 : 1;
                BlockPos floor = topPos.below(depth);
                if (!isSolidBelow(level, floor))
                    continue;
                for (int i = 0; i < depth; i++)
                    level.setBlock(topPos.below(i), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                clearAbove(level, topPos);
                level.setBlock(floor, floorBlock(random), Block.UPDATE_CLIENTS);
                if (dx == 0 && dz == 0)
                    floorCentre = floor;
            }
        }
        return floorCentre;
    }

    private static boolean nearFluid(WorldGenLevel level, BlockPos surface, int range) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = -range; dx <= range; dx++)
            for (int dz = -range; dz <= range; dz++)
                for (int dy = -3; dy <= 2; dy++)
                    if (!level.getFluidState(p.set(surface.getX() + dx, surface.getY() + dy, surface.getZ() + dz)).isEmpty())
                        return true;
        return false;
    }

    private static BlockPos findGround(WorldGenLevel level, int x, int z, int centreY) {
        for (int y = centreY + 2; y >= centreY - 2; y--) {
            BlockPos p = new BlockPos(x, y, z);
            BlockState s = level.getBlockState(p);
            if (s.isAir() || !s.getFluidState().isEmpty() || !s.isSolid())
                continue;
            return isGround(s) && !level.getBlockState(p.above()).isSolid() ? p : null;
        }
        return null;
    }

    private static boolean isSolidBelow(WorldGenLevel level, BlockPos floor) {
        return level.getFluidState(floor).isEmpty() && level.getBlockState(floor.below()).isSolid();
    }

    /** Removes snow layers, grass and other non-solid decoration left floating over a carved column. */
    private static void clearAbove(WorldGenLevel level, BlockPos topPos) {
        for (int i = 1; i <= 2; i++) {
            BlockPos p = topPos.above(i);
            BlockState s = level.getBlockState(p);
            if (!s.isAir() && !s.isSolid() && s.getFluidState().isEmpty())
                level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private static BlockState floorBlock(RandomSource random) {
        float r = random.nextFloat();
        if (r < 0.65f) return Blocks.GRAVEL.defaultBlockState();
        if (r < 0.85f) return Blocks.COARSE_DIRT.defaultBlockState();
        return Blocks.TUFF.defaultBlockState();
    }

    private static BlockState rimBlock(RandomSource random) {
        return random.nextFloat() < 0.75f ? Blocks.GRAVEL.defaultBlockState() : Blocks.COARSE_DIRT.defaultBlockState();
    }

    private static boolean isGround(BlockState state) {
        return state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(BlockTags.DIRT) || state.is(BlockTags.SAND)
                || state.is(BlockTags.TERRACOTTA) || state.is(Blocks.GRAVEL) || state.is(Blocks.COARSE_DIRT) || state.is(Blocks.TUFF)
                || state.is(net.minecraft.world.level.block.Blocks.SANDSTONE)
                || state.is(net.minecraft.world.level.block.Blocks.RED_SANDSTONE)
                || state.is(BlockTags.SNOW);
    }
}
