package io.github.prioritize.oredeposits.mixin;

import java.util.Map;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.jesz.createdieselgenerators.world.OilChunksSavedData;

import io.github.prioritize.oredeposits.compat.OilCompat;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

/**
 * Create: Diesel Generators works out a chunk's untouched oil in one method; this answers it with our oil fields in the
 * overworld. Chunks it has saved an amount for (pumped, or set with its command) never reach that method.
 */
@Mixin(OilChunksSavedData.class)
public abstract class OilChunksMixin implements OilCompat.SavedChunks {
    @Accessor("chunks")
    @Override
    public abstract Map<ChunkPos, Integer> oredeposits$savedChunks();

    @Inject(method = "getBaseOilAmount", at = @At("HEAD"), cancellable = true)
    private static void oredeposits$oilFields(ServerLevel level, ChunkPos chunk, CallbackInfoReturnable<Integer> cir) {
        if (OilCompat.controls(level))
            cir.setReturnValue(io.github.prioritize.oredeposits.worldgen.OilFields.amountAt(level, chunk));
    }
}
