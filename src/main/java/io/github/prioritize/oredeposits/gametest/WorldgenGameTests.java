package io.github.prioritize.oredeposits.gametest;

import java.util.ArrayList;
import java.util.List;

import io.github.prioritize.oredeposits.OreDepositsMod;
import io.github.prioritize.oredeposits.deposit.DepositBlock;
import io.github.prioritize.oredeposits.deposit.DepositBlockEntity;
import io.github.prioritize.oredeposits.deposit.DepositTier;
import io.github.prioritize.oredeposits.mineral.Mineral;
import io.github.prioritize.oredeposits.registry.ModBlocks;
import io.github.prioritize.oredeposits.registry.ModItems;
import io.github.prioritize.oredeposits.worldgen.DepositClusterFeature;
import io.github.prioritize.oredeposits.worldgen.DepositRolls;
import io.github.prioritize.oredeposits.worldgen.OilFields;
import io.github.prioritize.oredeposits.worldgen.WorldgenConfig;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Worldgen checks. Run with ./gradlew runGameTestServer. */
@GameTestHolder(OreDepositsMod.MOD_ID)
@PrefixGameTestTemplate(false)
public class WorldgenGameTests {

    private static void expect(GameTestHelper h, String biomes, double oil, Object... ores) {
        WorldgenConfig cfg = WorldgenConfig.defaults();
        var registry = h.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
        java.util.Map<Mineral, Double> want = new java.util.EnumMap<>(Mineral.class);
        for (int i = 0; i < ores.length; i += 2)
            want.put((Mineral) ores[i], ((Integer) ores[i + 1]).doubleValue());
        for (String id : biomes.split(" ")) {
            var key = net.minecraft.resources.ResourceKey.create(Registries.BIOME, net.minecraft.resources.ResourceLocation.parse(id));
            var holder = registry.getHolder(key);
            if (holder.isEmpty()) {
                h.assertTrue(id.equals("pale_garden") || id.equals("sulfur_caves"), "unknown biome " + id); // Vanilla Backport
                continue;
            }
            var entry = want.containsKey(Mineral.REDSTONE) ? cfg.forCaveBiome(holder.get()) : cfg.forBiome(holder.get());
            h.assertTrue(entry != null && entry.ores().equals(want) && entry.oil() == oil, id + " has " + entry);
            h.assertTrue(entry.clusterChance() > 0 && entry.clusterChance() <= 0.02, id + " chance " + entry.clusterChance());
        }
    }

    /** The biome classes as requested for 0.13.0. */
    @GameTest(template = "empty")
    public static void biomeClassesMatchTheList(GameTestHelper h) {
        expect(h, "badlands desert eroded_badlands wooded_badlands", 70, Mineral.GOLD, 30);
        expect(h, "bamboo_jungle sparse_jungle jungle savanna savanna_plateau windswept_savanna mangrove_swamp", 0,
                Mineral.COPPER, 80, Mineral.IRON, 10, Mineral.GOLD, 10);
        expect(h, "beach plains sunflower_plains dark_forest flower_forest forest pale_garden birch_forest old_growth_birch_forest "
                + "cherry_grove meadow", 0, Mineral.IRON, 90, Mineral.ANDESITE, 10);
        expect(h, "old_growth_pine_taiga old_growth_spruce_taiga taiga stony_shore windswept_forest windswept_gravelly_hills "
                + "windswept_hills swamp", 0, Mineral.ZINC, 80, Mineral.IRON, 10, Mineral.ANDESITE, 10);
        expect(h, "snowy_beach ice_spikes snowy_plains grove snowy_slopes snowy_taiga frozen_peaks jagged_peaks", 0,
                Mineral.IRON, 20, Mineral.QUARTZ, 80);
        expect(h, "deep_dark dripstone_caves lush_caves sulfur_caves", 0, Mineral.REDSTONE, 100);
        expect(h, "ocean deep_ocean warm_ocean frozen_ocean deep_lukewarm_ocean", 100);
        WorldgenConfig cfg = WorldgenConfig.defaults();
        var biomes = h.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
        h.assertTrue(cfg.forBiome(biomes.getHolderOrThrow(Biomes.RIVER)).clusterChance() == 0, "rivers are in no class");
        h.assertTrue(cfg.trench().ores().size() == Mineral.values().length
                && new java.util.HashSet<>(cfg.trench().ores().values()).size() == 1, "ravines should hold every mineral equally");
        h.succeed();
    }

