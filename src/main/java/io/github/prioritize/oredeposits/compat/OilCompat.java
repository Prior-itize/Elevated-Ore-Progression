package io.github.prioritize.oredeposits.compat;

import java.util.Map;
import java.util.function.BiConsumer;

import com.jesz.createdieselgenerators.world.OilChunksSavedData;

import io.github.prioritize.oredeposits.worldgen.DepositRolls;
import io.github.prioritize.oredeposits.worldgen.OilFields;
import io.github.prioritize.oredeposits.worldgen.WorldgenConfig;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

/** Optional support for Create: Diesel Generators' oil chunks. Its classes are only touched when it is installed. */
public final class OilCompat {
    private static final boolean LOADED = ModList.get() != null && ModList.get().isLoaded("createdieselgenerators");

    private OilCompat() {}

    /** Implemented by Diesel Generators' saved data through a mixin: the chunks it has stored an amount for. */
    public interface SavedChunks {
        Map<ChunkPos, Integer> oredeposits$savedChunks();
    }

    public static boolean loaded() {
        return LOADED;
    }

    /** Whether oil fields are ours to place. */
    public static boolean active() {
        return LOADED && WorldgenConfig.get().oil().control();
    }

    public static boolean controls(ServerLevel level) {
        return active() && level.dimension() == Level.OVERWORLD;
    }

    /** Calls {@code out} with every chunk within {@code range} blocks of a point that has oil left, and how much. */
    public static void forEachOilChunk(ServerLevel level, BlockPos centre, int range, BiConsumer<ChunkPos, Integer> out) {
        if (LOADED)
            Impl.forEach(level, centre, range, out);
    }

    static boolean inRange(BlockPos centre, int range, int cx, int cz) {
        double dx = (cx << 4) + 8 - centre.getX(), dz = (cz << 4) + 8 - centre.getZ();
        return dx * dx + dz * dz <= (double) range * range;
    }

    private static final class Impl {
        static void forEach(ServerLevel level, BlockPos centre, int range, BiConsumer<ChunkPos, Integer> out) {
            OilChunksSavedData data = OilChunksSavedData.load(level);
            java.util.Set<ChunkPos> seen = new java.util.HashSet<>();
            ((SavedChunks) data).oredeposits$savedChunks().keySet().forEach(c -> {
                if (inRange(centre, range, c.x, c.z))
                    seen.add(c);
            });
            int minX = (centre.getX() - range) >> 4, maxX = (centre.getX() + range) >> 4;
            int minZ = (centre.getZ() - range) >> 4, maxZ = (centre.getZ() + range) >> 4;
            if (controls(level)) {
                for (int cx = minX - 1; cx <= maxX + 1; cx++)
                    for (int cz = minZ - 1; cz <= maxZ + 1; cz++) {
                        DepositRolls.Roll roll = DepositRolls.at(level, cx, cz);
                        if (roll == null || !roll.oil())
                            continue;
                        for (int dx = -1; dx <= 1; dx++)
                            for (int dz = -1; dz <= 1; dz++)
                                if (inRange(centre, range, cx + dx, cz + dz))
                                    seen.add(new ChunkPos(cx + dx, cz + dz));
                    }
            }
            // Otherwise only tapped chunks show: Diesel Generators' own rules are far too slow to ask for a whole map.
            for (ChunkPos c : seen) {
                int amount = data.getChunkOilAmount(c);
                if (amount > 0)
                    out.accept(c, amount);
            }
        }
    }

    /** True for an amount Diesel Generators never runs out of. */
    public static boolean bottomless(int amount) {
        return amount == OilFields.BOTTOMLESS;
    }
}
