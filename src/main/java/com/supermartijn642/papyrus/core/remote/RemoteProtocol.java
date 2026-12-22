package com.supermartijn642.papyrus.core.remote;

import com.supermartijn642.papyrus.api.type.PapyrusBuffer;
import com.supermartijn642.papyrus.core.config.ConfigManager;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * The messages of remote editing and how they are written: a client asks for a mod's values or saves edits, and the
 * server answers each request once. The loader carries them as bytes.
 */
public final class RemoteProtocol {

    /**
     * The largest request and response. Values that don't fit in a response are left out.
     */
    public static final int MAX_REQUEST_BYTES = 1024 * 1024, MAX_RESPONSE_BYTES = 1024 * 1024;
    public static final int MAX_EDITS = 4096;
    static final int MAX_NAME_BYTES = 256;
    private static final int MAX_MODID_BYTES = 256;
    private static final int MAX_TEXT_CHARACTERS = 500, MAX_TEXT_BYTES = MAX_TEXT_CHARACTERS * 4;
    /**
     * Kept free for the entry counts and the header.
     */
    private static final int HEADER_BYTES = 64;
    private static final byte FETCH = 0, SAVE = 1;

    private RemoteProtocol(){
    }

    /**
     * How a request ended. The last two are only given by the client itself.
     */
    public enum Status {
        OK, CONFLICT, INVALID, FAILED, NOT_ALLOWED, DISABLED, BUSY, ERROR, DISCONNECTED, TIMED_OUT;

        /**
         * Whether the server lets the player edit the mod's values.
         */
        public boolean isAllowed(){
            return this == OK || this == CONFLICT || this == INVALID || this == FAILED;
        }
    }

    /**
     * What a client asks: the mod's values, or with edits, to save those.
     *
     * @param edits null to ask for the values
     */
    public record Request(int id, String modid, List<Edit> edits) {
    }

    /**
     * A value to save.
     *
     * @param world    whether this is the value for the open world only, else the one in the config file
     * @param fileOnly for the config file, whether the player knows that the open world can use another value; else it is a
     *                 conflict when the world got its own value meanwhile, as the edit wouldn't do anything
     * @param base  the stored value the player started from, to notice changes made meanwhile; for the world, null when it
     *              had no value of its own
     * @param value the new value; for the world, null to use the config file's value again
     */
    public record Edit(String configId, String path, boolean world, boolean fileOnly, byte[] base, byte[] value) {
    }

    /**
     * A value as the server has it.
     *
     * @param stored       the value in the server's config file, or its default
     * @param pending      the value that applies after a restart, or null
     * @param defaultValue the server's default when it differs from the mod's, or null
     * @param perWorld     whether the open world can have its own value
     * @param worldValue   the open world's own value, or null when it uses the config file's
     */
    public record RemoteValue(String configId, String path, byte[] stored, byte[] pending, byte[] defaultValue, boolean perWorld, byte[] worldValue) {
    }

    /**
     * A value that changed on the server after the player's screen read it.
     *
     * @param world     whether this is about the open world's own value
     * @param changedBy who changed it, or null when that isn't known
     * @param current   the value stored now; for the world, null when it has no value of its own
     */
    public record Conflict(String configId, String path, boolean world, String changedBy, byte[] current) {
    }

    /**
     * A value the server refused.
     *
     * @param world whether this is about the open world's own value
     */
    public record Problem(String configId, String path, boolean world, String text) {
    }

    /**
     * The server's answer.
     *
     * @param dedicated   whether it's a dedicated server instead of a player's world that is open to others
     * @param values      the mod's values, for {@link Status#OK} and {@link Status#FAILED}
     * @param failedFiles the config files that couldn't be written, relative to the config folder or the world's folder
     */
    public record Response(int id, Status status, boolean dedicated, List<RemoteValue> values, List<Conflict> conflicts, List<Problem> problems,
                           List<String> failedFiles) {

        public static Response of(int id, Status status){
            return new Response(id, status, false, List.of(), List.of(), List.of(), List.of());
        }
    }

    /**
     * A request that couldn't be read, with its id when that much could be.
     */
    public static final class MalformedRequestException extends Exception {

        private final int id;

        private MalformedRequestException(int id, String message){
            super(message);
            this.id = id;
        }

        /**
         * The request's id, or -1.
         */
        public int getId(){
            return this.id;
        }
    }

