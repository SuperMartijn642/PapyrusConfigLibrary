package com.supermartijn642.papyrus.fabric;

import com.supermartijn642.papyrus.core.PapyrusCore;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

/**
 * Minecraft takes custom payloads of at most 32767 bytes towards the server and 1048576 bytes towards the client, and
 * this Fabric API doesn't split bigger ones. A payload which doesn't fit is sent as numbered parts, and put together
 * again on the other side.
 */
public class PayloadSplitter {

    public static final int SERVERBOUND_PART_BYTES = 32000, CLIENTBOUND_PART_BYTES = 1000000;
    /**
     * Room for what a payload holds besides its byte array, like a config id.
     */
    static final int OTHER_FIELDS_BYTES = 128 * 1024;

    /**
     * Sends the payload, as parts when it is bigger than a part. Only call this on the main thread of the sending side,
     * so the parts of two payloads don't mix.
     * @param partBytes the most bytes of a part, for the direction of the payload
     */
    public static <T extends CustomPacketPayload> void send(Consumer<CustomPacketPayload> sender, int partBytes, T payload, StreamCodec<ByteBuf,T> codec){
        ByteBuf buffer = Unpooled.buffer();
        codec.encode(buffer, payload);
        if(buffer.readableBytes() <= partBytes){
            sender.accept(payload);
            return;
        }
        byte[] bytes = new byte[buffer.readableBytes()];
        buffer.readBytes(bytes);
        for(PartPayload part : split(payload.type().id(), bytes, partBytes))
            sender.accept(part);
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
    static <T> void receive(PartPayload part, AtomicReference<Assembly> attribute, int maxBytes, StreamCodec<ByteBuf,T> codec, Consumer<T> handler){
        byte[] bytes = join(part, attribute, maxBytes);
        if(bytes == null)
            return;
        T payload;
        try{
            payload = codec.decode(Unpooled.wrappedBuffer(bytes));
        }catch(Exception e){
            PapyrusCore.LOGGER.error("Failed to read the payload '" + part.payload() + "' sent in parts!", e);
            return;
        }
        handler.accept(payload);
    }

    /**
     * @return the bytes of the whole payload if this was its last part, null otherwise
     */
    static byte[] join(PartPayload part, AtomicReference<Assembly> attribute, int maxBytes){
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
