package io.github.prioritize.oredeposits.worldgen.trench;

import java.util.Optional;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.github.prioritize.oredeposits.worldgen.ModFeatures;
import io.github.prioritize.oredeposits.worldgen.WorldgenConfig;

import net.minecraft.core.Vec3i;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;

/**
 * Trench placement: the world is cut into square regions of {@code regionChunks} chunks (worldgen config, 15 by
 * default) and each region's middle chunk is asked whether it holds a trench. {@link TrenchRegions} decides that,
 * and where in the region the trench goes. Extends random spread so {@code /locate} can walk the regions.
 */
public class TrenchRegionPlacement extends RandomSpreadStructurePlacement {
    public static final MapCodec<TrenchRegionPlacement> CODEC = RecordCodecBuilder.mapCodec(
            i -> placementCodec(i).apply(i, TrenchRegionPlacement::new));

    public TrenchRegionPlacement(Vec3i locateOffset, FrequencyReductionMethod method, float frequency, int salt,
                                 Optional<ExclusionZone> exclusion) {
        super(locateOffset, method, frequency, salt, exclusion, 2, 1, RandomSpreadType.LINEAR);
    }

    public static int regionChunks() {
        return WorldgenConfig.get().trench().regionChunks();
    }

    @Override
    public int spacing() {
        return regionChunks();
    }

    @Override
    public int separation() {
        return 0;
    }

    @Override
    public ChunkPos getPotentialStructureChunk(long seed, int chunkX, int chunkZ) {
        int n = regionChunks();
        return new ChunkPos(Math.floorDiv(chunkX, n) * n + n / 2, Math.floorDiv(chunkZ, n) * n + n / 2);
    }

    /** Point {@code /locate} at the trench itself, which can sit a few chunks from the region's middle. */
    @Override
    public net.minecraft.core.BlockPos getLocatePos(ChunkPos chunk) {
        TrenchRegions.Spot spot = TrenchRegions.locate(chunk);
        return spot != null ? new net.minecraft.core.BlockPos(spot.x(), 0, spot.z()) : super.getLocatePos(chunk);
    }

    @Override
    public StructurePlacementType<?> type() {
        return ModFeatures.TRENCH_REGIONS.get();
    }
}