    public static byte[] writeRequest(Request request){
        PapyrusBuffer buffer = new PapyrusBuffer();
        buffer.writeInt(request.id());
        buffer.writeByte(request.edits() == null ? FETCH : SAVE);
        buffer.writeString(request.modid());
        if(request.edits() != null){
            buffer.writeVarInt(request.edits().size());
            for(Edit edit : request.edits()){
                buffer.writeString(edit.configId());
                buffer.writeString(edit.path());
                buffer.writeBoolean(edit.world());
                buffer.writeBoolean(edit.fileOnly());
                writeOptional(buffer, edit.base());
                writeOptional(buffer, edit.value());
            }
        }
        return buffer.toByteArray();
    }

    /**
     * The id of a request without reading the rest, or -1.
     */
    public static int readRequestId(byte[] data){
        return data.length < Integer.BYTES ? -1 : PapyrusBuffer.wrap(data).readInt();
    }

    /**
     * Reads a request as untrusted input.
     */
    public static Request readRequest(byte[] data) throws MalformedRequestException{
        if(data.length > MAX_REQUEST_BYTES)
            throw new MalformedRequestException(-1, "Request of " + data.length + " bytes is too large");
        int id = -1;
        try{
            PapyrusBuffer buffer = PapyrusBuffer.wrap(data);
            id = buffer.readInt();
            byte type = buffer.readByte();
            if(type != FETCH && type != SAVE)
                throw new IllegalStateException("Unknown request type " + type);
            String modid = buffer.readString(MAX_MODID_BYTES);
            List<Edit> edits = null;
            if(type == SAVE){
                int count = readCount(buffer, MAX_EDITS);
                edits = new ArrayList<>();
                for(int i = 0; i < count; i++){
                    Edit edit = new Edit(
                        buffer.readString(ConfigManager.MAX_CONFIG_ID_BYTES), buffer.readString(ConfigManager.MAX_PATH_BYTES), buffer.readBoolean(), buffer.readBoolean(),
                        readOptional(buffer, MAX_REQUEST_BYTES), readOptional(buffer, MAX_REQUEST_BYTES)
                    );
                    if(!edit.world() && (edit.base() == null || edit.value() == null))
                        throw new IllegalStateException("Edit without a value");
                    edits.add(edit);
                }
            }
            if(buffer.readableBytes() != 0)
                throw new IllegalStateException(buffer.readableBytes() + " bytes too many");
            return new Request(id, modid, edits);
        }catch(RuntimeException e){
            throw new MalformedRequestException(id, String.valueOf(e.getMessage()));
        }
    }

    /**
     * Writes the response, leaving out entries that would make it larger than {@link #MAX_RESPONSE_BYTES}.
     */
    public static byte[] writeResponse(Response response){
        PapyrusBuffer buffer = new PapyrusBuffer();
        buffer.writeInt(response.id());
        buffer.writeByte(response.status().ordinal());
        buffer.writeBoolean(response.dedicated());
        int[] left = {MAX_RESPONSE_BYTES - HEADER_BYTES};
        writeList(buffer, response.conflicts(), left, (entry, conflict) -> {
            entry.writeString(conflict.configId());
            entry.writeString(conflict.path());
            entry.writeBoolean(conflict.world());
            writeOptional(entry, conflict.changedBy() == null ? null : shorten(conflict.changedBy(), MAX_NAME_BYTES / 4).getBytes(StandardCharsets.UTF_8));
            writeOptional(entry, conflict.current());
        });
        writeList(buffer, response.problems(), left, (entry, problem) -> {
            entry.writeString(problem.configId());
            entry.writeString(problem.path());
            entry.writeBoolean(problem.world());
            entry.writeString(shorten(problem.text(), MAX_TEXT_CHARACTERS));
        });
        writeList(buffer, response.failedFiles(), left, PapyrusBuffer::writeString);
        writeList(buffer, response.values(), left, (entry, value) -> {
            entry.writeString(value.configId());
            entry.writeString(value.path());
            entry.writeBytes(value.stored());
            writeOptional(entry, value.pending());
            writeOptional(entry, value.defaultValue());
            entry.writeBoolean(value.perWorld());
            writeOptional(entry, value.worldValue());
        });
        return buffer.toByteArray();
    }

