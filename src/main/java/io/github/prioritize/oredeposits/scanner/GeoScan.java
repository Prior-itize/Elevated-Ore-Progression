package io.github.prioritize.oredeposits.scanner;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import io.github.prioritize.oredeposits.OreDepositsMod;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * What a radar with a Geophysical Radar Plate sees underground. A client that is drawing a monitor asks for the scan
 * of each radar on it; the server answers if that radar really has a plate. Plain data, so it loads on both sides and
 * without Create: Radars.
 */
public final class GeoScan {
    private GeoScan() {}

    /** Client to server: the scan of one radar shown on one monitor. */
    public record Request(BlockPos monitor, BlockPos radar) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(OreDepositsMod.id("geo_scan_request"));
        public static final StreamCodec<ByteBuf, Request> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Request::monitor, BlockPos.STREAM_CODEC, Request::radar, Request::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** A chunk with oil, {@code dx/dz} chunks from the scan's corner chunk. */
    public record OilChunk(int dx, int dz, boolean bottomless) {
        static final StreamCodec<ByteBuf, OilChunk> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, OilChunk::dx,
                ByteBufCodecs.VAR_INT, OilChunk::dz, ByteBufCodecs.BOOL, OilChunk::bottomless, OilChunk::new);
    }

    /** Server to client. {@code plate} is false when the radar has no geophysical plate; the rest is empty then. */
    public record Result(BlockPos radar, boolean plate, int minX, int minZ, List<ScanResultPayload.Dot> dots,
                         List<OilChunk> oil) implements CustomPacketPayload {
        public static final Type<Result> TYPE = new Type<>(OreDepositsMod.id("geo_scan_result"));
        public static final StreamCodec<ByteBuf, Result> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Result::radar, ByteBufCodecs.BOOL, Result::plate,
                ByteBufCodecs.VAR_INT, Result::minX, ByteBufCodecs.VAR_INT, Result::minZ,
                ScanResultPayload.Dot.LIST, Result::dots,
                OilChunk.CODEC.apply(ByteBufCodecs.collection(ArrayList::new)), Result::oil, Result::new);

        public static Result none(BlockPos radar) {
            return new Result(radar, false, 0, 0, List.of(), List.of());
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    // ---- client side: the latest scan per radar

    private static final Map<BlockPos, Result> LATEST = new ConcurrentHashMap<>();

    public static void accept(Result result) {
        LATEST.put(result.radar(), result);
    }

    @org.jetbrains.annotations.Nullable
    public static Result latest(BlockPos radar) {
        return LATEST.get(radar);
    }

    public static void clear() {
        LATEST.clear();
    }
}
