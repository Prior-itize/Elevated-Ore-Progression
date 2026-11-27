package com.example.oredeposits.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;

/**
 * @param finiteState     the finite deposit block
 * @param bottomlessState the bottomless deposit block
 * @param chance          chance per placement attempt (per chunk) that a deposit spawns, before the config multiplier
 * @param bottomlessChance chance that a spawned deposit is bottomless
 * @param minSize         minimum number of deposit blocks
 * @param maxSize         maximum number of deposit blocks
 */
public record DepositFeatureConfig(BlockState finiteState, BlockState bottomlessState, float chance,
                                   float bottomlessChance, int minSize, int maxSize) implements FeatureConfiguration {
    public static final Codec<DepositFeatureConfig> CODEC = RecordCodecBuilder.create(i -> i.group(
            BlockState.CODEC.fieldOf("finite_state").forGetter(DepositFeatureConfig::finiteState),
            BlockState.CODEC.fieldOf("bottomless_state").forGetter(DepositFeatureConfig::bottomlessState),
            Codec.floatRange(0, 1).fieldOf("chance").forGetter(DepositFeatureConfig::chance),
            Codec.floatRange(0, 1).fieldOf("bottomless_chance").forGetter(DepositFeatureConfig::bottomlessChance),
            Codec.intRange(1, 64).fieldOf("min_size").forGetter(DepositFeatureConfig::minSize),
            Codec.intRange(1, 64).fieldOf("max_size").forGetter(DepositFeatureConfig::maxSize)
    ).apply(i, DepositFeatureConfig::new));
}
