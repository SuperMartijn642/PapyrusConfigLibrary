package com.supermartijn642.papyrus.neoforge;

import com.supermartijn642.papyrus.api.Papyrus;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Client to server, play phase: the client values marked to be sent to the server ({@code PapyrusCore.writeClientValues}).
 */
public record ClientValuesPayload(byte[] data) implements CustomPacketPayload {

    public static final int MAX_BYTES = 1024 * 1024;
    public static final CustomPacketPayload.Type<ClientValuesPayload> TYPE = new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Papyrus.MODID, "client_values"));
    public static final StreamCodec<ByteBuf,ClientValuesPayload> CODEC = StreamCodec.composite(
        ByteBufCodecs.byteArray(MAX_BYTES), ClientValuesPayload::data,
        ClientValuesPayload::new
    );

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type(){
        return TYPE;
    }
}
