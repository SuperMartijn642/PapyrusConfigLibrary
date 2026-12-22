package com.supermartijn642.papyrus.core.screen.model;

import com.supermartijn642.papyrus.api.ConfigSide;
import com.supermartijn642.papyrus.api.ConfigValue;
import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.Papyrus;
import com.supermartijn642.papyrus.api.builder.ConfigBuilder;
import com.supermartijn642.papyrus.api.condition.Condition;
import com.supermartijn642.papyrus.core.CoreTestBase;
import com.supermartijn642.papyrus.core.FakePlatform;
import com.supermartijn642.papyrus.core.config.ConfigManager;
import com.supermartijn642.papyrus.core.config.FileLayer;
import com.supermartijn642.papyrus.core.config.ValueImpl;
import com.supermartijn642.papyrus.core.remote.RemoteActor;
import com.supermartijn642.papyrus.core.remote.RemoteEditing;
import com.supermartijn642.papyrus.core.remote.RemoteProtocol;
import com.supermartijn642.papyrus.core.remote.RemoteProtocol.Edit;
import com.supermartijn642.papyrus.core.remote.RemoteProtocol.Request;
import com.supermartijn642.papyrus.core.remote.RemoteProtocol.Status;
import com.supermartijn642.papyrus.core.screen.WorldState;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Sessions with values that are saved for the open world.
 */
public class WorldSessionTest extends CoreTestBase {

    private static final String FILE = "testmod-common.toml";

    private ConfigValue<Integer> radius;
    private ConfigValue<Integer> limit;
    private ConfigValue<Integer> plain;
    private ConfigValue<Integer> extra;
    private Path world;

    @BeforeEach
    public void build(){
        RemoteEditing.reset();
        ConfigBuilder common = Papyrus.builder("testmod", ConfigSide.COMMON);
        this.radius = common.intValue("radius").defaultValue(2).live().perWorld();
        this.limit = common.intValue("limit").defaultValue(10).live().perWorld();
        this.plain = common.intValue("plain").defaultValue(1).live();
        common.check(values -> values.get(this.radius) <= values.get(this.limit), Message.literal("Radius must not be above limit"), this.radius, this.limit);
        this.extra = common.intValue("extra").defaultValue(1).live().perWorld().condition(Condition.when(this.limit, value -> value < 50, Message.literal("Needs a limit below 50")));
        common.check(values -> values.get(this.radius) * values.get(this.plain) <= 100, Message.literal("Too much"), this.radius, this.plain);
        common.build();
        this.world = this.gameDirectory.resolve("saves").resolve("world");
        this.platform.editors = (player, modid) -> true;
    }

    @AfterEach
    public void stopServer(){
        ConfigManager.onServerStopped();
    }

    private EditSession open(String worldText) throws IOException{
        if(worldText != null)
            this.writeFile(this.worldFile(), worldText);
        ConfigManager.onServerStarting(this.world);
        return EditSession.create("testmod", WorldState.SINGLEPLAYER, null);
    }

    private EditSession openRemote(boolean dedicated){
        this.platform.dedicatedServer = dedicated;
        ConfigManager.onServerStarting(this.world);
        return this.askServer();
    }

    private EditSession askServer(){
        RemoteProtocol.Response response = RemoteProtocol.readResponse(RemoteEditing.handleRequest(FakePlatform.PLAYER, RemoteProtocol.writeRequest(new Request(0, "testmod", null))));
        return EditSession.create("testmod", WorldState.REMOTE, null, RemoteValues.of("testmod", response));
    }

    private Path worldFile(){
        return this.world.resolve("serverconfig").resolve(FILE);
    }

    @SuppressWarnings("unchecked")
    private static ValueImpl<Integer,?> impl(ConfigValue<Integer> value){
        return (ValueImpl<Integer,?>)value;
    }

    private static ValueEdit<Integer> edit(EditSession session, ConfigValue<Integer> value){
        return session.getEdit(impl(value));
    }

    private static List<String> problems(ValueEdit<?> edit){
        return edit.getProblems().stream().map(Message::getText).toList();
    }

    private SaveResult saveRemote(EditSession session){
        CompletableFuture<SaveResult> future = session.save();
        this.platform.answer(this.platform.remoteRequests.getLast());
        return future.join();
    }

