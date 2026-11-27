package com.example.oredeposits;

import java.util.EnumMap;
import java.util.Map;

import com.example.oredeposits.deposit.DepositTier;
import com.example.oredeposits.mineral.Mineral;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class Config {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final Map<DepositTier, ModConfigSpec.IntValue> TIER_AMOUNTS = new EnumMap<>(DepositTier.class);
    public static final Map<DepositTier, ModConfigSpec.IntValue> TIER_WEIGHTS = new EnumMap<>(DepositTier.class);
    public static final ModConfigSpec.IntValue FINITE_CYCLE_TICKS;
    public static final ModConfigSpec.IntValue BOTTOMLESS_CYCLE_TICKS;
    public static final ModConfigSpec.DoubleValue DRILL_STRESS_IMPACT;
    public static final Map<Mineral, ModConfigSpec.DoubleValue> SPAWN_MULTIPLIERS = new EnumMap<>(Mineral.class);

    static {
        BUILDER.comment("Finite deposits roll one size tier when first drilled and start with that many units.")
                .push("deposits");
        int[] amounts = {1024, 4096, 8192, 12288};
        int[] weights = {50, 30, 15, 5};
        for (DepositTier tier : DepositTier.values()) {
            BUILDER.push(tier.id());
            TIER_AMOUNTS.put(tier, BUILDER.comment("Units in a " + tier.id() + " deposit.")
                    .defineInRange("amount", amounts[tier.ordinal()], 1, 10_000_000));
            TIER_WEIGHTS.put(tier, BUILDER.comment("Relative chance of rolling this tier.")
                    .defineInRange("weight", weights[tier.ordinal()], 0, 10_000));
            BUILDER.pop();
        }
        BUILDER.pop();

        BUILDER.push("drill");
        FINITE_CYCLE_TICKS = BUILDER
                .comment("Ticks per extracted rich cobblestone from a finite deposit.")
                .defineInRange("finiteCycleTicks", 20, 1, 72_000);
        BOTTOMLESS_CYCLE_TICKS = BUILDER
                .comment("Ticks per extracted rich cobblestone from a bottomless deposit.")
                .defineInRange("bottomlessCycleTicks", 60, 1, 72_000);
        DRILL_STRESS_IMPACT = BUILDER
                .comment("Stress impact of the deposit drill per RPM. 16.0 matches a pair of Create crushing wheels.")
                .defineInRange("stressImpact", 16.0, 0.0, 1024.0);
        BUILDER.pop();

        BUILDER.comment("Multiplies each mineral's per-chunk spawn chance from its worldgen JSON. Final chance is capped at 1.")
                .push("spawnMultipliers");
        for (Mineral mineral : Mineral.values()) {
            SPAWN_MULTIPLIERS.put(mineral, BUILDER.defineInRange(mineral.id(), 1.0, 0.0, 100.0));
        }
        BUILDER.pop();
    }

    public static final ModConfigSpec SPEC = BUILDER.build();

    private Config() {}
}
