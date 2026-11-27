package com.example.oredeposits.worldgen;

import com.example.oredeposits.OreDepositsMod;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModFeatures {
    public static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, OreDepositsMod.MOD_ID);

    public static final DeferredHolder<Feature<?>, DepositFeature> DEPOSIT = FEATURES.register("deposit", DepositFeature::new);

    private ModFeatures() {}
}
