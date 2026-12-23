package com.supermartijn642.papyrus.fabric;

import com.supermartijn642.papyrus.api.Papyrus;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Either direction: one numbered part of a payload which is too big for a single packet, see {@link PayloadSplitter}.
 */
public record PartPayload(ResourceLocation payload, int index, int count, byte[] data) implements CustomPacketPayload {

    public static final Type<PartPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Papyrus.MODID, "part"));
    public static final StreamCodec<ByteBuf,PartPayload> CODEC = StreamCodec.composite(
        ResourceLocation.STREAM_CODEC, PartPayload::payload,
        ByteBufCodecs.VAR_INT, PartPayload::index,
        ByteBufCodecs.VAR_INT, PartPayload::count,
        ByteBufCodecs.byteArray(PayloadSplitter.CLIENTBOUND_PART_BYTES), PartPayload::data,
        PartPayload::new
    );

    @Override
    public Type<PartPayload> type(){
        return TYPE;
    }
}
