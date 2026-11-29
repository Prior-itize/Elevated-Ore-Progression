package io.github.prioritize.oredeposits.deposit;

import java.util.Locale;

import io.github.prioritize.oredeposits.Config;

import net.minecraft.util.RandomSource;

/** Size tiers for finite deposits. Each deposit block rolls one tier and starts with that many units. */
public enum DepositTier {
    SMALL,
    MODERATE,
    LARGE,
    GIGANTIC;

    public int amount() {
        return Config.get(Config.TIER_AMOUNTS.get(this));
    }

    public int weight() {
        return Config.get(Config.TIER_WEIGHTS.get(this));
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String translationKey() {
        return "oredeposits.tier." + id();
    }

    public static DepositTier roll(RandomSource random) {
        int total = 0;
        for (DepositTier t : values())
            total += Math.max(0, t.weight());
        if (total <= 0)
            return MODERATE;
        int r = random.nextInt(total);
        for (DepositTier t : values()) {
            r -= Math.max(0, t.weight());
            if (r < 0)
                return t;
        }
        return GIGANTIC;
    }

    public static DepositTier byOrdinal(int ordinal) {
        DepositTier[] v = values();
        return ordinal >= 0 && ordinal < v.length ? v[ordinal] : MODERATE;
    }
}