    /**
     * @throws RuntimeException when the response can't be read
     */
    public static Response readResponse(byte[] data){
        PapyrusBuffer buffer = PapyrusBuffer.wrap(data);
        int id = buffer.readInt();
        int ordinal = buffer.readByte();
        Status[] statuses = Status.values();
        // A newer server can have statuses this version doesn't know
        Status status = ordinal >= 0 && ordinal < statuses.length ? statuses[ordinal] : Status.ERROR;
        boolean dedicated = buffer.readBoolean();
        List<Conflict> conflicts = readList(buffer, entry -> {
            String configId = entry.readString(ConfigManager.MAX_CONFIG_ID_BYTES), path = entry.readString(ConfigManager.MAX_PATH_BYTES);
            boolean world = entry.readBoolean();
            byte[] changedBy = readOptional(entry, MAX_NAME_BYTES);
            return new Conflict(configId, path, world, changedBy == null ? null : new String(changedBy, StandardCharsets.UTF_8), readOptional(entry, MAX_RESPONSE_BYTES));
        });
        List<Problem> problems = readList(buffer, entry -> new Problem(
            entry.readString(ConfigManager.MAX_CONFIG_ID_BYTES), entry.readString(ConfigManager.MAX_PATH_BYTES), entry.readBoolean(), entry.readString(MAX_TEXT_BYTES)
        ));
        List<String> failedFiles = readList(buffer, PapyrusBuffer::readString);
        List<RemoteValue> values = readList(buffer, entry -> new RemoteValue(
            entry.readString(ConfigManager.MAX_CONFIG_ID_BYTES), entry.readString(ConfigManager.MAX_PATH_BYTES),
            entry.readBytes(MAX_RESPONSE_BYTES), readOptional(entry, MAX_RESPONSE_BYTES), readOptional(entry, MAX_RESPONSE_BYTES),
            entry.readBoolean(), readOptional(entry, MAX_RESPONSE_BYTES)
        ));
        return new Response(id, status, dedicated, values, conflicts, problems, failedFiles);
    }

    /**
     * The text on one line, without control and formatting characters, cut to the length.
     */
    public static String shorten(String text, int maxCharacters){
        StringBuilder builder = new StringBuilder();
        for(int i = 0; i < text.length() && builder.length() < maxCharacters; i++){
            char c = text.charAt(i);
            if(c != '\u00a7')
                builder.append(Character.isISOControl(c) ? ' ' : c);
            else
                builder.append('?');
        }
        if(text.length() > maxCharacters){
            // Not in the middle of a character that takes two
            if(Character.isHighSurrogate(builder.charAt(builder.length() - 1)))
                builder.setLength(builder.length() - 1);
            builder.append("...");
        }
        return builder.toString();
    }

    private static <T> void writeList(PapyrusBuffer buffer, List<T> list, int[] left, EntryWriter<T> writer){
        List<byte[]> entries = new ArrayList<>();
        for(T element : list){
            PapyrusBuffer entry = new PapyrusBuffer();
            writer.write(entry, element);
            byte[] bytes = entry.toByteArray();
            // Room for the length in front of it
            if(bytes.length + 5 > left[0])
                continue;
            left[0] -= bytes.length + 5;
            entries.add(bytes);
        }
        buffer.writeVarInt(entries.size());
        for(byte[] entry : entries)
            buffer.writeBytes(entry);
    }

    private static <T> List<T> readList(PapyrusBuffer buffer, EntryReader<T> reader){
        int count = readCount(buffer, buffer.readableBytes());
        List<T> list = new ArrayList<>();
        for(int i = 0; i < count; i++)
            list.add(reader.read(PapyrusBuffer.wrap(buffer.readBytes(MAX_RESPONSE_BYTES))));
        return list;
    }

    private static int readCount(PapyrusBuffer buffer, int max){
        int count = buffer.readVarInt();
        if(count < 0 || count > max)
            throw new IllegalStateException("Invalid entry count " + count);
        return count;
    }

    private static void writeOptional(PapyrusBuffer buffer, byte[] bytes){
        buffer.writeBoolean(bytes != null);
        if(bytes != null)
            buffer.writeBytes(bytes);
    }

    private static byte[] readOptional(PapyrusBuffer buffer, int maxLength){
        return buffer.readBoolean() ? buffer.readBytes(maxLength) : null;
    }

    @FunctionalInterface
    private interface EntryWriter<T> {

        void write(PapyrusBuffer entry, T element);
    }

    @FunctionalInterface
    private interface EntryReader<T> {

        T read(PapyrusBuffer entry);
    }
}
