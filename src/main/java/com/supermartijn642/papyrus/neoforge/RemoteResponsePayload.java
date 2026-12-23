package com.supermartijn642.papyrus.neoforge;

import com.supermartijn642.papyrus.api.Papyrus;
import com.supermartijn642.papyrus.core.remote.RemoteProtocol;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * The server's answer to a {@link RemoteRequestPayload}, as written by the core.
 */
public record RemoteResponsePayload(byte[] data) implements CustomPacketPayload {

    public static final Type<RemoteResponsePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Papyrus.MODID, "remote_response"));
    public static final StreamCodec<ByteBuf,RemoteResponsePayload> CODEC = StreamCodec.composite(
        ByteBufCodecs.byteArray(RemoteProtocol.MAX_RESPONSE_BYTES), RemoteResponsePayload::data,
        RemoteResponsePayload::new
    );

    @Override
    public Type<RemoteResponsePayload> type(){
        return TYPE;
    }
}
