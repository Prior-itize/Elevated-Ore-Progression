package io.github.prioritize.oredeposits.gametest;

import java.util.ArrayList;
import java.util.List;

import io.github.prioritize.oredeposits.OreDepositsMod;
import io.github.prioritize.oredeposits.deposit.DepositBlock;
import io.github.prioritize.oredeposits.deposit.DepositBlockEntity;
import io.github.prioritize.oredeposits.deposit.DepositTier;
import io.github.prioritize.oredeposits.mineral.Mineral;
import io.github.prioritize.oredeposits.registry.ModItems;
import io.github.prioritize.oredeposits.worldgen.DepositClusterFeature;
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

    @GameTest(template = "empty")
    public static void defaultBiomeTableIsSparse(GameTestHelper h) {
        WorldgenConfig cfg = WorldgenConfig.defaults();
        var biomes = h.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
        var plains = cfg.forBiome(biomes.getHolderOrThrow(Biomes.PLAINS));
        h.assertTrue(plains != null && plains.ores().containsKey(Mineral.IRON), "plains should spawn iron");
        h.assertTrue(plains.clusterChance() <= 0.02, "default chance too high: " + plains.clusterChance());
        var windswept = cfg.forBiome(biomes.getHolderOrThrow(Biomes.WINDSWEPT_SAVANNA));
        h.assertTrue(windswept != null && windswept.ores().size() == 2, "windswept savanna should mix gold and copper");
        h.assertTrue(cfg.forBiome(biomes.getHolderOrThrow(Biomes.DEEP_OCEAN)) == null, "no surface deposits in oceans");
        h.assertTrue(cfg.forBiome(biomes.getHolderOrThrow(Biomes.GROVE)).clusterChance() == 0, "grove is listed but off");
        h.succeed();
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
        for (int gx = 0; gx < 4; gx++)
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

    /** Milling rich cobblestone gives 6 to 12 nuggets (andesite has no nugget and gives 2 andesite). */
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
            if (m == Mineral.ANDESITE)
                h.assertTrue(lo == 2 && hi == 2, "andesite should mill into 2, got " + lo + ".." + hi);
            else
                h.assertTrue(lo >= 6 && hi <= 12 && lo <= 7 && hi >= 11, m.id() + " milled into " + lo + ".." + hi);
        }
        h.succeed();
    }
}
