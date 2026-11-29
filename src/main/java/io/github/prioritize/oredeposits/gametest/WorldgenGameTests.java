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
}
