package io.github.prioritize.oredeposits.compat.radar;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.happysg.radar.api.monitor.MonitorRadarSnapshot;
import com.happysg.radar.block.monitor.MonitorBlockEntity;
import com.happysg.radar.block.radar.bearing.RadarBearingBlockEntity;
import com.happysg.radar.block.radar.skyradar.SkyRadarBlockEntity;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.contraptions.Contraption;

import io.github.prioritize.oredeposits.compat.OilCompat;
import io.github.prioritize.oredeposits.scanner.DepositIndex;
import io.github.prioritize.oredeposits.scanner.GeoScan;
import io.github.prioritize.oredeposits.scanner.ScanResultPayload;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/** Scans for radars that have a Geophysical Radar Plate. */
public final class GeoRadarServer {
    private static final int CACHE_TICKS = 20, MAX_ENTRIES = 8192;

    private record Cached(long time, GeoScan.Result result) {}

    private static final Map<GlobalPos, Cached> CACHE = new HashMap<>();

    private GeoRadarServer() {}

    public static void answer(ServerPlayer player, GeoScan.Request request) {
        ServerLevel level = player.serverLevel();
        // Only loaded monitors (a monitor on a ship is loaded around whoever sees the ship), and only radars on them.
        if (!level.isLoaded(request.monitor()) || !(level.getBlockEntity(request.monitor()) instanceof MonitorBlockEntity monitor))
            return;
        for (MonitorRadarSnapshot radar : monitor.getRunningRadarSnapshots())
            if (radar.radarPos().equals(request.radar())) {
                PacketDistributor.sendToPlayer(player, scan(level, radar.radarPos(), radar.center(), radar.range()));
                return;
            }
    }

    /** Public for the game tests. */
    public static GeoScan.Result scan(ServerLevel level, BlockPos radar, Vec3 centre, float range) {
        GlobalPos key = GlobalPos.of(level.dimension(), radar);
        long now = level.getGameTime();
        Cached cached = CACHE.get(key);
        if (cached != null && now >= cached.time && now - cached.time < CACHE_TICKS)
            return cached.result;
        GeoScan.Result result = hasPlate(level, radar) ? read(level, radar, centre, (int) range) : GeoScan.Result.none(radar);
        CACHE.values().removeIf(c -> Math.abs(now - c.time) > 200);
        CACHE.put(key, new Cached(now, result));
        return result;
    }

    private static GeoScan.Result read(ServerLevel level, BlockPos radar, Vec3 centre, int range) {
        BlockPos at = BlockPos.containing(centre);
        int minCx = (at.getX() - range) >> 4, minCz = (at.getZ() - range) >> 4;
        int maxCx = (at.getX() + range) >> 4, maxCz = (at.getZ() + range) >> 4;
        int minX = minCx << 4, minZ = minCz << 4;
        List<ScanResultPayload.Dot> dots = new ArrayList<>();
        DepositIndex.get(level).forEach(minCx, minCz, maxCx, maxCz, e -> {
            double dx = e.pos().getX() + 0.5 - centre.x, dz = e.pos().getZ() + 0.5 - centre.z;
            if (dots.size() < MAX_ENTRIES && dx * dx + dz * dz <= (double) range * range)
                dots.add(new ScanResultPayload.Dot(e.pos().getX() - minX, e.pos().getZ() - minZ, e.pos().getY(), e.kind(),
                        e.mineral().ordinal()));
        });
        List<GeoScan.OilChunk> oil = new ArrayList<>();
        OilCompat.forEachOilChunk(level, at, range, (chunk, amount) -> {
            if (oil.size() < MAX_ENTRIES)
                oil.add(new GeoScan.OilChunk(chunk.x - minCx, chunk.z - minCz, OilCompat.bottomless(amount)));
        });
        return new GeoScan.Result(radar, true, minX, minZ, dots, oil);
    }

    /**
     * Whether the radar at a position has one of our plates. Goes through the contraption entity: the radars' own
     * getContraption() is empty after a world reload, because Create loads the assembly back as a plain bearing one.
     */
    public static boolean hasPlate(ServerLevel level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        AbstractContraptionEntity entity = null;
        if (be instanceof RadarBearingBlockEntity bearing)
            entity = bearing.getMovedContraption();
        else if (be instanceof SkyRadarBlockEntity sky)
            entity = level.getEntitiesOfClass(AbstractContraptionEntity.class, new AABB(pos).inflate(8), sky::isAttachedTo)
                    .stream().findFirst().orElse(null);
        return entity != null && entity.getContraption() != null && hasPlate(entity.getContraption());
    }

    public static boolean hasPlate(Contraption contraption) {
        return contraption.getBlocks().values().stream()
                .anyMatch(info -> info.state().getBlock() instanceof GeophysicalRadarPlateBlock);
    }
}
