package io.github.prioritize.oredeposits.worldgen;

import io.github.prioritize.oredeposits.OreDepositsMod;
import io.github.prioritize.oredeposits.worldgen.trench.OreTrenchPiece;
import io.github.prioritize.oredeposits.worldgen.trench.OreTrenchStructure;
import io.github.prioritize.oredeposits.worldgen.trench.TrenchRegionPlacement;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModFeatures {
    public static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, OreDepositsMod.MOD_ID);
    public static final DeferredRegister<StructureType<?>> STRUCTURE_TYPES =
            DeferredRegister.create(Registries.STRUCTURE_TYPE, OreDepositsMod.MOD_ID);
    public static final DeferredRegister<StructurePieceType> STRUCTURE_PIECES =
            DeferredRegister.create(Registries.STRUCTURE_PIECE, OreDepositsMod.MOD_ID);

    /** Surface deposit clusters; reads the per-biome table in the worldgen config. */
    public static final DeferredHolder<Feature<?>, DepositClusterFeature> DEPOSIT_CLUSTER =
            FEATURES.register("deposit_cluster", DepositClusterFeature::new);
    /** Bottomless deposits under big cave lava lakes. */
    public static final DeferredHolder<Feature<?>, LavaPoolDepositFeature> LAVA_POOL_DEPOSIT =
            FEATURES.register("lava_pool_deposit", LavaPoolDepositFeature::new);

    /** Clusters on cave floors in the underground biome class. */
    public static final DeferredHolder<Feature<?>, CaveDepositFeature> CAVE_DEPOSIT =
            FEATURES.register("cave_deposit", CaveDepositFeature::new);

    public static final DeferredHolder<StructureType<?>, StructureType<OreTrenchStructure>> ORE_TRENCH =
            STRUCTURE_TYPES.register("ore_trench", () -> () -> OreTrenchStructure.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> ORE_TRENCH_PIECE =
            STRUCTURE_PIECES.register("ore_trench", () -> (StructurePieceType.ContextlessType) OreTrenchPiece::new);

    public static final DeferredRegister<StructurePlacementType<?>> PLACEMENTS =
            DeferredRegister.create(Registries.STRUCTURE_PLACEMENT, OreDepositsMod.MOD_ID);
    public static final DeferredHolder<StructurePlacementType<?>, StructurePlacementType<TrenchRegionPlacement>> TRENCH_REGIONS =
            PLACEMENTS.register("trench_regions", () -> () -> TrenchRegionPlacement.CODEC);

    public static void register(IEventBus modBus) {
        FEATURES.register(modBus);
        STRUCTURE_TYPES.register(modBus);
        STRUCTURE_PIECES.register(modBus);
        PLACEMENTS.register(modBus);
    }

    private ModFeatures() {}
}
