package io.github.prioritize.oredeposits.worldgen;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import io.github.prioritize.oredeposits.deposit.DepositBlockEntity;
import io.github.prioritize.oredeposits.deposit.DepositTier;
import io.github.prioritize.oredeposits.mineral.Mineral;
import io.github.prioritize.oredeposits.registry.ModBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Places a cluster of finite deposits: one big deposit (Large or GIGANTIC) in a wide vent crater at the chunk centre,
 * with a few smaller deposits (Small or Moderate) in their own small craters around it. Each crater holds exactly one
 * deposit block. Which ore, and how often, comes from the per-biome table in {@link WorldgenConfig}, looked up at the
 * cluster centre. Runs once per chunk in every overworld biome; biomes without a table row get nothing.
 * Everything stays within 22 blocks of the chunk centre, inside the 3x3 chunks a feature may edit.
 */
public class DepositClusterFeature extends Feature<NoneFeatureConfiguration> {

    public DepositClusterFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        if (context.level().getLevel().dimension() != Level.OVERWORLD)
            return false; // added to every biome so custom world types (Archipelago World) are covered; overworld only
        if (!io.github.prioritize.oredeposits.Config.get(io.github.prioritize.oredeposits.Config.SURFACE_CLUSTERS))
            return false;
        WorldgenConfig cfg = WorldgenConfig.get();
        ChunkPos chunk = new ChunkPos(context.origin());
        int cx = chunk.getMiddleBlockX(), cz = chunk.getMiddleBlockZ();

        BlockPos centreSurface = surface(level, cx, cz);
        WorldgenConfig.BiomeEntry entry = cfg.forBiome(level.getBiome(centreSurface));
        if (entry == null || entry.ores().isEmpty())
            return false;
        if (random.nextDouble() >= entry.clusterChance() * cfg.chanceMultiplier())
            return false;
        Mineral mineral = entry.pick(random);
        if (mineral == null)
            return false;
        return placeCluster(level, random, mineral, cx, cz, cfg.cluster());
    }

    /** Places a cluster around (cx, cz). Public so game tests and commands can force one. */
    public static boolean placeCluster(WorldGenLevel level, RandomSource random, Mineral mineral, int cx, int cz,
                                       WorldgenConfig.Cluster cluster) {
        BlockState deposit = ModBlocks.DEPOSITS.get(mineral).get().defaultBlockState();
        List<int[]> craters = new ArrayList<>(); // x, z, radius
        int placed = 0;

        int bigRadius = 4 + random.nextInt(2);
        if (placeDeposit(level, random, deposit, surface(level, cx, cz), bigRadius, tier(cluster.centreTiers(), random, DepositTier.LARGE)))
            placed++;
        craters.add(new int[] {cx, cz, bigRadius});

        int satellites = cluster.satellitesMin() + random.nextInt(cluster.satellitesMax() - cluster.satellitesMin() + 1);
        double start = random.nextDouble() * Math.PI * 2;
        for (int i = 0; i < satellites; i++) {
            int radius = 2 + random.nextInt(2);
            for (int attempt = 0; attempt < 4; attempt++) {
                double angle = start + i * Math.PI * 2 / satellites + (random.nextDouble() - 0.5) * 0.9;
                int dist = Mth.nextInt(random, cluster.spreadMin(), cluster.spreadMax());
                int x = cx + (int) Math.round(Math.cos(angle) * dist);
                int z = cz + (int) Math.round(Math.sin(angle) * dist);
                if (overlaps(craters, x, z, radius))
                    continue;
                craters.add(new int[] {x, z, radius});
                if (placeDeposit(level, random, deposit, surface(level, x, z), radius,
                        tier(cluster.satelliteTiers(), random, DepositTier.SMALL)))
                    placed++;
                break;
            }
        }
        return placed > 0;
    }

    private static boolean overlaps(List<int[]> craters, int x, int z, int radius) {
        for (int[] c : craters) {
            int dx = c[0] - x, dz = c[1] - z;
            int min = c[2] + radius + 3;
            if (dx * dx + dz * dz < min * min)
                return true;
        }
        return false;
    }

    private static DepositTier tier(java.util.Map<DepositTier, Double> weights, RandomSource random, DepositTier fallback) {
        DepositTier t = WorldgenConfig.pickWeighted(weights, random);
        return t != null ? t : fallback;
    }

    /** The top block of the column (before trees, during worldgen). */
    static BlockPos surface(WorldGenLevel level, int x, int z) {
        return new BlockPos(x, level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z) - 1, z);
    }

    /** Carves one crater at {@code surface} and puts a single deposit block in the middle of its floor. */
    static boolean placeDeposit(WorldGenLevel level, RandomSource random, BlockState deposit, BlockPos surface,
                                int radius, @Nullable DepositTier tier) {
        if (!isGround(level.getBlockState(surface)))
            return false;
        if (nearFluid(level, surface, radius + 2))
            return false; // a crater next to water or lava would flood
        BlockPos floorCentre = carveCrater(level, random, surface, radius);
        if (floorCentre == null || !isGround(level.getBlockState(floorCentre)))
            return false;
        level.setBlock(floorCentre, deposit, Block.UPDATE_CLIENTS);
        if (tier != null && level.getBlockEntity(floorCentre) instanceof DepositBlockEntity be)
            be.presetTier(tier);
        return true;
    }

    /**
     * Lowers the ground in a circle around {@code surface} and lines it with gravel, then adds a loose gravel rim.
     * Columns over water, caves or steep drops are left alone so the crater never opens a hole.
     * @return the floor block at the centre, or null if the centre can't be carved
     */
    @Nullable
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

    static boolean isGround(BlockState state) {
        return state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(BlockTags.DIRT) || state.is(BlockTags.SAND)
                || state.is(BlockTags.TERRACOTTA) || state.is(Blocks.GRAVEL) || state.is(Blocks.COARSE_DIRT) || state.is(Blocks.TUFF)
                || state.is(Blocks.SANDSTONE) || state.is(Blocks.RED_SANDSTONE)
                || state.is(BlockTags.SNOW);
    }
}
