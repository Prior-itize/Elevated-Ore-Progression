package io.github.prioritize.oredeposits.scanner;

import java.util.ArrayList;
import java.util.List;

import io.github.prioritize.oredeposits.Config;
import io.github.prioritize.oredeposits.compat.RadarCompat;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Server side of the Prospector's Radar. While a player holds one, every few ticks this sends them the deposits in the
 * chunks around them, looked up in the {@link DepositIndex}.
 */
public final class DepositScanner {
    private static final int MAX_ENTRIES = 1024;

    private DepositScanner() {}

    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("2").optional()
                .playToClient(ScanResultPayload.TYPE, ScanResultPayload.CODEC, (payload, ctx) -> ScannerData.accept(payload))
                .playToClient(GeoScan.Result.TYPE, GeoScan.Result.CODEC, (payload, ctx) -> GeoScan.accept(payload))
                .playToServer(GeoScan.Request.TYPE, GeoScan.Request.CODEC, (payload, ctx) -> {
                    if (ctx.player() instanceof ServerPlayer player)
                        RadarCompat.answer(player, payload);
                });
    }

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !Config.get(Config.SCANNER_ENABLED))
            return;
        int interval = Config.get(Config.SCANNER_INTERVAL_TICKS);
        if (player.tickCount % interval != 0 || !DepositScannerItem.isHolding(player))
            return;
        sendTo(player);
    }

    public static void sendTo(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, scan(player.serverLevel(), player.blockPosition(),
                Config.get(Config.SCANNER_AREA_CHUNKS), Config.get(Config.SCANNER_SHOWS_BOTTOMLESS)));
    }

    /** Every known deposit in an {@code area} x {@code area} square of chunks centred on a block. */
    public static ScanResultPayload scan(ServerLevel level, BlockPos centre, int area, boolean bottomless) {
        // Centred on the nearest chunk border for an even width, and on the player's own chunk for an odd one.
        int half = area / 2, shift = area % 2 == 0 ? 8 : 0;
        int minCx = ((centre.getX() + shift) >> 4) - half, minCz = ((centre.getZ() + shift) >> 4) - half;
        int minX = minCx << 4, minZ = minCz << 4;
        List<ScanResultPayload.Dot> out = new ArrayList<>();
        DepositIndex.get(level).forEach(minCx, minCz, minCx + area - 1, minCz + area - 1, e -> {
            if (out.size() < MAX_ENTRIES && (bottomless || e.kind() != ScanResultPayload.KIND_BOTTOMLESS))
                out.add(new ScanResultPayload.Dot(e.pos().getX() - minX, e.pos().getZ() - minZ, e.pos().getY(), e.kind(),
                        e.mineral().ordinal()));
        });
        return new ScanResultPayload(minX, minZ, area << 4, out);
    }
}
