package io.github.prioritize.oredeposits.scanner;

import java.util.ArrayList;
import java.util.List;

import io.github.prioritize.oredeposits.OreDepositsMod;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server to client: deposits in the square the handheld radar scanned. {@code minX/minZ} is the square's north-west
 * corner (block coordinates) and {@code size} its width in blocks.
 */
public record ScanResultPayload(int minX, int minZ, int size, List<Dot> dots) implements CustomPacketPayload {
    public static final Type<ScanResultPayload> TYPE = new Type<>(OreDepositsMod.id("scan_result"));
    public static final int KIND_BOTTOMLESS = 4;

    /** A deposit, {@code dx/dz} blocks from the corner the list is measured from. {@code mineral} is an ordinal. */
    public record Dot(int dx, int dz, int y, int kind, int mineral) {
        public static final StreamCodec<ByteBuf, Dot> CODEC = StreamCodec.of((buf, d) -> {
            ByteBufCodecs.VAR_INT.encode(buf, d.dx);
            ByteBufCodecs.VAR_INT.encode(buf, d.dz);
            buf.writeShort(d.y);
            buf.writeByte(d.kind | d.mineral << 4);
        }, buf -> {
            int dx = ByteBufCodecs.VAR_INT.decode(buf), dz = ByteBufCodecs.VAR_INT.decode(buf), y = buf.readShort();
            int packed = buf.readUnsignedByte();
            return new Dot(dx, dz, y, packed & 15, packed >> 4);
        });
        public static final StreamCodec<ByteBuf, List<Dot>> LIST = CODEC.apply(ByteBufCodecs.collection(ArrayList::new));
    }

    public static final StreamCodec<ByteBuf, ScanResultPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ScanResultPayload::minX,
            ByteBufCodecs.VAR_INT, ScanResultPayload::minZ,
            ByteBufCodecs.VAR_INT, ScanResultPayload::size,
            Dot.LIST, ScanResultPayload::dots,
            ScanResultPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
