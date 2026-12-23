package com.supermartijn642.papyrus.api.type;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * A version-independent byte buffer for sending values over the network. Value types encode into it, so their codecs
 * work on every Minecraft version and loader.
 */
public final class PapyrusBuffer {

    public static final int DEFAULT_MAX_STRING_BYTES = 262144;

    private byte[] bytes;
    private int writeIndex;
    private int readIndex;

    public PapyrusBuffer(){
        this.bytes = new byte[64];
    }

    private PapyrusBuffer(byte[] bytes){
        this.bytes = bytes;
        this.writeIndex = bytes.length;
    }

    /**
     * A buffer for reading the given bytes.
     */
    public static PapyrusBuffer wrap(byte[] bytes){
        return new PapyrusBuffer(bytes);
    }

    /**
     * The written bytes that weren't read yet.
     */
    public byte[] toByteArray(){
        return Arrays.copyOfRange(this.bytes, this.readIndex, this.writeIndex);
    }

    public int readableBytes(){
        return this.writeIndex - this.readIndex;
    }

    private void ensureWritable(int count){
        if(this.writeIndex + count > this.bytes.length)
            this.bytes = Arrays.copyOf(this.bytes, Math.max(this.bytes.length * 2, this.writeIndex + count));
    }

    private void ensureReadable(int count){
        if(count < 0 || this.readIndex + count > this.writeIndex)
            throw new IllegalStateException("Tried to read " + count + " bytes, but only " + this.readableBytes() + " are left!");
    }

    public PapyrusBuffer writeByte(int value){
        this.ensureWritable(1);
        this.bytes[this.writeIndex++] = (byte)value;
        return this;
    }

    public byte readByte(){
        this.ensureReadable(1);
        return this.bytes[this.readIndex++];
    }

    public PapyrusBuffer writeBoolean(boolean value){
        return this.writeByte(value ? 1 : 0);
    }

    public boolean readBoolean(){
        return this.readByte() != 0;
    }

    public PapyrusBuffer writeInt(int value){
        this.ensureWritable(4);
        for(int i = 3; i >= 0; i--)
            this.bytes[this.writeIndex++] = (byte)(value >>> (i * 8));
        return this;
    }

    public int readInt(){
        this.ensureReadable(4);
        int value = 0;
        for(int i = 0; i < 4; i++)
            value = (value << 8) | (this.bytes[this.readIndex++] & 0xFF);
        return value;
    }

    public PapyrusBuffer writeLong(long value){
        this.ensureWritable(8);
        for(int i = 7; i >= 0; i--)
            this.bytes[this.writeIndex++] = (byte)(value >>> (i * 8));
        return this;
    }

    public long readLong(){
        this.ensureReadable(8);
        long value = 0;
        for(int i = 0; i < 8; i++)
            value = (value << 8) | (this.bytes[this.readIndex++] & 0xFF);
        return value;
    }

    public PapyrusBuffer writeVarInt(int value){
        while((value & ~0x7F) != 0){
            this.writeByte((value & 0x7F) | 0x80);
            value >>>= 7;
        }
        return this.writeByte(value);
    }

    public int readVarInt(){
        int value = 0;
        for(int shift = 0; shift < 35; shift += 7){
            byte b = this.readByte();
            value |= (b & 0x7F) << shift;
            if((b & 0x80) == 0)
                return value;
        }
        throw new IllegalStateException("VarInt is too long!");
    }

    public PapyrusBuffer writeFloat(float value){
        return this.writeInt(Float.floatToIntBits(value));
    }

    public float readFloat(){
        return Float.intBitsToFloat(this.readInt());
    }

    public PapyrusBuffer writeDouble(double value){
        return this.writeLong(Double.doubleToLongBits(value));
    }

    public double readDouble(){
        return Double.longBitsToDouble(this.readLong());
    }

    /**
     * Writes the bytes with their length in front.
     */
    public PapyrusBuffer writeBytes(byte[] value){
        this.writeVarInt(value.length);
        this.ensureWritable(value.length);
        System.arraycopy(value, 0, this.bytes, this.writeIndex, value.length);
        this.writeIndex += value.length;
        return this;
    }

    public byte[] readBytes(int maxLength){
        int length = this.readVarInt();
        if(length > maxLength)
            throw new IllegalStateException("Byte array of length " + length + " is longer than the maximum of " + maxLength + "!");
        this.ensureReadable(length);
        byte[] value = Arrays.copyOfRange(this.bytes, this.readIndex, this.readIndex + length);
        this.readIndex += length;
        return value;
    }

    public PapyrusBuffer writeString(String value){
        return this.writeBytes(value.getBytes(StandardCharsets.UTF_8));
    }

    public String readString(){
        return this.readString(DEFAULT_MAX_STRING_BYTES);
    }

    public String readString(int maxBytes){
        return new String(this.readBytes(maxBytes), StandardCharsets.UTF_8);
    }
}
