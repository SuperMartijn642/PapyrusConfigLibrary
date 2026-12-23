package com.supermartijn642.papyrus.neoforge;

import com.supermartijn642.papyrus.api.Papyrus;
import com.supermartijn642.papyrus.core.remote.RemoteProtocol;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * A request of a player's config screen: the server's values of a mod, or edits to save, as written by the core.
 */
public record RemoteRequestPayload(byte[] data) implements CustomPacketPayload {

    public static final Type<RemoteRequestPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Papyrus.MODID, "remote_request"));
    public static final StreamCodec<ByteBuf,RemoteRequestPayload> CODEC = StreamCodec.composite(
        ByteBufCodecs.byteArray(RemoteProtocol.MAX_REQUEST_BYTES), RemoteRequestPayload::data,
        RemoteRequestPayload::new
    );

    @Override
    public Type<RemoteRequestPayload> type(){
        return TYPE;
    }
}
