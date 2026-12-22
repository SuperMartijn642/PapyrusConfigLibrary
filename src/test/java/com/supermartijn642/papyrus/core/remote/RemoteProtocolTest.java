package com.supermartijn642.papyrus.core.remote;

import com.supermartijn642.papyrus.api.type.PapyrusBuffer;
import com.supermartijn642.papyrus.core.remote.RemoteProtocol.Conflict;
import com.supermartijn642.papyrus.core.remote.RemoteProtocol.Edit;
import com.supermartijn642.papyrus.core.remote.RemoteProtocol.MalformedRequestException;
import com.supermartijn642.papyrus.core.remote.RemoteProtocol.Problem;
import com.supermartijn642.papyrus.core.remote.RemoteProtocol.RemoteValue;
import com.supermartijn642.papyrus.core.remote.RemoteProtocol.Request;
import com.supermartijn642.papyrus.core.remote.RemoteProtocol.Response;
import com.supermartijn642.papyrus.core.remote.RemoteProtocol.Status;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class RemoteProtocolTest {

    private static final Edit EDIT = new Edit("testmod-common", "radius", false, true, new byte[]{0, 0, 0, 2}, new byte[]{0, 0, 0, 5});

    private static MalformedRequestException malformed(byte[] data){
        return assertThrows(MalformedRequestException.class, () -> RemoteProtocol.readRequest(data));
    }

    /**
     * The start of a request: its id, type and mod.
     */
    private static PapyrusBuffer header(int id, int type, String modid){
        PapyrusBuffer buffer = new PapyrusBuffer();
        buffer.writeInt(id);
        buffer.writeByte(type);
        buffer.writeString(modid);
        return buffer;
    }

    @Test
    public void fetchRequestsSurviveTheRoundTrip() throws Exception{
        Request request = RemoteProtocol.readRequest(RemoteProtocol.writeRequest(new Request(17, "testmod", null)));
        assertEquals(17, request.id());
        assertEquals("testmod", request.modid());
        assertNull(request.edits());
    }

    @Test
    public void saveRequestsSurviveTheRoundTrip() throws Exception{
        Edit second = new Edit("testmod-extra-common", "blocks.glow", false, false, new byte[0], new byte[]{1});
        Request request = RemoteProtocol.readRequest(RemoteProtocol.writeRequest(new Request(-5, "testmod", List.of(EDIT, second))));
        assertEquals(-5, request.id());
        assertEquals("testmod", request.modid());
        assertEquals(2, request.edits().size());
        for(int i = 0; i < 2; i++){
            Edit expected = i == 0 ? EDIT : second, actual = request.edits().get(i);
            assertEquals(expected.configId(), actual.configId());
            assertEquals(expected.path(), actual.path());
            assertArrayEquals(expected.base(), actual.base());
            assertArrayEquals(expected.value(), actual.value());
        }
    }

    @Test
    public void aSaveWithoutEditsStaysASave() throws Exception{
        Request request = RemoteProtocol.readRequest(RemoteProtocol.writeRequest(new Request(1, "testmod", List.of())));
        assertNotNull(request.edits());
        assertTrue(request.edits().isEmpty());
    }

    @Test
    public void fullResponsesSurviveTheRoundTrip(){
        Response response = new Response(
            42, Status.CONFLICT, true,
            List.of(
                new RemoteValue("testmod-common", "radius", new byte[]{1}, new byte[]{2}, new byte[]{3}, true, new byte[]{7}),
                new RemoteValue("testmod-common", "glow", new byte[]{4}, null, null, false, null)
            ),
            List.of(
                new Conflict("testmod-common", "radius", false, "Alex", new byte[]{5}),
                new Conflict("testmod-common", "glow", false, null, new byte[]{6})
            ),
            List.of(new Problem("testmod-common", "height", false, "Too high")),
            List.of("testmod-common.toml", "other/testmod-server.toml")
        );
        Response read = RemoteProtocol.readResponse(RemoteProtocol.writeResponse(response));
        assertEquals(42, read.id());
        assertEquals(Status.CONFLICT, read.status());
        assertTrue(read.dedicated());

        assertEquals(2, read.values().size());
        assertEquals("testmod-common", read.values().get(0).configId());
        assertEquals("radius", read.values().get(0).path());
        assertArrayEquals(new byte[]{1}, read.values().get(0).stored());
        assertArrayEquals(new byte[]{2}, read.values().get(0).pending());
        assertArrayEquals(new byte[]{3}, read.values().get(0).defaultValue());
        assertTrue(read.values().get(0).perWorld());
        assertArrayEquals(new byte[]{7}, read.values().get(0).worldValue());
        assertEquals("glow", read.values().get(1).path());
        assertFalse(read.values().get(1).perWorld());
        assertNull(read.values().get(1).worldValue());
        assertArrayEquals(new byte[]{4}, read.values().get(1).stored());
        assertNull(read.values().get(1).pending());
        assertNull(read.values().get(1).defaultValue());

        assertEquals(2, read.conflicts().size());
        assertEquals("testmod-common", read.conflicts().get(0).configId());
        assertEquals("radius", read.conflicts().get(0).path());
        assertEquals("Alex", read.conflicts().get(0).changedBy());
        assertArrayEquals(new byte[]{5}, read.conflicts().get(0).current());
        assertNull(read.conflicts().get(1).changedBy());
        assertArrayEquals(new byte[]{6}, read.conflicts().get(1).current());

        assertEquals(List.of(new Problem("testmod-common", "height", false, "Too high")), read.problems());
        assertEquals(List.of("testmod-common.toml", "other/testmod-server.toml"), read.failedFiles());
    }

    @Test
    public void worldsWithoutTheirOwnValueSurviveTheRoundTrip() throws Exception{
        Edit set = new Edit("testmod-common", "radius", true, false, null, new byte[]{1}), reset = new Edit("testmod-common", "glow", true, false, new byte[]{0}, null);
        List<Edit> edits = RemoteProtocol.readRequest(RemoteProtocol.writeRequest(new Request(1, "testmod", List.of(set, reset)))).edits();
        assertTrue(edits.get(0).world() && edits.get(1).world());
        assertNull(edits.get(0).base());
        assertArrayEquals(new byte[]{1}, edits.get(0).value());
        assertArrayEquals(new byte[]{0}, edits.get(1).base());
        assertNull(edits.get(1).value());

        Response response = new Response(1, Status.CONFLICT, false, List.of(), List.of(new Conflict("testmod-common", "radius", true, "Alex", null)),
            List.of(new Problem("testmod-common", "glow", true, "No")), List.of());
        Response read = RemoteProtocol.readResponse(RemoteProtocol.writeResponse(response));
        assertFalse(read.dedicated());
        assertTrue(read.conflicts().get(0).world());
        assertNull(read.conflicts().get(0).current());
        assertTrue(read.problems().get(0).world());
    }

    @Test
    public void everyStatusSurvivesTheRoundTripAndUnknownOnesAreErrors(){
        for(Status status : Status.values())
            assertEquals(status, RemoteProtocol.readResponse(RemoteProtocol.writeResponse(Response.of(3, status))).status());
        byte[] data = RemoteProtocol.writeResponse(Response.of(3, Status.OK));
        // The status is the byte after the id
        data[4] = 100;
        Response read = RemoteProtocol.readResponse(data);
        assertEquals(3, read.id());
        assertEquals(Status.ERROR, read.status());
    }

    @Test
    public void requestsWithoutAReadableIdHaveNone(){
        assertEquals(-1, malformed(new byte[0]).getId());
        assertEquals(-1, malformed(new byte[]{0, 0, 7}).getId());
    }

    @Test
    public void unreadableRequestsKeepTheirId(){
        assertEquals(7, malformed(header(7, 9, "testmod").toByteArray()).getId());
        PapyrusBuffer longModid = header(8, 0, "m".repeat(300));
        assertEquals(8, malformed(longModid.toByteArray()).getId());
        PapyrusBuffer longPath = header(9, 1, "testmod");
        longPath.writeVarInt(1);
        longPath.writeString("testmod-common");
        longPath.writeString("p".repeat(2000));
        longPath.writeBytes(new byte[0]);
        longPath.writeBytes(new byte[0]);
        assertEquals(9, malformed(longPath.toByteArray()).getId());
    }

    @Test
    public void truncatedRequestsKeepTheirId(){
        byte[] data = RemoteProtocol.writeRequest(new Request(23, "testmod", List.of(EDIT)));
        for(int length = 4; length < data.length; length++)
            assertEquals(23, malformed(Arrays.copyOf(data, length)).getId(), "cut to " + length + " bytes");
    }

    @Test
    public void requestsWithBytesLeftOverAreRefused(){
        byte[] fetch = RemoteProtocol.writeRequest(new Request(31, "testmod", null));
        assertEquals(31, malformed(Arrays.copyOf(fetch, fetch.length + 1)).getId());
        byte[] save = RemoteProtocol.writeRequest(new Request(32, "testmod", List.of(EDIT)));
        assertEquals(32, malformed(Arrays.copyOf(save, save.length + 3)).getId());
    }

    @Test
    public void oversizedRequestsAreRefused(){
        Edit huge = new Edit("testmod-common", "radius", false, true, new byte[0], new byte[RemoteProtocol.MAX_REQUEST_BYTES]);
        byte[] data = RemoteProtocol.writeRequest(new Request(1, "testmod", List.of(huge)));
        assertTrue(data.length > RemoteProtocol.MAX_REQUEST_BYTES);
        malformed(data);
    }

    @Test
    public void tooManyEditsAreRefused() throws Exception{
        Edit tiny = new Edit("a", "b", false, false, new byte[0], new byte[0]);
        byte[] most = RemoteProtocol.writeRequest(new Request(1, "testmod", Collections.nCopies(RemoteProtocol.MAX_EDITS, tiny)));
        assertEquals(RemoteProtocol.MAX_EDITS, RemoteProtocol.readRequest(most).edits().size());
        byte[] tooMany = RemoteProtocol.writeRequest(new Request(2, "testmod", Collections.nCopies(RemoteProtocol.MAX_EDITS + 1, tiny)));
        assertEquals(2, malformed(tooMany).getId());

        PapyrusBuffer negative = header(3, 1, "testmod");
        negative.writeVarInt(-1);
        assertEquals(3, malformed(negative.toByteArray()).getId());
    }

    @Test
    public void valuesThatDontFitAreLeftOutOfTheResponse(){
        List<RemoteValue> values = new ArrayList<>();
        for(int i = 0; i < 30; i++){
            byte[] stored = new byte[100_000];
            Arrays.fill(stored, (byte)i);
            values.add(new RemoteValue("testmod-common", "value" + i, stored, null, null, false, null));
        }
        List<String> failedFiles = List.of("testmod-common.toml");
        byte[] data = RemoteProtocol.writeResponse(new Response(1, Status.FAILED, true, values, List.of(), List.of(), failedFiles));
        assertTrue(data.length <= RemoteProtocol.MAX_RESPONSE_BYTES);

        Response read = RemoteProtocol.readResponse(data);
        assertEquals(Status.FAILED, read.status());
        assertEquals(failedFiles, read.failedFiles());
        // Ten of these are just under the limit
        assertEquals(10, read.values().size());
        for(RemoteValue value : read.values()){
            int index = Integer.parseInt(value.path().substring("value".length()));
            assertArrayEquals(values.get(index).stored(), value.stored());
        }
    }

    @Test
    public void manySmallEntriesStayWithinTheResponseLimit(){
        List<RemoteValue> values = new ArrayList<>();
        for(int i = 0; i < 100_000; i++)
            values.add(new RemoteValue("testmod-common", "value" + i, new byte[4], null, null, false, null));
        List<Conflict> conflicts = new ArrayList<>();
        List<Problem> problems = new ArrayList<>();
        for(int i = 0; i < 1000; i++){
            conflicts.add(new Conflict("testmod-common", "value" + i, false, "Alex", new byte[4]));
            problems.add(new Problem("testmod-common", "value" + i, false, "No"));
        }
        byte[] data = RemoteProtocol.writeResponse(new Response(1, Status.OK, true, values, conflicts, problems, List.of()));
        assertTrue(data.length <= RemoteProtocol.MAX_RESPONSE_BYTES);

        Response read = RemoteProtocol.readResponse(data);
        assertEquals(1000, read.conflicts().size());
        assertEquals(1000, read.problems().size());
        assertFalse(read.values().isEmpty());
        assertTrue(read.values().size() < values.size());
    }

    @Test
    public void longProblemTextsAreShortened(){
        Problem problem = new Problem("testmod-common", "radius", false, "x".repeat(5000));
        Response read = RemoteProtocol.readResponse(RemoteProtocol.writeResponse(new Response(1, Status.INVALID, true, List.of(), List.of(), List.of(problem), List.of())));
        assertEquals(RemoteProtocol.shorten(problem.text(), 500), read.problems().get(0).text());
    }

    @Test
    public void longEditorNamesDontMakeTheResponseUnreadable(){
        // The name of a command's source, which can be a named command block
        Conflict conflict = new Conflict("testmod-common", "radius", false, "x".repeat(300), new byte[]{1});
        byte[] data = RemoteProtocol.writeResponse(new Response(1, Status.CONFLICT, false, List.of(), List.of(conflict), List.of(), List.of()));
        Response read = assertDoesNotThrow(() -> RemoteProtocol.readResponse(data));
        assertEquals("radius", read.conflicts().get(0).path());
        assertTrue(read.conflicts().get(0).changedBy().startsWith("xxx"));
    }

    @Test
    public void shortenKeepsTextThatFits(){
        assertEquals("", RemoteProtocol.shorten("", 5));
        assertEquals("abc", RemoteProtocol.shorten("abc", 5));
        assertEquals("abcde", RemoteProtocol.shorten("abcde", 5));
    }

    @Test
    public void shortenCutsLongText(){
        assertEquals("abcde...", RemoteProtocol.shorten("abcdef", 5));
        assertEquals("abcde...", RemoteProtocol.shorten("abcdefghijklmnop", 5));
    }

    @Test
    public void shortenReplacesControlCharactersAndTheSectionSign(){
        assertEquals("a b c d e", RemoteProtocol.shorten("a\nb\rc\td\u0007e", 100));
        assertEquals("?cred", RemoteProtocol.shorten("\u00a7cred", 100));
    }

    @Test
    public void shortenDoesntSplitSurrogatePairs(){
        String pair = "\ud83d\ude00";
        assertEquals("ab" + pair, RemoteProtocol.shorten("ab" + pair, 4));
        assertEquals("ab" + pair + "...", RemoteProtocol.shorten("ab" + pair + "cd", 4));
        assertEquals("ab...", RemoteProtocol.shorten("ab" + pair + "cd", 3));
    }
}
