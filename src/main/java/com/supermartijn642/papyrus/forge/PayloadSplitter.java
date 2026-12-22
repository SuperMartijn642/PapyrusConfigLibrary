package com.supermartijn642.papyrus.forge;

import com.supermartijn642.papyrus.api.Papyrus;
import com.supermartijn642.papyrus.core.PapyrusCore;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.util.Attribute;
import io.netty.util.AttributeKey;
import net.minecraft.network.Connection;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.event.network.CustomPayloadEvent;
import net.minecraftforge.network.Channel;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * Minecraft takes custom payloads of at most 32767 bytes towards the server and 1048576 bytes towards the client, and
 * Forge doesn't split bigger ones. A payload which doesn't fit is sent as numbered parts, and put together again on the
 * other side.
 */
class PayloadSplitter {

    static final int SERVERBOUND_PART_BYTES = 32000, CLIENTBOUND_PART_BYTES = 1000000;
    /**
     * Room for what a payload holds besides its byte array, like a config id.
     */
    static final int OTHER_FIELDS_BYTES = 128 * 1024;
    /**
     * The payload being received. It is kept on the connection, so it is gone when the player leaves.
     */
    static final AttributeKey<Assembly> ASSEMBLY = AttributeKey.valueOf(Papyrus.MODID + ":assembly");

    static <T extends CustomPacketPayload> void send(Channel<CustomPacketPayload> channel, Connection connection, T payload, StreamCodec<ByteBuf,T> codec){
        int partBytes = connection.getSending() == PacketFlow.SERVERBOUND ? SERVERBOUND_PART_BYTES : CLIENTBOUND_PART_BYTES;
        ByteBuf buffer = Unpooled.buffer();
        codec.encode(buffer, payload);
        // The parts of two payloads must not mix
        synchronized(connection){
            if(buffer.readableBytes() <= partBytes){
                channel.send(payload, connection);
                return;
            }
            byte[] bytes = new byte[buffer.readableBytes()];
            buffer.readBytes(bytes);
            for(PartPayload part : split(payload.type().id(), bytes, partBytes))
                channel.send(part, connection);
        }
    }

    static List<PartPayload> split(ResourceLocation payload, byte[] bytes, int partBytes){
        int count = (bytes.length + partBytes - 1) / partBytes;
        List<PartPayload> parts = new ArrayList<>(count);
        for(int index = 0; index < count; index++)
            parts.add(new PartPayload(payload, index, count, Arrays.copyOfRange(bytes, index * partBytes, Math.min((index + 1) * partBytes, bytes.length))));
        return parts;
    }

    /**
     * Takes a part on the main thread, and passes the payload on once its last part is in.
     * @param maxBytes the most bytes the payload's byte array can have
     */
    static <T> void receive(PartPayload part, CustomPayloadEvent.Context context, int maxBytes, StreamCodec<ByteBuf,T> codec, BiConsumer<T,CustomPayloadEvent.Context> handler){
        byte[] bytes = join(part, context.attr(ASSEMBLY), maxBytes);
        if(bytes == null)
            return;
        T payload;
        try{
            payload = codec.decode(Unpooled.wrappedBuffer(bytes));
        }catch(Exception e){
            PapyrusCore.LOGGER.error("Failed to read the payload '" + part.payload() + "' sent in parts!", e);
            return;
        }
        handler.accept(payload, context);
    }

    /**
     * @return the bytes of the whole payload if this was its last part, null otherwise
     */
    static byte[] join(PartPayload part, Attribute<Assembly> attribute, int maxBytes){
        Assembly assembly = part.index() == 0 ? new Assembly(part) : attribute.get();
        // The rest of a payload which was dropped
        if(assembly == null)
            return null;
        if(!assembly.matches(part) || assembly.bytes.size() + part.data().length > maxBytes + OTHER_FIELDS_BYTES){
            attribute.set(null);
            PapyrusCore.LOGGER.error("Dropped the payload '" + part.payload() + "', a part of it doesn't fit the parts before it or it is too big!");
            return null;
        }
        assembly.add(part);
        if(assembly.next < assembly.count){
            attribute.set(assembly);
            return null;
        }
        attribute.set(null);
        return assembly.bytes.toByteArray();
    }

    static class Assembly {

        private final ResourceLocation payload;
        private final int count;
        private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        private int next = 0;

        private Assembly(PartPayload first){
            this.payload = first.payload();
            this.count = first.count();
        }

        private boolean matches(PartPayload part){
            return this.payload.equals(part.payload()) && this.count == part.count() && this.next == part.index();
        }

        private void add(PartPayload part){
            this.bytes.writeBytes(part.data());
            this.next++;
        }
    }
}