    @Test
    public void eachValueIsSavedInOnePlace() throws IOException{
        EditSession session = EditSession.create("testmod", WorldState.NONE, null);
        assertFalse(session.isSavedPerWorld() || session.hasWorldValues());
        assertFalse(edit(session, this.radius).isWorld() || edit(session, this.radius).isForAllWorlds());

        session = this.open(null);
        assertEquals(List.of(ConfigTab.SERVER), session.getTabs());
        assertEquals(4, session.getEdits().size());
        assertEquals(4, session.getRoot(ConfigTab.SERVER).getAllValues().size());
        assertTrue(session.isSavedPerWorld() && session.hasWorldValues());
        assertTrue(edit(session, this.radius).isWorld());
        assertFalse(edit(session, this.radius).isForAllWorlds());
        assertFalse(edit(session, this.plain).isWorld());
        assertTrue(edit(session, this.plain).isForAllWorlds());
    }

    @Test
    public void worldValuesFollowTheDefaultUntilTheyAreSet() throws IOException{
        EditSession session = this.open("limit = 20\n");
        ValueEdit<Integer> radius = edit(session, this.radius), limit = edit(session, this.limit);
        assertFalse(radius.isSetForWorld());
        assertTrue(limit.isSetForWorld());
        assertEquals(20, limit.getValue());
        assertEquals(10, limit.getDefault());

        // The value it shows already doesn't become the world's own
        radius.setValue(2);
        assertFalse(radius.isSetForWorld());
        radius.setValue(7);
        assertTrue(radius.isSetForWorld() && radius.isChanged());
        assertEquals(2, radius.getDefault());

        radius.resetToDefault();
        assertEquals(2, radius.getValue());
        assertFalse(radius.isChanged());
        session.undo();
        assertEquals(7, radius.getValue());
        session.redo();
        assertFalse(radius.isSetForWorld());
    }

    @Test
    public void worldValuesCanBecomeTheDefaults() throws IOException{
        EditSession session = this.open("radius = 7\nlimit = 20\n");
        ValueEdit<Integer> radius = edit(session, this.radius), limit = edit(session, this.limit);
        assertEquals(List.of(radius, limit), session.getPossibleDefaults());
        session.useAsDefaults(List.of(radius, limit));
        assertTrue(session.getPossibleDefaults().isEmpty());
        assertEquals(7, radius.getDefault());
        // The world keeps its own values
        assertTrue(radius.isSetForWorld() && radius.isChanged());
        session.undo();
        assertEquals(2, radius.getDefault());
        assertEquals(10, limit.getDefault());
        assertFalse(session.hasChanges());
        session.redo();
        // Following the default again shows the new one
        radius.resetToDefault();
        assertEquals(7, radius.getValue());

        assertTrue(session.save().join().isSuccess());
        assertFalse(session.hasChanges());
        assertEquals(7L, this.readToml(FILE).get("radius").asLong());
        String text = Files.readString(this.worldFile());
        assertTrue(text.contains("limit = 20"), text);
        assertFalse(text.contains("radius = "), text);
        ConfigManager.onServerStopped();
        assertEquals(7, this.radius.get());
        assertEquals(20, this.limit.get());
    }

    @Test
    public void revertingAlsoTakesTheDefaultBack() throws IOException{
        EditSession session = this.open("radius = 7\n");
        session.useAsDefaults(session.getPossibleDefaults());
        session.revertAll();
        assertFalse(session.hasChanges());
        assertEquals(2, edit(session, this.radius).getDefault());
    }

    @Test
    public void changesForAllWorldsAreKnown() throws IOException{
        EditSession session = this.open(null);
        edit(session, this.radius).setValue(6);
        assertTrue(session.getChangesForAllWorlds().isEmpty());
        edit(session, this.plain).setValue(4);
        assertEquals(List.of(edit(session, this.plain)), session.getChangesForAllWorlds());
        session.useAsDefaults(session.getPossibleDefaults());
        assertEquals(List.of(edit(session, this.radius).getDefaultEdit(), edit(session, this.plain)), session.getChangesForAllWorlds());
        // One value, saved in two places
        assertEquals(2, session.countChanged());
        ConfigManager.onServerStopped();
        session = EditSession.create("testmod", WorldState.NONE, null);
        edit(session, this.plain).setValue(4);
        assertTrue(session.getChangesForAllWorlds().isEmpty());
    }

