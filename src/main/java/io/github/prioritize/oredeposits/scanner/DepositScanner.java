package io.github.prioritize.oredeposits.scanner;

import java.util.ArrayList;
import java.util.List;

import io.github.prioritize.oredeposits.Config;
import io.github.prioritize.oredeposits.deposit.BottomlessDepositBlock;
import io.github.prioritize.oredeposits.deposit.DepositBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Server side of the Deposit Scanner. While a player holds one, every few ticks this lists the deposits in the
 * chunks around them and sends the list. Finite deposits are found through their block entities; bottomless ones by
 * scanning only the chunk sections whose palette can contain them, so a scan stays cheap.
 */
public final class DepositScanner {
    private static final int MAX_ENTRIES = 1024;

    private DepositScanner() {}

    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional()
                .playToClient(ScanResultPayload.TYPE, ScanResultPayload.CODEC, (payload, ctx) -> ScannerData.accept(payload));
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
                Config.get(Config.SCANNER_RADIUS_CHUNKS), Config.get(Config.SCANNER_SHOWS_BOTTOMLESS)));
    }

    public static ScanResultPayload scan(ServerLevel level, BlockPos centre, int radius, boolean bottomless) {
        ChunkPos mid = new ChunkPos(centre);
        int minX = (mid.x - radius) << 4, minZ = (mid.z - radius) << 4, size = (2 * radius + 1) << 4;
        List<Integer> out = new ArrayList<>();
        for (int cx = mid.x - radius; cx <= mid.x + radius; cx++) {
            for (int cz = mid.z - radius; cz <= mid.z + radius; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null)
                    continue;
                for (BlockEntity be : chunk.getBlockEntities().values())
                    if (be instanceof DepositBlockEntity d && out.size() < MAX_ENTRIES) {
                        BlockPos p = be.getBlockPos();
                        out.add(ScanResultPayload.pack(p.getX() - minX, p.getZ() - minZ, d.getTier().ordinal(), p.getY()));
                    }
                if (bottomless)
                    scanBottomless(chunk, minX, minZ, out);
            }
        }
        return new ScanResultPayload(minX, minZ, size, out.stream().mapToInt(Integer::intValue).toArray());
    }

    private static void scanBottomless(LevelChunk chunk, int minX, int minZ, List<Integer> out) {
        LevelChunkSection[] sections = chunk.getSections();
        int baseX = chunk.getPos().getMinBlockX(), baseZ = chunk.getPos().getMinBlockZ();
        for (int i = 0; i < sections.length; i++) {
            LevelChunkSection section = sections[i];
            if (section.hasOnlyAir() || !section.maybeHas(s -> s.getBlock() instanceof BottomlessDepositBlock))
                continue;
            int baseY = chunk.getSectionYFromSectionIndex(i) << 4;
            for (int y = 0; y < 16; y++)
                for (int z = 0; z < 16; z++)
                    for (int x = 0; x < 16; x++)
                        if (section.getBlockState(x, y, z).getBlock() instanceof BottomlessDepositBlock && out.size() < MAX_ENTRIES)
                            out.add(ScanResultPayload.pack(baseX + x - minX, baseZ + z - minZ,
                                    ScanResultPayload.KIND_BOTTOMLESS, baseY + y));
        }
    }
}
