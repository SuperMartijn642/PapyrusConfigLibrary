package com.supermartijn642.papyrus.forge;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.util.Attribute;
import io.netty.util.DefaultAttributeMap;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Splitting payloads which are too big for one packet, and putting them together again.
 */
class PayloadSplitterTest {

    private static final ResourceLocation SYNC = ResourceLocation.fromNamespaceAndPath("papyrus", "sync"), OTHER = ResourceLocation.fromNamespaceAndPath("papyrus", "other");
    private static final int MAX_BYTES = 4 * 1024 * 1024;

    private final Attribute<PayloadSplitter.Assembly> attribute = new DefaultAttributeMap().attr(PayloadSplitter.ASSEMBLY);

    private static byte[] bytes(int length){
        byte[] bytes = new byte[length];
        new Random(length).nextBytes(bytes);
        return bytes;
    }

    /**
     * Sends the part through its codec, like the network does.
     */
    private static PartPayload send(PartPayload part, int maxPacketBytes){
        ByteBuf buffer = Unpooled.buffer();
        PartPayload.CODEC.encode(buffer, part);
        assertTrue(buffer.readableBytes() <= maxPacketBytes, "a part takes " + buffer.readableBytes() + " bytes");
        PartPayload result = PartPayload.CODEC.decode(buffer);
        assertEquals(0, buffer.readableBytes());
        return result;
    }

    private void roundTrip(int length, int partBytes, int maxPacketBytes, int expectedParts){
        byte[] bytes = bytes(length);
        List<PartPayload> parts = PayloadSplitter.split(SYNC, bytes, partBytes);
        assertEquals(expectedParts, parts.size());
        for(int i = 0; i < parts.size(); i++){
            byte[] result = PayloadSplitter.join(send(parts.get(i), maxPacketBytes), this.attribute, MAX_BYTES);
            if(i < parts.size() - 1)
                assertNull(result);
            else
                assertArrayEquals(bytes, result);
        }
        assertNull(this.attribute.get());
    }

    @Test
    void partsFitTheirPacketsAndGiveTheSameBytes(){
        this.roundTrip(PayloadSplitter.SERVERBOUND_PART_BYTES + 1, PayloadSplitter.SERVERBOUND_PART_BYTES, 32767, 2);
        this.roundTrip(PayloadSplitter.SERVERBOUND_PART_BYTES * 3, PayloadSplitter.SERVERBOUND_PART_BYTES, 32767, 3);
        this.roundTrip(PayloadSplitter.CLIENTBOUND_PART_BYTES + 1, PayloadSplitter.CLIENTBOUND_PART_BYTES, 1048576, 2);
        this.roundTrip(MAX_BYTES, PayloadSplitter.CLIENTBOUND_PART_BYTES, 1048576, 5);
    }

    @Test
    void aSecondPayloadStartsOver(){
        List<PartPayload> first = PayloadSplitter.split(SYNC, bytes(250), 100), second = PayloadSplitter.split(OTHER, bytes(150), 100);
        assertNull(PayloadSplitter.join(first.get(0), this.attribute, MAX_BYTES));
        assertNull(PayloadSplitter.join(second.get(0), this.attribute, MAX_BYTES));
        assertArrayEquals(bytes(150), PayloadSplitter.join(second.get(1), this.attribute, MAX_BYTES));
    }

    @Test
    void partsWhichDoNotFollowAreDropped(){
        List<PartPayload> parts = PayloadSplitter.split(SYNC, bytes(350), 100);
        assertNull(PayloadSplitter.join(parts.get(1), this.attribute, MAX_BYTES));
        assertNull(this.attribute.get());

        assertNull(PayloadSplitter.join(parts.get(0), this.attribute, MAX_BYTES));
        assertNotNull(this.attribute.get());
        assertNull(PayloadSplitter.join(parts.get(2), this.attribute, MAX_BYTES));
        assertNull(this.attribute.get());
        assertNull(PayloadSplitter.join(parts.get(3), this.attribute, MAX_BYTES));
    }

    @Test
    void tooManyBytesAreDropped(){
        int max = 1000, length = max + PayloadSplitter.OTHER_FIELDS_BYTES + 1;
        List<PartPayload> parts = PayloadSplitter.split(SYNC, bytes(length), PayloadSplitter.SERVERBOUND_PART_BYTES);
        for(PartPayload part : parts)
            assertNull(PayloadSplitter.join(part, this.attribute, max));
        assertNull(this.attribute.get());
    }
}