    @Test
    public void savesBothFiles() throws IOException{
        EditSession session = this.open("limit = 20\n");
        edit(session, this.radius).setValue(6);
        edit(session, this.plain).setValue(4);
        edit(session, this.limit).resetToDefault();
        assertTrue(session.save().join().isSuccess());
        assertFalse(session.hasChanges());
        assertEquals(6, this.radius.get());
        assertEquals(10, this.limit.get());
        assertEquals(4L, this.readToml(FILE).get("plain").asLong());
        assertEquals(2L, this.readToml(FILE).get("radius").asLong());
        String text = Files.readString(this.worldFile());
        assertTrue(text.contains("radius = 6"), text);
        assertFalse(text.contains("limit = ") || text.contains("plain = "), text);

        ConfigManager.onServerStopped();
        assertEquals(2, this.radius.get());
        assertEquals(4, this.plain.get());
    }

    @Test
    public void aWorldFileThatCantBeWrittenIsNamed() throws IOException{
        EditSession session = this.open(null);
        this.writeFile(this.worldFile().resolveSibling(FILE + ".tmp").resolve("blocker.txt"), "blocker");
        edit(session, this.radius).setValue(6);
        SaveResult result = session.save().join();
        assertEquals(List.of(FileLayer.world(ConfigManager.getConfig("testmod-common").getFile())), result.failedFiles());
        assertTrue(edit(session, this.radius).isChanged());
        assertEquals(2, this.radius.get());
    }

    @Test
    public void checksAlsoCountForTheDefaults() throws IOException{
        EditSession session = this.open("radius = 12\nlimit = 20\n");
        ValueEdit<Integer> radius = edit(session, this.radius), limit = edit(session, this.limit);
        assertTrue(problems(radius).isEmpty());
        // Fine in this world, not with the default limit of 10
        session.useAsDefaults(List.of(radius));
        assertEquals(List.of("With the defaults for all worlds: Radius must not be above limit"), problems(radius));
        assertFalse(session.canSave());
        session.useAsDefaults(List.of(limit));
        assertTrue(problems(radius).isEmpty());
        assertTrue(session.canSave());
    }

    @Test
    public void valuesForAllWorldsAreCheckedWithTheWorldAndTheDefaults() throws IOException{
        EditSession session = this.open("radius = 8\n");
        ValueEdit<Integer> radius = edit(session, this.radius), plain = edit(session, this.plain);
        plain.setValue(20);
        assertEquals(List.of("Too much"), problems(plain));
        assertEquals(List.of("Too much"), problems(radius));
        assertFalse(session.canSave());
        // Said once when both have it
        plain.setValue(60);
        assertEquals(List.of("Too much"), problems(plain));
        radius.setValue(1);
        assertEquals(List.of("With the defaults for all worlds: Too much"), problems(plain));
        assertFalse(session.canSave());
        plain.setValue(50);
        assertTrue(session.canSave());
    }

    @Test
    public void ignoredWorldValuesStayInTheFile() throws IOException{
        // Above the limit, and not a number
        EditSession session = this.open("radius = 15\nextra = \"lots\"\n");
        assertEquals(2, this.radius.get());
        assertFalse(edit(session, this.radius).isSetForWorld());
        edit(session, this.limit).setValue(12);
        assertTrue(session.save().join().isSuccess());
        String text = Files.readString(this.worldFile());
        assertTrue(text.contains("radius = 15") && text.contains("limit = 12") && text.contains("extra = \"lots\""), text);
        assertEquals(2, this.radius.get());
        // What was just saved counts over what was ignored, also when the world opens again
        assertEquals(12, this.limit.get());
        assertTrue(edit(session, this.limit).isSetForWorld());
        ConfigManager.onServerStopped();
        session = this.open(null);
        assertEquals(12, this.limit.get());
        assertEquals(2, this.radius.get());

        // A limit that allows it brings it back
        edit(session, this.limit).setValue(20);
        edit(session, this.extra).setValue(3);
        assertTrue(session.save().join().isSuccess());
        assertEquals(15, this.radius.get());
        assertTrue(edit(session, this.radius).isSetForWorld());
        text = Files.readString(this.worldFile());
        assertTrue(text.contains("radius = 15") && text.contains("extra = 3"), text);
        assertFalse(text.contains("lots"), text);
    }

    @Test
    public void aWorldFileThatCantBeWrittenKeepsItsIgnoredValues() throws IOException{
        EditSession session = this.open("radius = 15\n");
        Path blocker = this.worldFile().resolveSibling(FILE + ".tmp").resolve("blocker.txt");
        this.writeFile(blocker, "blocker");
        edit(session, this.radius).setValue(6);
        assertFalse(session.save().join().isSuccess());
        Files.delete(blocker);
        Files.delete(blocker.getParent());
        edit(session, this.radius).revert();
        edit(session, this.extra).setValue(3);
        assertTrue(session.save().join().isSuccess());
        String text = Files.readString(this.worldFile());
        assertTrue(text.contains("radius = 15") && text.contains("extra = 3"), text);
    }

