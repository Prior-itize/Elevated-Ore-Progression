package io.github.prioritize.oredeposits.worldgen;

import java.util.Optional;

import org.jetbrains.annotations.Nullable;

import io.github.prioritize.oredeposits.compat.OilCompat;
import io.github.prioritize.oredeposits.mineral.Mineral;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/**
 * Decides, from the seed alone, which chunks start a surface cluster and what it is made of: a mineral, or oil when
 * Create: Diesel Generators is installed. Ore clusters and oil fields ask the same question, so they share the biome
 * classes, the chances and the empty ring around spawn, and a chunk never rolls both. Nothing here loads chunks.
 */
public final class DepositRolls {
    /** What a chunk rolled. {@code mineral} is null for oil. */
    public record Roll(@Nullable Mineral mineral, boolean bottomlessOil) {
        public boolean oil() {
            return mineral == null;
        }
    }

    /** Clusters and trenches reach this far from their middle; keeps every part of them outside the spawn ring. */
    public static final int MARGIN = 32;

    private static final int CACHE_MAX = 100_000;
    private static final Long2ObjectOpenHashMap<Optional<Roll>> CACHE = new Long2ObjectOpenHashMap<>();
    private static long cacheSeed, cacheSpawn;

    private DepositRolls() {}

    /** Forget cached rolls. Called when the worldgen config loads and when a server stops. */
    public static void clearCache() {
        synchronized (CACHE) {
            CACHE.clear();
        }
    }

    /** What the cluster starting in this chunk is, or null if none does. Overworld only. */
    @Nullable
    public static Roll at(ServerLevel level, int chunkX, int chunkZ) {
        WorldgenConfig cfg = WorldgenConfig.get();
        long seed = level.getSeed();
        double u = unit(seed, chunkX, chunkZ, 1);
        if (u >= cfg.maxSurfaceChance() * cfg.chanceMultiplier())
            return null; // most chunks stop here, before the slower biome lookup
        int x = (chunkX << 4) + 8, z = (chunkZ << 4) + 8;
        if (!farFromSpawn(level.getSharedSpawnPos(), x, z, MARGIN))
            return null;
        long key = ChunkPos.asLong(chunkX, chunkZ), spawn = level.getSharedSpawnPos().asLong();
        synchronized (CACHE) {
            if (cacheSeed != seed || cacheSpawn != spawn || CACHE.size() > CACHE_MAX) {
                CACHE.clear();
                cacheSeed = seed;
                cacheSpawn = spawn;
            }
            Optional<Roll> cached = CACHE.get(key);
            if (cached != null)
                return cached.orElse(null);
        }
        Roll roll = roll(cfg, cfg.forBiome(surfaceBiome(level, x, z)), u, unit(seed, chunkX, chunkZ, 2), OilCompat.active());
        synchronized (CACHE) {
            CACHE.put(key, Optional.ofNullable(roll));
        }
        return roll;
    }

    /** The roll for a table row, given two uniform values. Without oil, a row's other ores share its part. */
    @Nullable
    public static Roll roll(WorldgenConfig cfg, @Nullable WorldgenConfig.BiomeEntry entry, double chance, double pick,
                            boolean withOil) {
        if (entry == null || chance >= entry.clusterChance() * cfg.chanceMultiplier())
            return null;
        double oil = withOil ? entry.oil() : 0, total = oil;
        for (double w : entry.ores().values())
            total += w;
        if (total <= 0)
            return null;
        double r = pick * total - oil;
        if (r < 0)
            return new Roll(null, entry.bottomlessOil());
        Mineral last = null;
        for (var e : entry.ores().entrySet()) {
            last = e.getKey();
            r -= e.getValue();
            if (r < 0)
                break;
        }
        return last == null ? null : new Roll(last, false);
    }

    /** The surface biome of a column, read from the biome noise near the top of the world so it needs no chunk. */
    public static Holder<Biome> surfaceBiome(ServerLevel level, int x, int z) {
        var source = level.getChunkSource();
        return source.getGenerator().getBiomeSource().getNoiseBiome(QuartPos.fromBlock(x),
                QuartPos.fromBlock(level.getMaxBuildHeight() - 1), QuartPos.fromBlock(z), source.randomState().sampler());
    }

    /** Whether a spot is at least the configured distance (plus {@code margin}) from world spawn, ignoring height. */
    public static boolean farFromSpawn(BlockPos spawn, int x, int z, int margin) {
        int min = WorldgenConfig.get().minDistanceFromSpawn();
        if (min <= 0)
            return true;
        double dx = (double) x - spawn.getX(), dz = (double) z - spawn.getZ(), r = (double) min + margin;
        return dx * dx + dz * dz >= r * r;
    }

    /** World spawn for code that has no level at hand (structure placement). */
    public static BlockPos currentSpawn() {
        var server = ServerLifecycleHooks.getCurrentServer();
        return server == null || server.overworld() == null ? BlockPos.ZERO : server.overworld().getSharedSpawnPos();
    }

    /** A uniform 0..1 value for a chunk; different salts give independent values. */
    public static double unit(long seed, int x, int z, int salt) {
        return (mix(seed, x, z, salt) >>> 11) * 0x1.0p-53;
    }

    static long mix(long seed, int x, int z, int salt) {
        long h = seed + 0x9E3779B97F4A7C15L * (salt + 1);
        h = step(h ^ (x * 0xBF58476D1CE4E5B9L));
        return step(h ^ (z * 0x94D049BB133111EBL));
    }

    private static long step(long h) {
        h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
        h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
        return h ^ (h >>> 31);
    }
}
