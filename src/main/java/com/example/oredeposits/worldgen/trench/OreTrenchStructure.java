package com.example.oredeposits.worldgen.trench;

import java.util.Optional;

import com.example.oredeposits.mineral.Mineral;
import com.example.oredeposits.worldgen.ModFeatures;
import com.example.oredeposits.worldgen.WorldgenConfig;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/**
 * Ore trench: a long, steep-sided canyon cut into the deep ocean floor with one bottomless deposit at its deepest
 * point. Only placed where the sea is at least {@code minWaterDepth} deep (config). Biomes come from the structure
 * JSON ({@code #oredeposits:has_ore_trench}, deep oceans by default) and spacing from its structure set.
 * Can be placed by hand with {@code /place structure oredeposits:ore_trench} and found with {@code /locate}.
 */
public class OreTrenchStructure extends Structure {
    public static final MapCodec<OreTrenchStructure> CODEC = simpleCodec(OreTrenchStructure::new);

    public OreTrenchStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        int x = context.chunkPos().getMiddleBlockX(), z = context.chunkPos().getMiddleBlockZ();
        // top solid block of the sea floor
        int floor = context.chunkGenerator().getFirstOccupiedHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG,
                context.heightAccessor(), context.randomState()) - 1;
        int sea = context.chunkGenerator().getSeaLevel();
        WorldgenConfig cfg = WorldgenConfig.get();
        if (sea - floor < cfg.trench().minWaterDepth())
            return Optional.empty();
        var random = context.random();
        Mineral mineral = WorldgenConfig.pickWeighted(cfg.trench().ores(), random);
        if (mineral == null)
            return Optional.empty();
        boolean alongX = random.nextBoolean();
        int halfLength = 20 + random.nextInt(10);
        int halfWidth = 3 + random.nextInt(2);
        int depth = 12 + random.nextInt(7);
        long seed = random.nextLong();
        BlockPos centre = new BlockPos(x, floor, z);
        return Optional.of(new GenerationStub(centre, builder -> builder.addPiece(new OreTrenchPiece(
                centre, alongX, halfLength, halfWidth, depth, mineral, seed, context.heightAccessor().getMinBuildHeight()))));
    }

    @Override
    public StructureType<?> type() {
        return ModFeatures.ORE_TRENCH.get();
    }
}