    @Test
    public void resettingTheTabIncludesInactiveValues() throws IOException{
        EditSession session = this.open("limit = 60\nextra = 5\n");
        assertFalse(edit(session, this.extra).isEditable());
        assertTrue(edit(session, this.extra).isResettable());
        edit(session, this.plain).setValue(3);
        session.resetToDefaults(session.getRoot(ConfigTab.SERVER));
        assertFalse(edit(session, this.extra).isSetForWorld());
        assertFalse(edit(session, this.plain).isChanged());
        assertTrue(session.save().join().isSuccess());
        assertEquals(1, this.extra.get());
        ConfigManager.onServerStopped();
        // Values in the config file stay as they are while they are inactive
        session = EditSession.create("testmod", WorldState.NONE, null);
        edit(session, this.extra).setValue(4);
        edit(session, this.limit).setValue(60);
        assertFalse(edit(session, this.extra).isResettable());
    }

    @Test
    public void previewsAndConditionsReadTheWorldsValues() throws IOException{
        EditSession session = this.open("radius = 8\n");
        assertEquals(8, session.getValues().get(this.radius));
        assertEquals(1, session.getValues().get(this.plain));
    }

    @Test
    public void anotherPlayersWorldGetsItsOwnValues() throws IOException{
        EditSession session = this.openRemote(false);
        assertTrue(session.isSavedPerWorld());
        assertFalse(edit(session, this.plain).isWorld());
        assertTrue(edit(session, this.plain).isForAllWorlds());
        edit(session, this.radius).setValue(6);
        assertTrue(this.saveRemote(session).isSuccess());
        assertFalse(session.hasChanges());
        assertEquals(6, this.radius.get());
        assertEquals(2, edit(session, this.radius).getDefault());
        assertTrue(Files.readString(this.worldFile()).contains("radius = 6"));

        session.useAsDefaults(session.getPossibleDefaults());
        assertTrue(this.saveRemote(session).isSuccess());
        assertEquals(6L, this.readToml(FILE).get("radius").asLong());
        edit(session, this.radius).resetToDefault();
        assertTrue(this.saveRemote(session).isSuccess());
        assertFalse(edit(session, this.radius).isSetForWorld());
        assertFalse(Files.readString(this.worldFile()).contains("radius = "));
        assertEquals(6, this.radius.get());
        assertNull(session.getMovedValues());
    }

    @Test
    public void aDedicatedServersValuesAreSavedInItsConfigFile() throws IOException{
        EditSession session = this.openRemote(true);
        assertFalse(session.isSavedPerWorld() || session.hasWorldValues());
        assertFalse(edit(session, this.radius).isWorld() || edit(session, this.plain).isForAllWorlds());
        edit(session, this.radius).setValue(6);
        assertTrue(session.getChangesForAllWorlds().isEmpty() && session.getPossibleDefaults().isEmpty());
        assertTrue(this.saveRemote(session).isSuccess());
        assertEquals(6, this.radius.get());
        assertEquals(6L, this.readToml(FILE).get("radius").asLong());
        assertFalse(Files.exists(this.worldFile()) && Files.readString(this.worldFile()).contains("radius = "));
        assertNull(session.getMovedValues());
    }

    @Test
    public void aDedicatedServersWorldKeepsWhatItAlreadySets() throws IOException{
        this.writeFile(this.worldFile(), "radius = 5\n");
        EditSession session = this.openRemote(true);
        assertTrue(edit(session, this.radius).isSetForWorld());
        assertFalse(edit(session, this.limit).isWorld());
        edit(session, this.radius).setValue(7);
        assertTrue(this.saveRemote(session).isSuccess());
        assertEquals(7, this.radius.get());
        assertTrue(Files.readString(this.worldFile()).contains("radius = 7"));
        assertEquals(2L, this.readToml(FILE).get("radius").asLong());
        assertNull(session.getMovedValues());

        // Without its own value, changes go to the config file from then on
        edit(session, this.radius).resetToDefault();
        assertTrue(this.saveRemote(session).isSuccess());
        RemoteValues moved = session.getMovedValues();
        assertNotNull(moved);
        session = EditSession.create("testmod", WorldState.REMOTE, null, moved);
        assertFalse(edit(session, this.radius).isWorld());
        assertEquals(2, edit(session, this.radius).getValue());
        assertNull(session.getMovedValues());
    }

