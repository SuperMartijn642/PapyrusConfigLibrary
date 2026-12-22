package com.supermartijn642.papyrus.core.screen.model;

import com.supermartijn642.papyrus.api.ConfigSide;
import com.supermartijn642.papyrus.api.ConfigValue;
import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.Papyrus;
import com.supermartijn642.papyrus.api.builder.ConfigBuilder;
import com.supermartijn642.papyrus.api.condition.Condition;
import com.supermartijn642.papyrus.core.CoreTestBase;
import com.supermartijn642.papyrus.core.FakePlatform;
import com.supermartijn642.papyrus.core.config.ValueImpl;
import com.supermartijn642.papyrus.core.remote.RemoteClient;
import com.supermartijn642.papyrus.core.remote.RemoteEditing;
import com.supermartijn642.papyrus.core.remote.RemoteProtocol;
import com.supermartijn642.papyrus.core.remote.RemoteProtocol.RemoteValue;
import com.supermartijn642.papyrus.core.remote.RemoteProtocol.Request;
import com.supermartijn642.papyrus.core.remote.RemoteProtocol.Response;
import com.supermartijn642.papyrus.core.remote.RemoteProtocol.Status;
import com.supermartijn642.papyrus.core.screen.WorldState;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Edits the config of a server. The server's configs are those of this game.
 */
public class RemoteSessionTest extends CoreTestBase {

    private ConfigValue<Integer> zoom;
    private ConfigValue<Integer> radius;
    private ConfigValue<Integer> restart;
    private ConfigValue<Integer> extra;

    @BeforeEach
    public void build(){
        ConfigBuilder client = Papyrus.builder("testmod", ConfigSide.CLIENT);
        this.zoom = client.intValue("zoom").defaultValue(1).live();
        client.build();
        ConfigBuilder common = Papyrus.builder("testmod", ConfigSide.COMMON);
        this.radius = common.intValue("radius").defaultValue(2).live();
        this.restart = common.intValue("restart").defaultValue(10).gameRestart();
        this.extra = common.intValue("extra").defaultValue(0).condition(Condition.when(this.restart, value -> value > 50, Message.literal("Needs restart above 50"))).live();
        common.check(values -> values.get(this.radius) <= values.get(this.restart), Message.literal("Radius must not be above restart"), this.radius, this.restart);
        common.build();
        this.platform.editors = (player, modid) -> true;
    }

    /**
     * @param missing a value that the server's answer doesn't have
     */
    private EditSession open(String missing){
        Response response = RemoteProtocol.readResponse(RemoteEditing.handleRequest(FakePlatform.PLAYER, RemoteProtocol.writeRequest(new Request(0, "testmod", null))));
        assertEquals(Status.OK, response.status());
        List<RemoteValue> values = response.values().stream().filter(value -> !value.path().equals(missing)).toList();
        return EditSession.create("testmod", WorldState.REMOTE, null, RemoteValues.of("testmod",
            new Response(0, Status.OK, true, values, List.of(), List.of(), List.of())));
    }

    @SuppressWarnings("unchecked")
    private static ValueEdit<Integer> edit(EditSession session, ConfigValue<Integer> value){
        return session.getEdit((ValueImpl<Integer,?>)value);
    }

    private byte[] lastRequest(){
        return this.platform.remoteRequests.getLast();
    }

    private void answer(Status status){
        RemoteClient.handleResponse(RemoteProtocol.writeResponse(Response.of(RemoteProtocol.readRequestId(this.lastRequest()), status)));
    }

    @Test
    public void undoingWhileTheServerSavesStaysAChange(){
        EditSession session = this.open(null);
        edit(session, this.radius).setValue(5);
        CompletableFuture<SaveResult> future = session.save();
        session.undo();
        assertFalse(session.hasChanges());
        this.platform.answer(this.lastRequest());
        assertTrue(future.join().isSuccess());
        assertEquals(5, this.radius.get());
        assertEquals(5, edit(session, this.radius).getStoredValue());
        assertEquals(2, edit(session, this.radius).getValue());
        assertTrue(edit(session, this.radius).isChanged());
    }

    @Test
    public void editingWhileTheServerSavesStaysAChange(){
        EditSession session = this.open(null);
        edit(session, this.radius).setValue(5);
        session.save();
        edit(session, this.radius).setValue(6);
        this.platform.answer(this.lastRequest());
        assertEquals(5, edit(session, this.radius).getStoredValue());
        assertEquals(6, edit(session, this.radius).getValue());
    }

    @Test
    public void savedValuesMissingFromTheAnswerCountAsSaved(){
        EditSession session = this.open(null);
        edit(session, this.radius).setValue(5);
        edit(session, this.restart).setValue(20);
        CompletableFuture<SaveResult> future = session.save();
        this.answer(Status.OK);
        assertFalse(session.hasChanges());
        assertEquals(5, edit(session, this.radius).getStoredValue());
        assertTrue(edit(session, this.radius).getPendingValue().isEmpty());
        assertEquals(20, edit(session, this.restart).getPendingValue().orElseThrow());
        assertEquals(List.of(edit(session, this.restart)), future.join().serverRestart());
    }

    @Test
    public void withoutPermissionThisGamesValuesAreStillSaved(){
        for(Status status : new Status[]{Status.NOT_ALLOWED, Status.DISABLED}){
            EditSession session = this.open(null);
            int zoom = this.zoom.get() + 1;
            edit(session, this.zoom).setValue(zoom);
            edit(session, this.radius).setValue(5);
            CompletableFuture<SaveResult> future = session.save();
            this.answer(status);
            assertEquals(status, future.join().remoteProblem().status());
            assertEquals(zoom, this.zoom.get());
            assertFalse(edit(session, this.zoom).isChanged());
            assertTrue(edit(session, this.radius).isChanged());
            assertEquals(2, this.radius.get());
        }
    }

    @Test
    public void otherProblemsSaveNothing(){
        EditSession session = this.open(null);
        edit(session, this.zoom).setValue(3);
        edit(session, this.radius).setValue(5);
        session.save();
        this.answer(Status.BUSY);
        assertEquals(1, this.zoom.get());
        assertEquals(2, session.countChanged());
    }

    @Test
    public void checksAndConditionsOverValuesTheServerDidntTellPass(){
        EditSession session = this.open("restart");
        assertEquals(Editability.SERVER_ONLY, edit(session, this.restart).getEditability());
        assertTrue(edit(session, this.extra).isEditable());
        edit(session, this.radius).setValue(30);
        assertFalse(edit(session, this.radius).isInvalid());
        assertTrue(session.canSave());

        session = this.open(null);
        assertFalse(edit(session, this.extra).isEditable());
        edit(session, this.radius).setValue(30);
        assertTrue(edit(session, this.radius).isInvalid());
    }

    @Test
    public void valuesTheServerDidntTellCantBeEdited(){
        EditSession session = EditSession.create("testmod", WorldState.REMOTE, null);
        assertEquals(Editability.SERVER_ONLY, edit(session, this.restart).getEditability());
        assertFalse(edit(session, this.radius).isEditable());
        assertTrue(edit(session, this.zoom).isEditable());
        edit(session, this.restart).setValue(20);
        assertFalse(session.hasChanges());
    }
}