    /** Percentages come out of the rolls, and without Diesel Generators the other ores take oil's part. */
    @GameTest(template = "empty")
    public static void rollsFollowThePercentages(GameTestHelper h) {
        WorldgenConfig cfg = WorldgenConfig.defaults();
        var desert = cfg.forBiome(h.getLevel().registryAccess().registryOrThrow(Registries.BIOME).getHolderOrThrow(Biomes.DESERT));
        int oil = 0, n = 20000;
        for (int i = 0; i < n; i++) {
            double pick = DepositRolls.unit(99, i, -i * 3, 2);
            if (DepositRolls.roll(cfg, desert, 0, pick, true).oil())
                oil++;
            h.assertTrue(DepositRolls.roll(cfg, desert, 0, pick, false).mineral() == Mineral.GOLD, "only gold without oil");
        }
        h.assertTrue(Math.abs(oil / (double) n - 0.7) < 0.02, "oil share " + oil / (double) n);
        h.assertTrue(DepositRolls.roll(cfg, desert, desert.clusterChance(), 0.5, true) == null, "chance ignored");
        h.succeed();
    }

    /** Nothing within 5,000 blocks of spawn, but rolls outside that ring. */
    @GameTest(template = "empty")
    public static void spawnRingIsEmpty(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos spawn = level.getSharedSpawnPos();
        int outside = 0;
        for (int cx = -500; cx < 500; cx++)
            for (int cz = 0; cz < 20; cz++) {
                int x = spawn.getX() + cx * 16, z = spawn.getZ() + cz * 16;
                if (DepositRolls.at(level, x >> 4, z >> 4) == null)
                    continue;
                double dist = Math.hypot(x - spawn.getX(), z - spawn.getZ());
                h.assertTrue(dist >= 5000, "a cluster " + dist + " blocks from spawn");
                outside++;
            }
        h.assertTrue(outside > 0, "no clusters outside the ring either");
        h.succeed();
    }

    /** Oil fields: a full middle chunk, two to four neighbours with less. */
    @GameTest(template = "empty")
    public static void oilFieldsHaveRicherMiddles(GameTestHelper h) {
        for (int i = 0; i < 50; i++) {
            int around = 0, middle = OilFields.share(5, i * 10, 3, 0, 0, false);
            h.assertTrue(middle >= 7_000_000 && middle <= 9_500_000, "middle " + middle);
            h.assertTrue(OilFields.share(5, i * 10, 3, 0, 0, true) == OilFields.BOTTOMLESS, "ocean middles are bottomless");
            for (int dx = -1; dx <= 1; dx++)
                for (int dz = -1; dz <= 1; dz++) {
                    int share = dx == 0 && dz == 0 ? 0 : OilFields.share(5, i * 10, 3, dx, dz, false);
                    h.assertTrue(share < middle, "neighbour richer than the middle");
                    if (share > 0)
                        around++;
                }
            h.assertTrue(around >= 2 && around <= 4, around + " chunks around the middle");
        }
        h.succeed();
    }

    /** The cave version of a cluster, in a carved cave: on its floor, not on the surface. */
    @GameTest(template = "empty")
    public static void caveClusterSitsOnTheCaveFloor(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos origin = h.absolutePos(BlockPos.ZERO);
        int cx = (origin.getX() & ~15) + 6008, cz = (origin.getZ() & ~15) + 6008, y = 100;
        for (int x = cx - 24; x <= cx + 24; x++)
            for (int z = cz - 24; z <= cz + 24; z++)
                for (int dy = -6; dy <= 8; dy++) // a slab of rock with a flat cave in it, floating above the flat world
                    level.setBlock(new BlockPos(x, y + dy, z), (dy >= 1 && dy <= 6 ? net.minecraft.world.level.block.Blocks.CAVE_AIR
                            : net.minecraft.world.level.block.Blocks.DRIPSTONE_BLOCK).defaultBlockState(), 2);
        boolean placed = DepositClusterFeature.placeCaveCluster(level, RandomSource.create(3), Mineral.REDSTONE,
                new BlockPos(cx, y, cz), WorldgenConfig.defaults().cluster());
        h.assertTrue(placed, "nothing placed");
        int found = 0;
        for (BlockPos p : BlockPos.betweenClosed(cx - 24, y - 6, cz - 24, cx + 24, y + 9, cz + 24))
            if (level.getBlockState(p).getBlock() instanceof DepositBlock d) {
                h.assertTrue(d.mineral() == Mineral.REDSTONE && p.getY() <= y && p.getY() > y - 6, d + " at y offset " + (p.getY() - y));
                found++;
            }
        h.assertTrue(found >= 2, "only " + found + " deposits");
        h.succeed();
    }

