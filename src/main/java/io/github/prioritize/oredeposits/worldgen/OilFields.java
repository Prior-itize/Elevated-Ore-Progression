package io.github.prioritize.oredeposits.worldgen;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

/**
 * Oil fields: the oil version of a deposit cluster. The chunk that rolled oil ({@link DepositRolls}) holds the most,
 * and a few of the chunks touching it hold less. Ocean fields have a bottomless middle, like ocean trenches do.
 * Worked out from the seed, so Diesel Generators gets the same answer for a chunk every time it asks.
 */
public final class OilFields {
    /** What Diesel Generators uses for a chunk that never runs out. */
    public static final int BOTTOMLESS = Integer.MAX_VALUE;

    private OilFields() {}

    /** Millibuckets of oil that this chunk starts with; 0 for none. */
    public static int amountAt(ServerLevel level, ChunkPos chunk) {
        int best = 0;
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++) {
                int cx = chunk.x + dx, cz = chunk.z + dz;
                DepositRolls.Roll roll = DepositRolls.at(level, cx, cz);
                if (roll != null && roll.oil())
                    best = Math.max(best, share(level.getSeed(), cx, cz, -dx, -dz, roll.bottomlessOil()));
            }
        return best;
    }

    /** What the field centred on (cx, cz) puts in the chunk at offset (dx, dz) from it. */
    public static int share(long seed, int cx, int cz, int dx, int dz, boolean bottomless) {
        WorldgenConfig.Oil cfg = WorldgenConfig.get().oil();
        double u = DepositRolls.unit(seed, cx + dx, cz + dz, 4);
        if (dx == 0 && dz == 0)
            return bottomless ? BOTTOMLESS : between(cfg.centreMin(), cfg.centreMax(), u);
        int count = between(cfg.satellitesMin(), cfg.satellitesMax() + 1, DepositRolls.unit(seed, cx, cz, 3));
        // The neighbours with the lowest hashes are the satellites.
        int lower = 0;
        long self = DepositRolls.mix(seed, cx + dx, cz + dz, 5);
        for (int ox = -1; ox <= 1; ox++)
            for (int oz = -1; oz <= 1; oz++)
                if ((ox != 0 || oz != 0) && DepositRolls.mix(seed, cx + ox, cz + oz, 5) < self)
                    lower++;
        return lower < count ? between(cfg.satelliteMin(), cfg.satelliteMax(), u) : 0;
    }

    private static int between(int lo, int hi, double u) {
        return hi <= lo ? lo : (int) (lo + u * ((double) hi - lo));
    }
}
