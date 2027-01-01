package io.github.prioritize.oredeposits.control;

import java.util.List;

import io.github.prioritize.oredeposits.OreDepositsMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server to client: the items this player's recipe viewer should hide. Empty for operators. */
public record DisabledItemsPayload(List<ResourceLocation> hidden) implements CustomPacketPayload {
    public static final Type<DisabledItemsPayload> TYPE = new Type<>(OreDepositsMod.id("disabled_items"));
    public static final StreamCodec<ByteBuf, DisabledItemsPayload> CODEC = ResourceLocation.STREAM_CODEC
            .apply(ByteBufCodecs.list()).map(DisabledItemsPayload::new, DisabledItemsPayload::hidden);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