    /** The radars' index notices deposits that are placed and removed, and the scan reads it. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void radarIndexFollowsDeposits(GameTestHelper h) {
        BlockPos finite = new BlockPos(1, 1, 1), bottomless = new BlockPos(3, 1, 3);
        h.setBlock(finite, ModBlocks.DEPOSITS.get(Mineral.ZINC).get());
        h.setBlock(bottomless, ModBlocks.BOTTOMLESS_DEPOSITS.get(Mineral.QUARTZ).get());
        h.runAfterDelay(3, () -> {
            h.assertTrue(scanFinds(h, finite, Mineral.ZINC) && scanFinds(h, bottomless, Mineral.QUARTZ), "not in the scan");
            h.setBlock(finite, net.minecraft.world.level.block.Blocks.STONE);
        });
        h.runAfterDelay(8, () -> {
            h.assertTrue(!scanFinds(h, finite, Mineral.ZINC), "removed deposit still shows");
            h.assertTrue(scanFinds(h, bottomless, Mineral.QUARTZ), "other deposit lost");
            h.succeed();
        });
    }

    private static boolean scanFinds(GameTestHelper h, BlockPos rel, Mineral mineral) {
        BlockPos pos = h.absolutePos(rel);
        var scan = io.github.prioritize.oredeposits.scanner.DepositScanner.scan(h.getLevel(), pos, 16, true);
        h.assertTrue(scan.size() == 256 && pos.getX() - scan.minX() >= 120 && pos.getX() - scan.minX() < 136, "scan not centred");
        return scan.dots().stream().anyMatch(d -> scan.minX() + d.dx() == pos.getX() && scan.minZ() + d.dz() == pos.getZ()
                && d.y() == pos.getY() && d.mineral() == mineral.ordinal());
    }

    /** A forced cluster far from other tests: one big deposit in the middle, smaller ones around it, one per crater. */
    @GameTest(template = "empty")
    public static void clusterHasBigCentreAndSmallSatellites(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos origin = h.absolutePos(BlockPos.ZERO);
        int cx = (origin.getX() & ~15) + 4008, cz = (origin.getZ() & ~15) + 4008;
        WorldgenConfig.Cluster cluster = WorldgenConfig.defaults().cluster();
        for (int dx = -2; dx <= 2; dx++)
            for (int dz = -2; dz <= 2; dz++)
                level.getChunk((cx >> 4) + dx, (cz >> 4) + dz); // load them, or heights read as the world bottom
        boolean placed = DepositClusterFeature.placeCluster(level, RandomSource.create(42), Mineral.COPPER, cx, cz, cluster);
        h.assertTrue(placed, "cluster placed nothing");

        int surface = level.getHeight(Heightmap.Types.WORLD_SURFACE, cx, cz);
        List<BlockPos> found = new ArrayList<>();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = cx - 22; x <= cx + 22; x++)
            for (int z = cz - 22; z <= cz + 22; z++)
                for (int y = surface - 6; y <= surface + 2; y++)
                    if (level.getBlockState(p.set(x, y, z)).getBlock() instanceof DepositBlock d) {
                        h.assertTrue(!d.isBottomless(), "clusters must not hold bottomless deposits");
                        found.add(p.immutable());
                    }
        h.assertTrue(found.size() >= 1 + cluster.satellitesMin() && found.size() <= 1 + cluster.satellitesMax(),
                "expected 1 + " + cluster.satellitesMin() + ".." + cluster.satellitesMax() + " deposits, found " + found.size());
        for (BlockPos pos : found) {
            boolean centre = Math.abs(pos.getX() - cx) <= 1 && Math.abs(pos.getZ() - cz) <= 1;
            DepositTier tier = ((DepositBlockEntity) level.getBlockEntity(pos)).getTier();
            boolean big = tier == DepositTier.LARGE || tier == DepositTier.GIGANTIC;
            h.assertTrue(centre == big, (centre ? "centre" : "satellite") + " deposit at " + pos + " is " + tier);
            for (BlockPos other : found)
                if (other != pos)
                    h.assertTrue(other.distSqr(pos) > 36, "two deposits share a crater at " + pos);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void drillCoreReplacesBoreMechanism(GameTestHelper h) {
        var alias = BuiltInRegistries.ITEM.get(OreDepositsMod.id("bore_mechanism"));
        h.assertTrue(alias == ModItems.DRILL_CORE.get(), "old bore_mechanism id should load as the Drill Core, got " + alias);
        h.succeed();
    }

    /**
     * Trench regions on a normal world (built here with a fixed seed, since the test world is flat): never more than
     * one trench per region, and every 2x2 group of regions with deep water somewhere gets at least one.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void trenchRegionsOnePerRegionAndOnePerGroup(GameTestHelper h) {
        var access = h.getLevel().registryAccess();
        var stem = access.registryOrThrow(Registries.WORLD_PRESET)
                .getHolderOrThrow(net.minecraft.world.level.levelgen.presets.WorldPresets.NORMAL).value()
                .createWorldDimensions().dimensions().get(net.minecraft.world.level.dimension.LevelStem.OVERWORLD);
        var gen = (net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator) stem.generator();
        long seed = 1234567L;
        var settings = gen.generatorSettings().value();
        var random = net.minecraft.world.level.levelgen.RandomState.create(settings, access.lookupOrThrow(Registries.NOISE), seed);
        var height = net.minecraft.world.level.LevelHeightAccessor.create(settings.noiseSettings().minY(), settings.noiseSettings().height());
        var tag = net.minecraft.tags.TagKey.create(Registries.BIOME,
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(OreDepositsMod.MOD_ID, "has_ore_trench"));
        int n = WorldgenConfig.get().trench().regionChunks();
        int groups = 0, groupsWithWater = 0, trenches = 0, regionsWithWater = 0;
        io.github.prioritize.oredeposits.worldgen.trench.TrenchRegions.clearCache();
        for (int gx = 12; gx < 16; gx++) // well outside the empty ring around spawn
            for (int gz = 0; gz < 4; gz++) {
                int inGroup = 0;
                boolean water = false;
                for (int i = 0; i < 4; i++) {
                    int rx = gx * 2 + (i & 1), rz = gz * 2 + (i >> 1);
                    var centre = new net.minecraft.world.level.ChunkPos(rx * n + n / 2, rz * n + n / 2);
                    var spot = io.github.prioritize.oredeposits.worldgen.trench.TrenchRegions.trenchFor(centre, seed, gen,
                            random, height, b -> b.is(tag));
                    var any = io.github.prioritize.oredeposits.worldgen.trench.TrenchRegions.hasSpot(centre, seed, gen,
                            random, height, b -> b.is(tag));
                    if (any) {
                        water = true;
                        regionsWithWater++;
                    }
                    if (spot != null) {
                        inGroup++;
                        // inside its own region, and deep enough
                        h.assertTrue(Math.floorDiv(spot.x() >> 4, n) == rx && Math.floorDiv(spot.z() >> 4, n) == rz,
                                "trench outside its region");
                        h.assertTrue(spot.surface() - spot.floor() >= WorldgenConfig.get().trench().minWaterDepth(),
                                "trench in shallow water");
                    }
                }
                groups++;
                if (water) {
                    groupsWithWater++;
                    h.assertTrue(inGroup >= 1, "group " + gx + "," + gz + " has water but no trench");
                }
                trenches += inGroup;
            }
        com.mojang.logging.LogUtils.getLogger().info("Trench regions: {} groups ({} with deep water), {} regions with deep water, {} trenches",
                groups, groupsWithWater, regionsWithWater, trenches);
        h.assertTrue(groupsWithWater > 0, "seed has no deep water at all");
        h.succeed();
    }

    /** Milling rich cobblestone gives 6 to 12 nuggets (minerals without nuggets give a fixed amount of themselves). */
    @GameTest(template = "empty")
    public static void millingRichCobblestoneGivesSixToTwelveNuggets(GameTestHelper h) {
        var recipes = h.getLevel().getRecipeManager();
        RandomSource random = RandomSource.create(7);
        for (Mineral m : Mineral.values()) {
            var id = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(OreDepositsMod.MOD_ID,
                    "milling/" + m.id() + "_rich_cobblestone");
            var holder = recipes.byKey(id).orElse(null);
            h.assertTrue(holder != null, "missing milling recipe " + id);
            var recipe = (com.simibubi.create.content.processing.recipe.ProcessingRecipe<?, ?>) holder.value();
            int lo = Integer.MAX_VALUE, hi = 0;
            for (int i = 0; i < 300; i++) {
                int count = recipe.rollResults(random).stream().mapToInt(net.minecraft.world.item.ItemStack::getCount).sum();
                lo = Math.min(lo, count);
                hi = Math.max(hi, count);
            }
            int fixed = m == Mineral.ANDESITE ? 2 : m == Mineral.QUARTZ ? 1 : m == Mineral.REDSTONE ? 3 : 0;
            if (fixed > 0)
                h.assertTrue(lo == fixed && hi == fixed, m.id() + " should mill into " + fixed + ", got " + lo + ".." + hi);
            else
                h.assertTrue(lo >= 6 && hi <= 12 && lo <= 7 && hi >= 11, m.id() + " milled into " + lo + ".." + hi);
        }
        h.succeed();
    }
}
