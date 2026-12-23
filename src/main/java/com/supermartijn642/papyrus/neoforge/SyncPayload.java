package com.supermartijn642.papyrus.neoforge;

import com.supermartijn642.papyrus.api.Papyrus;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Server to client, configuration and play phase: the synced values of one config ({@code PapyrusCore.writeSync}).
 */
public record SyncPayload(String configId, byte[] data) implements CustomPacketPayload {

    public static final int MAX_BYTES = 4 * 1024 * 1024;
    public static final CustomPacketPayload.Type<SyncPayload> TYPE = new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Papyrus.MODID, "sync"));
    public static final StreamCodec<ByteBuf,SyncPayload> CODEC = StreamCodec.composite(
        ByteBufCodecs.STRING_UTF8, SyncPayload::configId,
        ByteBufCodecs.byteArray(MAX_BYTES), SyncPayload::data,
        SyncPayload::new
    );

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type(){
        return TYPE;
    }
}
