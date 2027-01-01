package io.github.prioritize.oredeposits.worldgen;

import org.jetbrains.annotations.Nullable;

import io.github.prioritize.oredeposits.Config;
import io.github.prioritize.oredeposits.mineral.Mineral;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Deposit clusters on cave floors, for biome classes marked {@code inCaves} (deep dark, dripstone, lush and sulfur
 * caves: redstone). Tries a few spots in the chunk and uses the first cave floor that lies in such a biome.
 */
public class CaveDepositFeature extends Feature<NoneFeatureConfiguration> {
    private static final int TRIES = 24;
    /** How far below the surface a spot must be, so nothing ends up in an open hillside hole. */
    private static final int ROOF = 10;

    public CaveDepositFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        if (level.getLevel().dimension() != Level.OVERWORLD || !Config.get(Config.CAVE_CLUSTERS))
            return false;
        WorldgenConfig cfg = WorldgenConfig.get();
        double roll = random.nextDouble();
        if (roll >= cfg.maxCaveChance() * cfg.chanceMultiplier())
            return false;
        ChunkPos chunk = new ChunkPos(context.origin());
        if (!DepositRolls.farFromSpawn(level.getLevel().getSharedSpawnPos(), chunk.getMiddleBlockX(), chunk.getMiddleBlockZ(),
                DepositRolls.MARGIN))
            return false;
        int bottom = level.getMinBuildHeight() + 6;
        for (int i = 0; i < TRIES; i++) {
            int x = chunk.getMinBlockX() + random.nextInt(16), z = chunk.getMinBlockZ() + random.nextInt(16);
            int top = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z) - ROOF;
            if (top <= bottom)
                continue;
            BlockPos floor = floorBelow(level, x, bottom + random.nextInt(top - bottom), z, 16);
            if (floor == null || floor.getY() < bottom)
                continue;
            WorldgenConfig.BiomeEntry entry = cfg.forCaveBiome(level.getBiome(floor.above()));
            if (entry == null || roll >= entry.clusterChance() * cfg.chanceMultiplier())
                continue;
            Mineral mineral = entry.pick(random);
            if (mineral != null && DepositClusterFeature.placeCaveCluster(level, random, mineral, floor, cfg.cluster()))
                return true;
        }
        return false;
    }

    /** The cave floor at or below an open block, or null if (x, y, z) isn't open or nothing solid is near. */
    @Nullable
    static BlockPos floorBelow(WorldGenLevel level, int x, int y, int z, int reach) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, y, z);
        if (!level.getBlockState(p).isAir())
            return null;
        for (int i = 0; i < reach; i++) {
            p.move(0, -1, 0);
            var state = level.getBlockState(p);
            if (!state.getFluidState().isEmpty())
                return null;
            if (state.isSolid())
                return p.immutable();
        }
        return null;
    }
}
