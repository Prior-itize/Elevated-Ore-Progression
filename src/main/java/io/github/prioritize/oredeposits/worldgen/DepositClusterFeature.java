package io.github.prioritize.oredeposits.worldgen;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import io.github.prioritize.oredeposits.OreDepositsMod;
import io.github.prioritize.oredeposits.deposit.DepositBlockEntity;
import io.github.prioritize.oredeposits.deposit.DepositTier;
import io.github.prioritize.oredeposits.mineral.Mineral;
import io.github.prioritize.oredeposits.registry.ModBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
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
 * deposit block. Which ore, and how often, comes from the biome classes in {@link WorldgenConfig} through
 * {@link DepositRolls}. Runs once per chunk in every overworld biome; biomes in no class get nothing.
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
        ChunkPos chunk = new ChunkPos(context.origin());
        // The roll comes from the seed, not from this feature's random, so oil fields and ores use the same one.
        DepositRolls.Roll roll = DepositRolls.at(level.getLevel(), chunk.x, chunk.z);
        if (roll == null || roll.oil())
            return false;
        return placeCluster(level, random, roll.mineral(), chunk.getMiddleBlockX(), chunk.getMiddleBlockZ(),
                WorldgenConfig.get().cluster());
    }

    /** Places a surface cluster around (cx, cz). Public so game tests and commands can force one. */
    public static boolean placeCluster(WorldGenLevel level, RandomSource random, Mineral mineral, int cx, int cz,
                                       WorldgenConfig.Cluster cluster) {
        return place(level, random, mineral, cx, cz, cluster, Site.SURFACE, (x, z) -> surface(level, x, z));
    }

    /** Places a cluster on a cave floor; the smaller deposits go on floor near the height of the big one. */
    public static boolean placeCaveCluster(WorldGenLevel level, RandomSource random, Mineral mineral, BlockPos floor,
                                           WorldgenConfig.Cluster cluster) {
        int cx = floor.getX(), cz = floor.getZ();
        // Spots can be anywhere in the chunk, so keep the cluster's reach inside the 3x3 chunks a feature may edit.
        ChunkPos chunk = new ChunkPos(floor);
        return place(level, random, mineral, cx, cz, cluster, Site.CAVE, (x, z) -> {
            if (Math.abs(x - chunk.getMiddleBlockX()) > 18 || Math.abs(z - chunk.getMiddleBlockZ()) > 18)
                return null;
            for (int y = floor.getY() + 5; y > floor.getY() - 5; y--) {
                BlockPos found = CaveDepositFeature.floorBelow(level, x, y, z, 8);
                if (found != null)
                    return found;
            }
            return null;
        });
    }

    private enum Site { SURFACE, CAVE }

    private interface Ground {
        @Nullable
        BlockPos at(int x, int z);
    }

    private static boolean place(WorldGenLevel level, RandomSource random, Mineral mineral, int cx, int cz,
                                 WorldgenConfig.Cluster cluster, Site site, Ground ground) {
        BlockState deposit = ModBlocks.DEPOSITS.get(mineral).get().defaultBlockState();
        List<int[]> craters = new ArrayList<>(); // x, z, radius

        int bigRadius = site == Site.CAVE ? 3 + random.nextInt(2) : 4 + random.nextInt(2);
        boolean placed = placeDeposit(level, random, deposit, ground.at(cx, cz), bigRadius,
                tier(cluster.centreTiers(), random, DepositTier.LARGE), site);
        if (!placed && site == Site.CAVE)
            return false; // try another spot instead of leaving only small ones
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
                boolean ok = placeDeposit(level, random, deposit, ground.at(x, z), radius,
                        tier(cluster.satelliteTiers(), random, DepositTier.SMALL), site);
                if (!ok && site == Site.CAVE)
                    continue; // cave floors are patchy: try another angle
                craters.add(new int[] {x, z, radius});
                placed |= ok;
                break;
            }
        }
        return placed;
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
    private static boolean placeDeposit(WorldGenLevel level, RandomSource random, BlockState deposit,
                                        @Nullable BlockPos surface, int radius, @Nullable DepositTier tier, Site site) {
        if (surface == null || !isGround(level.getBlockState(surface), site))
            return false;
        if (nearFluid(level, surface, radius + 2))
            return false; // a crater next to water or lava would flood
        BlockPos floorCentre = carveCrater(level, random, surface, radius, site);
        if (floorCentre == null || !isGround(level.getBlockState(floorCentre), site))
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
    private static BlockPos carveCrater(WorldGenLevel level, RandomSource random, BlockPos surface, int radius, Site site) {
        BlockPos floorCentre = null;
        for (int dx = -radius - 1; dx <= radius + 1; dx++) {
            for (int dz = -radius - 1; dz <= radius + 1; dz++) {
                double dist = Math.sqrt(dx * dx + dz * dz);
                if (dist > radius + 1)
                    continue;
                int x = surface.getX() + dx, z = surface.getZ() + dz;
                // Find the ground within a couple of blocks of the centre height, so slopes don't get odd pits.
                // (Scanned by hand: WG heightmaps aren't kept on finished chunks, e.g. for /place feature.)
                BlockPos topPos = findGround(level, x, z, surface.getY(), site);
                if (topPos == null)
                    continue;

                if (dist > radius) {
                    // Rim: a broken ring of gravel set flush into the ground around the crater.
                    if (random.nextFloat() < 0.6f && isSolidBelow(level, topPos)) {
                        level.setBlock(topPos, rimBlock(random, site), Block.UPDATE_CLIENTS);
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
                level.setBlock(floor, floorBlock(random, site), Block.UPDATE_CLIENTS);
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

    private static BlockPos findGround(WorldGenLevel level, int x, int z, int centreY, Site site) {
        for (int y = centreY + 2; y >= centreY - 2; y--) {
            BlockPos p = new BlockPos(x, y, z);
            BlockState s = level.getBlockState(p);
            if (s.isAir() || !s.getFluidState().isEmpty() || !s.isSolid())
                continue;
            return isGround(s, site) && !level.getBlockState(p.above()).isSolid() ? p : null;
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

    private static BlockState floorBlock(RandomSource random, Site site) {
        float r = random.nextFloat();
        if (site == Site.CAVE)
            return (r < 0.45f ? Blocks.GRAVEL : r < 0.8f ? Blocks.TUFF : Blocks.COBBLED_DEEPSLATE).defaultBlockState();
        if (r < 0.65f) return Blocks.GRAVEL.defaultBlockState();
        if (r < 0.85f) return Blocks.COARSE_DIRT.defaultBlockState();
        return Blocks.TUFF.defaultBlockState();
    }

    private static BlockState rimBlock(RandomSource random, Site site) {
        if (site == Site.CAVE)
            return (random.nextFloat() < 0.6f ? Blocks.GRAVEL : Blocks.TUFF).defaultBlockState();
        return random.nextFloat() < 0.75f ? Blocks.GRAVEL.defaultBlockState() : Blocks.COARSE_DIRT.defaultBlockState();
    }

    private static final TagKey<Block> CAVE_GROUND = TagKey.create(Registries.BLOCK, OreDepositsMod.id("cave_deposit_ground"));

    private static boolean isGround(BlockState state, Site site) {
        if (site == Site.CAVE && state.is(CAVE_GROUND))
            return true;
        return state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(BlockTags.DIRT) || state.is(BlockTags.SAND)
                || state.is(BlockTags.TERRACOTTA) || state.is(Blocks.GRAVEL) || state.is(Blocks.COARSE_DIRT) || state.is(Blocks.TUFF)
                || state.is(Blocks.SANDSTONE) || state.is(Blocks.RED_SANDSTONE)
                || state.is(BlockTags.SNOW);
    }
}
