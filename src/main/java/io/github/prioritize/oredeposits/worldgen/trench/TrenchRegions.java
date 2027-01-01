package io.github.prioritize.oredeposits.worldgen.trench;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

import io.github.prioritize.oredeposits.worldgen.DepositRolls;
import io.github.prioritize.oredeposits.worldgen.WorldgenConfig;

import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Decides which regions get a trench and where. A region rolls {@code regionChance}; it only counts if the region
 * has a spot in an allowed biome with water at least {@code minWaterDepth} deep. Regions come in 2x2 groups, and a
 * group where nothing rolled a trench gets one anyway in one of its regions that has a spot. Everything is worked
 * out from the seed and the terrain noise, never from loaded chunks, so every chunk gets the same answer and it
 * works with any world type whose generator reports its terrain heights (Archipelago World does: it is a noise
 * world with its own settings).
 */
public final class TrenchRegions {
    private TrenchRegions() {}

    /** How far from the region's middle chunk a trench may sit, so the whole trench stays within reach of it. */
    private static final int REACH = 5;
    private static final int MAX_SAMPLES = 48;
    private static final int SALT = 604129331;

    public record Spot(int x, int z, int floor, int surface) {}

    /** The last world asked about, so {@code /locate} can point at the trench itself. */
    private record Context(long seed, ChunkGenerator gen, RandomState random, LevelHeightAccessor height,
                           Predicate<Holder<Biome>> biomes) {}

    private static volatile Context last;

    /** Where the trench in this region is, for {@code /locate}; null if not known. */
    public static Spot locate(ChunkPos centre) {
        Context c = last;
        return c == null ? null : trenchFor(centre, c.seed(), c.gen(), c.random(), c.height(), c.biomes());
    }

    private record Key(int gen, long seed, int rx, int rz, int n, long spawn, int ring) {}

    private static final Map<Key, Optional> CACHE = new ConcurrentHashMap<>();

    /** Wrapper so a "no spot" answer can be cached too. */
    private record Optional(Spot spot) {}

    /** The trench for the region whose middle chunk is {@code centre}, or null if that region has none. */
    public static Spot trenchFor(ChunkPos centre, long seed, ChunkGenerator gen, RandomState random,
                                 LevelHeightAccessor height, Predicate<Holder<Biome>> biomes) {
        last = new Context(seed, gen, random, height, biomes);
        WorldgenConfig.Trench cfg = WorldgenConfig.get().trench();
        int n = cfg.regionChunks();
        int rx = Math.floorDiv(centre.x, n), rz = Math.floorDiv(centre.z, n);
        int gx = Math.floorDiv(rx, 2), gz = Math.floorDiv(rz, 2);
        Spot[] spots = new Spot[4];
        boolean any = false;
        for (int i = 0; i < 4; i++) {
            int ox = gx * 2 + (i & 1), oz = gz * 2 + (i >> 1);
            spots[i] = spot(ox, oz, n, seed, gen, random, height, biomes, cfg);
            if (spots[i] != null && rolls(seed, ox, oz, cfg.regionChance()))
                any = true;
        }
        int self = (rx - gx * 2) + (rz - gz * 2) * 2;
        if (spots[self] == null)
            return null;
        if (any)
            return rolls(seed, rx, rz, cfg.regionChance()) ? spots[self] : null;
        // Nothing in this 2x2 group rolled a trench: the group still gets one, in a region that has a spot.
        List<Integer> withSpot = new ArrayList<>();
        for (int i = 0; i < 4; i++)
            if (spots[i] != null)
                withSpot.add(i);
        WorldgenRandom r = new WorldgenRandom(new LegacyRandomSource(0));
        r.setLargeFeatureWithSalt(seed, gx, gz, SALT + 2);
        return withSpot.get(r.nextInt(withSpot.size())) == self ? spots[self] : null;
    }

    private static boolean rolls(long seed, int rx, int rz, double chance) {
        WorldgenRandom r = new WorldgenRandom(new LegacyRandomSource(0));
        r.setLargeFeatureWithSalt(seed, rx, rz, SALT);
        return r.nextDouble() < chance;
    }

    /** The first place in the region (in a seeded order) with deep enough water in an allowed biome. */
    private static Spot spot(int rx, int rz, int n, long seed, ChunkGenerator gen, RandomState random,
                             LevelHeightAccessor height, Predicate<Holder<Biome>> biomes, WorldgenConfig.Trench cfg) {
        net.minecraft.core.BlockPos spawn = DepositRolls.currentSpawn();
        Key key = new Key(System.identityHashCode(gen), seed, rx, rz, n, spawn.asLong(), WorldgenConfig.get().minDistanceFromSpawn());
        Optional cached = CACHE.get(key);
        if (cached != null)
            return cached.spot();
        int mid = n / 2, reach = Math.min(REACH, mid);
        List<int[]> offsets = new ArrayList<>();
        for (int dx = -reach; dx <= reach; dx++)
            for (int dz = -reach; dz <= reach; dz++)
                offsets.add(new int[] {dx, dz});
        WorldgenRandom r = new WorldgenRandom(new LegacyRandomSource(0));
        r.setLargeFeatureWithSalt(seed, rx, rz, SALT + 1);
        Spot found = null;
        for (int i = 0; i < offsets.size() && i < MAX_SAMPLES; i++) {
            int j = i + r.nextInt(offsets.size() - i); // partial shuffle
            int[] o = offsets.get(j);
            offsets.set(j, offsets.get(i));
            offsets.set(i, o);
            int x = ((rx * n + mid + o[0]) << 4) + 8, z = ((rz * n + mid + o[1]) << 4) + 8;
            if (!DepositRolls.farFromSpawn(spawn, x, z, DepositRolls.MARGIN))
                continue; // no deposits near spawn
            int floor = gen.getFirstOccupiedHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, height, random) - 1;
            int surface = gen.getFirstOccupiedHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, height, random) - 1;
            if (surface - floor < cfg.minWaterDepth())
                continue;
            Holder<Biome> biome = gen.getBiomeSource().getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(floor),
                    QuartPos.fromBlock(z), random.sampler());
            if (!biomes.test(biome))
                continue;
            found = new Spot(x, z, floor, surface);
            break;
        }
        if (CACHE.size() > 4096)
            CACHE.clear();
        CACHE.put(key, new Optional(found));
        return found;
    }

    /** Whether the region whose middle chunk is {@code centre} has anywhere a trench could go. */
    public static boolean hasSpot(ChunkPos centre, long seed, ChunkGenerator gen, RandomState random,
                                  LevelHeightAccessor height, Predicate<Holder<Biome>> biomes) {
        WorldgenConfig.Trench cfg = WorldgenConfig.get().trench();
        int n = cfg.regionChunks();
        return spot(Math.floorDiv(centre.x, n), Math.floorDiv(centre.z, n), n, seed, gen, random, height, biomes, cfg) != null;
    }

    /** For tests and after a config reload. */
    public static void clearCache() {
        CACHE.clear();
    }
}
