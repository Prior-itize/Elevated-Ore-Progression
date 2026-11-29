package io.github.prioritize.oredeposits.scanner;

import io.github.prioritize.oredeposits.OreDepositsMod;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server to client: deposits in the scanned square. {@code minX/minZ} is the square's north-west corner (block
 * coordinates), {@code size} its width in blocks. Each entry packs dx (8 bits), dz (8 bits), kind (3 bits: size tier
 * 0-3, or 4 for bottomless) and y + 2048 (12 bits).
 */
public record ScanResultPayload(int minX, int minZ, int size, int[] entries) implements CustomPacketPayload {
    public static final Type<ScanResultPayload> TYPE = new Type<>(OreDepositsMod.id("scan_result"));
    public static final int KIND_BOTTOMLESS = 4;

    public static final StreamCodec<ByteBuf, ScanResultPayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                ByteBufCodecs.VAR_INT.encode(buf, p.minX);
                ByteBufCodecs.VAR_INT.encode(buf, p.minZ);
                ByteBufCodecs.VAR_INT.encode(buf, p.size);
                ByteBufCodecs.VAR_INT.encode(buf, p.entries.length);
                for (int e : p.entries)
                    buf.writeInt(e);
            },
            buf -> {
                int minX = ByteBufCodecs.VAR_INT.decode(buf), minZ = ByteBufCodecs.VAR_INT.decode(buf);
                int size = ByteBufCodecs.VAR_INT.decode(buf);
                int n = Math.min(ByteBufCodecs.VAR_INT.decode(buf), 4096);
                int[] entries = new int[n];
                for (int i = 0; i < n; i++)
                    entries[i] = buf.readInt();
                return new ScanResultPayload(minX, minZ, size, entries);
            });

    public static int pack(int dx, int dz, int kind, int y) {
        return (dx & 0xFF) | (dz & 0xFF) << 8 | (kind & 0x7) << 16 | ((y + 2048) & 0xFFF) << 19;
    }

    public static int dx(int e) { return e & 0xFF; }
    public static int dz(int e) { return (e >> 8) & 0xFF; }
    public static int kind(int e) { return (e >> 16) & 0x7; }
    public static int y(int e) { return ((e >>> 19) & 0xFFF) - 2048; }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
