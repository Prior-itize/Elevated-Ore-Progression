package com.example.oredeposits;

import java.util.EnumMap;
import java.util.Map;

import com.example.oredeposits.deposit.DepositTier;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class Config {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final Map<DepositTier, ModConfigSpec.IntValue> TIER_AMOUNTS = new EnumMap<>(DepositTier.class);
    public static final Map<DepositTier, ModConfigSpec.IntValue> TIER_WEIGHTS = new EnumMap<>(DepositTier.class);
    public static final ModConfigSpec.IntValue FINITE_CYCLE_TICKS;
    public static final ModConfigSpec.IntValue BOTTOMLESS_CYCLE_TICKS;
    public static final ModConfigSpec.DoubleValue DRILL_STRESS_IMPACT;
    public static final ModConfigSpec.IntValue FULL_SPEED_RPM;
    /** Tier sizes before 0.8.0; a config still holding these is moved to the new defaults on load. */
    static final int[] OLD_AMOUNTS = {1024, 4096, 8192, 12288};
    static final int[] AMOUNTS = {128, 256, 512, 768};

    static {
        BUILDER.comment("Finite deposits roll one size tier when first drilled and start with that many units.")
                .push("deposits");
        int[] amounts = AMOUNTS;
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
        FULL_SPEED_RPM = BUILDER
                .comment("RPM at which the drill works at full speed (the cycle times above). Slower speeds drill",
                        "proportionally slower: at half this RPM it takes twice as long per block.")
                .defineInRange("fullSpeedRpm", 256, 1, 1024);
        BUILDER.pop();

        // Spawn rates moved to config/oredeposits-worldgen.json (per biome) in 0.7.0.
    }

    public static final ModConfigSpec SPEC = BUILDER.build();

    /** Moves tier sizes still at the pre-0.8.0 defaults to the new ones. Called when the config loads. */
    public static void migrate() {
        boolean changed = false;
        for (DepositTier tier : DepositTier.values()) {
            ModConfigSpec.IntValue v = TIER_AMOUNTS.get(tier);
            if (v.get() == OLD_AMOUNTS[tier.ordinal()]) {
                v.set(AMOUNTS[tier.ordinal()]);
                changed = true;
            }
        }
        if (changed)
            SPEC.save();
    }

    private Config() {}
}