    @Test
    public void changesStayWhenTheValueMovedToTheWorld(){
        EditSession before = this.openRemote(true);
        edit(before, this.radius).setValue(6);
        this.saveAsSteve(null, 4);
        EditSession after = this.askServer();
        after.copyChanges(before);
        assertTrue(edit(after, this.radius).isWorld());
        assertEquals(4, edit(after, this.radius).getStoredValue());
        assertEquals(6, edit(after, this.radius).getValue());
    }

    @Test
    public void remoteConflictsOfWorldValues(){
        EditSession session = this.openRemote(false);
        edit(session, this.radius).setValue(6);
        this.saveAsSteve(null, 4);
        CompletableFuture<SaveResult> future = session.save();
        this.platform.answer(this.platform.remoteRequests.getLast());
        RemoteProblem problem = future.join().remoteProblem();
        assertEquals(Status.CONFLICT, problem.status());
        assertSame(edit(session, this.radius), problem.conflicts().getFirst().edit());

        // Steve lets the world follow the default again, which is what "Use theirs" then does
        session.resolveConflicts(problem.conflicts(), true);
        this.saveAsSteve(4, null);
        future = session.save();
        this.platform.answer(this.platform.remoteRequests.getLast());
        problem = future.join().remoteProblem();
        assertNull(problem.conflicts().getFirst().current());
        session.resolveConflicts(problem.conflicts(), false);
        assertFalse(edit(session, this.radius).isSetForWorld());
        assertFalse(session.hasChanges());
    }

    @Test
    public void takingTheirsMovesAValueTheServersWorldLost() throws IOException{
        this.writeFile(this.worldFile(), "radius = 5\n");
        EditSession session = this.openRemote(true);
        edit(session, this.radius).setValue(6);
        this.saveAsSteve(5, null);
        CompletableFuture<SaveResult> future = session.save();
        this.platform.answer(this.platform.remoteRequests.getLast());
        RemoteProblem problem = future.join().remoteProblem();
        assertNull(session.getMovedValues());
        session.resolveConflicts(problem.conflicts(), false);
        assertFalse(session.hasChanges());

        // Changes go to the config file from then on
        RemoteValues moved = session.getMovedValues();
        assertNotNull(moved);
        session = EditSession.create("testmod", WorldState.REMOTE, null, moved);
        assertFalse(edit(session, this.radius).isWorld());
        assertEquals(2, edit(session, this.radius).getValue());
        assertNull(session.getMovedValues());
    }

    @Test
    public void aServersWorldThatGotItsOwnValueIsAConflict() throws IOException{
        for(boolean keepMine : new boolean[]{true, false}){
            EditSession session = this.openRemote(true);
            assertFalse(edit(session, this.radius).isWorld());
            edit(session, this.radius).setValue(6);
            this.saveAsSteve(null, 4);
            RemoteProblem problem = this.saveRemote(session).remoteProblem();
            assertEquals(Status.CONFLICT, problem.status());
            assertSame(edit(session, this.radius), problem.conflicts().getFirst().edit());
            assertTrue(problem.conflicts().getFirst().world());
            assertEquals(4, this.radius.get());

            session.resolveConflicts(problem.conflicts(), keepMine);
            assertEquals(keepMine, session.hasChanges());
            if(keepMine)
                assertNull(this.saveRemote(session).remoteProblem());
            assertFalse(session.hasChanges());
            assertEquals(keepMine ? 6 : 4, this.radius.get());

            // The world has its own value from then on
            RemoteValues moved = session.getMovedValues();
            assertNotNull(moved);
            session = EditSession.create("testmod", WorldState.REMOTE, null, moved);
            assertTrue(edit(session, this.radius).isWorld());
            assertEquals(keepMine ? 6 : 4, edit(session, this.radius).getValue());
            assertEquals(2, edit(session, this.radius).getDefaultEdit().getValue());
            this.saveAsSteve(keepMine ? 6 : 4, null);
        }
    }

    private void saveAsSteve(Integer from, Integer to){
        ValueImpl<Integer,?> value = impl(this.radius);
        Edit edit = new Edit("testmod-common", "radius", true, false, from == null ? null : RemoteEditing.encode(value, from), to == null ? null : RemoteEditing.encode(value, to));
        byte[] response = RemoteEditing.handleRequest(new RemoteActor(new UUID(0, 2), "Steve"), RemoteProtocol.writeRequest(new Request(1, "testmod", List.of(edit))));
        assertEquals(Status.OK, RemoteProtocol.readResponse(response).status());
    }
}
