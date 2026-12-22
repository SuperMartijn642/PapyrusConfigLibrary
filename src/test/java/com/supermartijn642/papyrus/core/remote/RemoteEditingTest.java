package com.supermartijn642.papyrus.core.remote;

import com.supermartijn642.papyrus.api.ConfigSide;
import com.supermartijn642.papyrus.api.ConfigValue;
import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.Papyrus;
import com.supermartijn642.papyrus.api.ValueLayer;
import com.supermartijn642.papyrus.api.builder.ConfigBuilder;
import com.supermartijn642.papyrus.core.CoreTestBase;
import com.supermartijn642.papyrus.core.PapyrusConfig;
import com.supermartijn642.papyrus.core.config.ApplyBatch;
import com.supermartijn642.papyrus.core.config.ChangeSource;
import com.supermartijn642.papyrus.core.config.ConfigManager;
import com.supermartijn642.papyrus.core.config.ValueImpl;
import com.supermartijn642.papyrus.core.remote.RemoteProtocol.Conflict;
import com.supermartijn642.papyrus.core.remote.RemoteProtocol.Edit;
import com.supermartijn642.papyrus.core.remote.RemoteProtocol.RemoteValue;
import com.supermartijn642.papyrus.core.remote.RemoteProtocol.Request;
import com.supermartijn642.papyrus.core.remote.RemoteProtocol.Response;
import com.supermartijn642.papyrus.core.remote.RemoteProtocol.Status;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

public class RemoteEditingTest extends CoreTestBase {

    private static final String FILE = "testmod-common.toml";
    private static final String CONFIG = "testmod-common";
    private static final UUID PLAYER = new UUID(0, 1), OTHER_PLAYER = new UUID(0, 2);
    private static final RemoteActor ALEX = new RemoteActor(PLAYER, "Alex"), STEVE = new RemoteActor(OTHER_PLAYER, "Steve");
    private static final long START = 1_000_000_000_000L, SECOND = 1_000_000_000L;

    private ConfigValue<Integer> radius;
    private ConfigValue<Integer> restart;
    private ConfigValue<Integer> locked;
    private ConfigValue<Integer> hidden;
    private ConfigValue<Integer> min;
    private ConfigValue<Integer> max;
    private ConfigValue<Boolean> glow;
    private ConfigValue<Integer> client;
    private ConfigValue<Integer> otherRadius;
    /**
     * Makes the check over min and max fail, without either of them changing.
     */
    private boolean broken;
    private int requestId;

    @BeforeEach
    public void allowEditing(){
        RemoteEditing.reset();
        this.platform.editors = (player, modid) -> modid.equals("testmod");
    }

    private void build(){
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        this.radius = builder.intValue("radius").range(1, 6).defaultValue(2).live();
        this.restart = builder.intValue("restart").defaultValue(10).gameRestart();
        this.locked = builder.intValue("locked").defaultValue(3).live().locked();
        this.hidden = builder.intValue("hidden").defaultValue(4).live().hidden();
        this.min = builder.intValue("min").defaultValue(1).live();
        this.max = builder.intValue("max").defaultValue(8).live();
        this.glow = builder.booleanValue("glow").defaultValue(false).live();
        builder.check(values -> !this.broken && values.get(this.min) <= values.get(this.max), Message.literal("Min must not be above max"), this.min, this.max);
        builder.build();

        ConfigBuilder clientBuilder = Papyrus.builder("testmod", ConfigSide.CLIENT);
        this.client = clientBuilder.intValue("client").defaultValue(5).live();
        clientBuilder.build();

        ConfigBuilder otherBuilder = Papyrus.builder("othermod", ConfigSide.COMMON);
        this.otherRadius = otherBuilder.intValue("radius").defaultValue(2).live();
        otherBuilder.build();

        this.platform.sentSyncs.clear();
    }

    @SuppressWarnings("unchecked")
    private static <T> ValueImpl<T,?> impl(ConfigValue<T> value){
        return (ValueImpl<T,?>)value;
    }

    private static <T> byte[] bytes(ConfigValue<T> value, T object){
        return RemoteEditing.encode(impl(value), object);
    }

    private static <T> Edit edit(ConfigValue<T> value, T base, T newValue){
        return new Edit(impl(value).getConfig().getId(), value.getPath(), false, true, bytes(value, base), bytes(value, newValue));
    }

    private static void reload(){
        ConfigManager.reloadFile(ConfigManager.getConfig(CONFIG).getFile());
    }

    private byte[] request(List<Edit> edits){
        return RemoteProtocol.writeRequest(new Request(++this.requestId, "testmod", edits));
    }

    private Response send(RemoteActor player, byte[] data){
        return RemoteProtocol.readResponse(RemoteEditing.handleRequest(player, data));
    }

    private Response fetch(){
        return this.send(ALEX, this.request(null));
    }

    private Response save(RemoteActor player, Edit... edits){
        return this.send(player, this.request(List.of(edits)));
    }

    private Response fetchAt(RemoteActor player, long nanos){
        return RemoteProtocol.readResponse(RemoteEditing.handleRequest(player, this.request(null), nanos));
    }

    private static RemoteValue find(Response response, String path){
        return response.values().stream().filter(value -> value.path().equals(path)).findFirst().orElseThrow();
    }

    private static Set<String> names(Response response){
        return response.values().stream().map(value -> value.configId() + "/" + value.path()).collect(Collectors.toSet());
    }

    private void assertNothingSent(){
        assertTrue(this.platform.sentSyncs.isEmpty());
        assertTrue(this.platform.notices.isEmpty());
    }

    /**
     * Sends a valid edit of max together with the edits, which must get all of it refused.
     */
    private Response assertRefused(Edit... bad) throws IOException{
        String before = this.readConfig(FILE);
        List<Edit> edits = new ArrayList<>();
        edits.add(edit(this.max, 8, 9));
        edits.addAll(Arrays.asList(bad));
        Response response = this.send(ALEX, this.request(edits));
        assertEquals(Status.INVALID, response.status());
        assertTrue(response.values().isEmpty());
        assertTrue(response.conflicts().isEmpty());
        assertEquals(1, response.problems().size());
        assertEquals(bad[bad.length - 1].configId(), response.problems().get(0).configId());
        assertEquals(bad[bad.length - 1].path(), response.problems().get(0).path());
        assertEquals(before, this.readConfig(FILE));
        assertEquals(8, this.max.get());
        assertEquals(2, this.radius.get());
        this.assertNothingSent();
        return response;
    }

    // Fetching

    @Test
    public void fetchGivesStoredPendingAndDefaultValues() throws IOException{
        this.writeFile(this.gameDirectory.resolve("defaultconfigs").resolve(FILE), "radius = 3\n");
        this.writeConfig(FILE, "radius = 4\nrestart = 10\n");
        this.build();
        this.writeConfig(FILE, "radius = 4\nrestart = 20\n");
        reload();
        assertEquals(10, this.restart.get());

        Response response = this.fetch();
        assertEquals(this.requestId, response.id());
        assertEquals(Status.OK, response.status());
        RemoteValue radiusValue = find(response, "radius");
        assertEquals(CONFIG, radiusValue.configId());
        assertArrayEquals(bytes(this.radius, 4), radiusValue.stored());
        assertNull(radiusValue.pending());
        assertArrayEquals(bytes(this.radius, 3), radiusValue.defaultValue());
        RemoteValue restartValue = find(response, "restart");
        assertArrayEquals(bytes(this.restart, 20), restartValue.stored());
        assertArrayEquals(bytes(this.restart, 20), restartValue.pending());
        assertNull(restartValue.defaultValue());
    }

    @Test
    public void fetchLeavesOutClientAndHiddenValuesAndOtherMods(){
        this.build();
        Set<String> expected = Set.of(CONFIG + "/radius", CONFIG + "/restart", CONFIG + "/locked", CONFIG + "/min", CONFIG + "/max", CONFIG + "/glow");
        assertEquals(expected, names(this.fetch()));
    }

    @Test
    public void fetchOnADedicatedServerLeavesOutValuesThatArentThere(){
        this.platform.physicalClient = false;
        this.build();
        assertFalse(impl(this.client).isPresent());
        assertFalse(names(this.fetch()).contains("testmod-client/client"));
    }

    // Permission

    @Test
    public void withoutPermissionNothingIsGivenOrChanged() throws IOException{
        Papyrus.register(PapyrusConfig.class);
        this.build();
        this.platform.editors = (player, modid) -> false;
        String before = this.readConfig(FILE);

        for(Response response : List.of(this.fetch(), this.save(ALEX, edit(this.radius, 2, 5)))){
            assertEquals(Status.NOT_ALLOWED, response.status());
            assertTrue(response.values().isEmpty());
        }
        assertEquals(before, this.readConfig(FILE));
        assertEquals(2, this.radius.get());
        this.assertNothingSent();
    }

    @Test
    public void disabledRemoteEditingIsReportedAndChangesNothing() throws IOException{
        Papyrus.register(PapyrusConfig.class);
        this.build();
        // The platform gives nobody permission while it is off
        this.platform.editors = (player, modid) -> false;
        ValueImpl<Boolean,?> enabled = impl(PapyrusConfig.REMOTE_EDITING_ENABLED);
        try{
            enabled.setLayer(ValueLayer.CONFIG_FILE, false);
            enabled.refresh(new ApplyBatch(ChangeSource.FILE), false);
            assertFalse(enabled.get());
            String before = this.readConfig(FILE);

            for(Response response : List.of(this.fetch(), this.save(ALEX, edit(this.radius, 2, 5)))){
                assertEquals(Status.DISABLED, response.status());
                assertTrue(response.values().isEmpty());
            }
            assertEquals(before, this.readConfig(FILE));
            assertEquals(2, this.radius.get());
            this.assertNothingSent();
        }finally{
            // Papyrus's own config outlives the test
            enabled.setLayer(ValueLayer.CONFIG_FILE, null);
            enabled.refresh(new ApplyBatch(ChangeSource.FILE), false);
        }
    }

    @Test
    public void unreadableRequestsGetAnError(){
        this.build();
        byte[] data = this.request(null);
        Response response = this.send(ALEX, Arrays.copyOf(data, data.length + 1));
        assertEquals(Status.ERROR, response.status());
        assertEquals(this.requestId, response.id());
    }

    // Saving

    @Test
    public void savingWritesAppliesSendsAndTellsTheOtherEditors() throws IOException{
        this.build();
        Response response = this.save(ALEX, edit(this.radius, 2, 5));
        assertEquals(Status.OK, response.status());
        assertTrue(response.problems().isEmpty());
        assertTrue(response.failedFiles().isEmpty());
        assertArrayEquals(bytes(this.radius, 5), find(response, "radius").stored());
        assertEquals(5L, this.readToml(FILE).get("radius").asLong());
        assertEquals(5, this.radius.get());
        assertEquals(List.of(CONFIG), this.platform.sentSyncs);
        assertEquals(1, this.platform.notices.size());
        assertEquals("papyrus.remote.notice", this.platform.notices.get(0).getTranslationKey());
        assertEquals("Alex changed radius of Test Mod from 2 to 5", this.platform.notices.get(0).getText());
        assertEquals(List.of(PLAYER), this.platform.noticeExceptions);
    }

    @Test
    public void savedRestartValuesStayPending() throws IOException{
        this.build();
        Response response = this.save(ALEX, edit(this.restart, 10, 20));
        assertEquals(Status.OK, response.status());
        assertEquals(20L, this.readToml(FILE).get("restart").asLong());
        assertEquals(10, this.restart.get());
        assertEquals(20, impl(this.restart).getPending().orElseThrow());
        assertArrayEquals(bytes(this.restart, 20), find(response, "restart").stored());
        assertArrayEquals(bytes(this.restart, 20), find(response, "restart").pending());
        assertEquals(1, this.platform.notices.size());
    }

    @Test
    public void unreadableValuesRefuseTheWholeSave() throws IOException{
        this.build();
        this.assertRefused(new Edit(CONFIG, "radius", false, true, bytes(this.radius, 2), new byte[]{1}));
        this.assertRefused(new Edit(CONFIG, "radius", false, true, bytes(this.radius, 2), new byte[]{0, 0, 0, 5, 0}));
    }

    @Test
    public void outOfRangeValuesRefuseTheWholeSave() throws IOException{
        this.build();
        this.assertRefused(edit(this.radius, 2, 99));
    }

    @Test
    public void unknownValuesRefuseTheWholeSave() throws IOException{
        this.build();
        byte[] two = bytes(this.radius, 2), five = bytes(this.radius, 5);
        this.assertRefused(new Edit(CONFIG, "nope", false, true, two, five));
        this.assertRefused(new Edit("testmod-server", "radius", false, true, two, five));
    }

    @Test
    public void hiddenValuesRefuseTheWholeSave() throws IOException{
        this.build();
        this.assertRefused(edit(this.hidden, 4, 5));
        assertEquals(4, this.hidden.get());
    }

    @Test
    public void lockedValuesRefuseTheWholeSave() throws IOException{
        this.build();
        Response response = this.assertRefused(edit(this.locked, 3, 5));
        assertEquals("Can only be changed in the config file", response.problems().get(0).text());
        assertEquals(3, this.locked.get());
    }

    @Test
    public void clientValuesRefuseTheWholeSave() throws IOException{
        this.build();
        this.assertRefused(edit(this.client, 5, 6));
        assertEquals(5, this.client.get());
    }

    @Test
    public void valuesOfAnotherModRefuseTheWholeSave() throws IOException{
        this.build();
        String before = this.readConfig("othermod-common.toml");
        // Allowed to edit testmod only, which is what the request names
        this.assertRefused(edit(this.otherRadius, 2, 5));
        assertEquals(before, this.readConfig("othermod-common.toml"));
        assertEquals(2, this.otherRadius.get());
    }

    @Test
    public void changingAValueTwiceRefusesTheWholeSave() throws IOException{
        this.build();
        this.assertRefused(edit(this.radius, 2, 3), edit(this.radius, 2, 4));
    }

    // Conflicts

    @Test
    public void staleValuesConflictAndNothingIsApplied() throws IOException{
        this.build();
        assertEquals(Status.OK, this.save(ALEX, edit(this.radius, 2, 5)).status());
        String before = this.readConfig(FILE);
        this.platform.sentSyncs.clear();

        Response response = this.save(STEVE, edit(this.max, 8, 9), edit(this.radius, 2, 3));
        assertEquals(Status.CONFLICT, response.status());
        assertTrue(response.problems().isEmpty());
        assertEquals(1, response.conflicts().size());
        Conflict conflict = response.conflicts().get(0);
        assertEquals(CONFIG, conflict.configId());
        assertEquals("radius", conflict.path());
        assertEquals("Alex", conflict.changedBy());
        assertArrayEquals(bytes(this.radius, 5), conflict.current());
        assertEquals(before, this.readConfig(FILE));
        assertEquals(5, this.radius.get());
        assertEquals(8, this.max.get());
        assertTrue(this.platform.sentSyncs.isEmpty());
        assertEquals(1, this.platform.notices.size());
    }

    @Test
    public void changesToTheFileConflictWithoutAName() throws IOException{
        this.build();
        this.save(ALEX, edit(this.radius, 2, 5));
        this.writeConfig(FILE, "radius = 4\n");
        reload();
        Response response = this.save(STEVE, edit(this.radius, 2, 3));
        assertEquals(Status.CONFLICT, response.status());
        assertNull(response.conflicts().get(0).changedBy());
        assertArrayEquals(bytes(this.radius, 4), response.conflicts().get(0).current());
    }

    @Test
    public void makingTheSameChangeIsNoConflict() throws IOException{
        this.build();
        this.writeConfig(FILE, "radius = 5\n");
        reload();
        Response response = this.save(ALEX, edit(this.radius, 2, 5), edit(this.max, 8, 9));
        assertEquals(Status.OK, response.status());
        assertTrue(response.conflicts().isEmpty());
        assertEquals(5, this.radius.get());
        assertEquals(9, this.max.get());
    }

    @Test
    public void unreadableBaseValuesConflict() throws IOException{
        this.build();
        String before = this.readConfig(FILE);
        for(byte[] base : List.of(new byte[]{1, 2}, new byte[]{0, 0, 0, 2, 0})){
            Response response = this.save(ALEX, edit(this.max, 8, 9), new Edit(CONFIG, "radius", false, true, base, bytes(this.radius, 5)));
            assertEquals(Status.CONFLICT, response.status());
            assertEquals(1, response.conflicts().size());
            assertEquals("radius", response.conflicts().get(0).path());
        }
        assertEquals(before, this.readConfig(FILE));
        assertEquals(2, this.radius.get());
        assertEquals(8, this.max.get());
        this.assertNothingSent();
    }

    // Checks over several values

    @Test
    public void checksOverEditedValuesRefuseTheWholeSave() throws IOException{
        this.build();
        String before = this.readConfig(FILE);
        Response response = this.save(ALEX, edit(this.radius, 2, 5), edit(this.min, 1, 9));
        assertEquals(Status.INVALID, response.status());
        assertEquals(1, response.problems().size());
        assertEquals("min", response.problems().get(0).path());
        assertEquals("Min must not be above max", response.problems().get(0).text());
        assertEquals(before, this.readConfig(FILE));
        assertEquals(1, this.min.get());
        assertEquals(2, this.radius.get());
        this.assertNothingSent();
    }

    @Test
    public void checksSeeAllEditedValuesTogether(){
        this.build();
        assertEquals(Status.OK, this.save(ALEX, edit(this.min, 1, 9), edit(this.max, 8, 10)).status());
        assertEquals(9, this.min.get());
        assertEquals(10, this.max.get());
    }

    @Test
    public void failedChecksWithoutAnEditedValueDontBlock(){
        this.build();
        this.broken = true;
        assertEquals(Status.OK, this.save(ALEX, edit(this.radius, 2, 5)).status());
        assertEquals(5, this.radius.get());
    }

    // Rate limit

    @Test
    public void tooManyRequestsGetBusyUntilTheyComeBack(){
        this.build();
        for(int i = 0; i < 10; i++)
            assertEquals(Status.OK, this.fetchAt(ALEX, START).status(), "request " + i);
        Response busy = this.fetchAt(ALEX, START);
        assertEquals(Status.BUSY, busy.status());
        assertEquals(this.requestId, busy.id());
        assertTrue(busy.values().isEmpty());
        // Each player has their own
        assertEquals(Status.OK, this.fetchAt(STEVE, START).status());

        assertEquals(Status.OK, this.fetchAt(ALEX, START + SECOND / 2).status());
        assertEquals(Status.BUSY, this.fetchAt(ALEX, START + SECOND / 2).status());

        // No more than the most at once, however long the wait
        for(int i = 0; i < 10; i++)
            assertEquals(Status.OK, this.fetchAt(ALEX, START + 100 * SECOND).status(), "request " + i);
        assertEquals(Status.BUSY, this.fetchAt(ALEX, START + 100 * SECOND).status());
    }

    @Test
    public void busyRequestsChangeNothingAndLeavingForgetsTheRate() throws IOException{
        this.build();
        for(int i = 0; i < 10; i++)
            this.fetchAt(ALEX, START);
        String before = this.readConfig(FILE);
        byte[] data = this.request(List.of(edit(this.radius, 2, 5)));
        assertEquals(Status.BUSY, RemoteProtocol.readResponse(RemoteEditing.handleRequest(ALEX, data, START)).status());
        assertEquals(Status.BUSY, RemoteProtocol.readResponse(RemoteEditing.handleRequest(ALEX, new byte[0], START)).status());
        assertEquals(before, this.readConfig(FILE));
        assertEquals(2, this.radius.get());

        RemoteEditing.onPlayerLeft(PLAYER);
        assertEquals(Status.OK, this.fetchAt(ALEX, START).status());
    }

    // Notices

    @Test
    public void fourChangesGiveANoticeEach(){
        this.build();
        this.save(ALEX, edit(this.radius, 2, 5), edit(this.restart, 10, 20), edit(this.min, 1, 2), edit(this.max, 8, 9));
        assertEquals(4, this.platform.notices.size());
    }

    @Test
    public void moreThanFourChangesGiveOneNotice(){
        this.build();
        this.save(ALEX, edit(this.radius, 2, 5), edit(this.restart, 10, 20), edit(this.min, 1, 2), edit(this.max, 8, 9), edit(this.glow, false, true));
        assertEquals(1, this.platform.notices.size());
        assertEquals("papyrus.remote.notice_many", this.platform.notices.get(0).getTranslationKey());
        assertEquals("Alex changed 5 values of Test Mod", this.platform.notices.get(0).getText());
        assertEquals(List.of(PLAYER), this.platform.noticeExceptions);
    }

    // Values of the open world

    private static Edit worldEdit(ConfigValue<Integer> value, Integer base, Integer newValue){
        return new Edit(impl(value).getConfig().getId(), value.getPath(), true, false, base == null ? null : bytes(value, base), newValue == null ? null : bytes(value, newValue));
    }

    @Test
    public void worldValuesAreSavedInTheWorldsFile() throws IOException{
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        this.radius = builder.intValue("radius").range(1, 6).defaultValue(2).live().perWorld();
        this.max = builder.intValue("max").defaultValue(8).live();
        builder.build();
        // Without an open world there is nothing to save it in
        this.assertRefused(worldEdit(this.radius, null, 5));

        Path world = this.gameDirectory.resolve("world"), worldFile = world.resolve("serverconfig").resolve(FILE);
        ConfigManager.onServerStarting(world);
        try{
            assertTrue(find(this.fetch(), "radius").perWorld());
            assertFalse(find(this.fetch(), "max").perWorld());
            assertNull(find(this.fetch(), "radius").worldValue());
            this.assertRefused(worldEdit(this.max, null, 5));

            this.platform.notices.clear();
            Response response = this.save(ALEX, worldEdit(this.radius, null, 5));
            assertEquals(Status.OK, response.status());
            assertArrayEquals(bytes(this.radius, 5), find(response, "radius").worldValue());
            assertArrayEquals(bytes(this.radius, 2), find(response, "radius").stored());
            assertEquals(5, this.radius.get());
            assertTrue(Files.readString(worldFile).contains("radius = 5"));
            assertEquals(2L, this.readToml(FILE).get("radius").asLong());
            assertEquals("papyrus.remote.notice_world", this.platform.notices.getLast().getTranslationKey());

            // Someone who still sees the world without its own value
            response = this.save(STEVE, worldEdit(this.radius, null, 6));
            assertEquals(Status.CONFLICT, response.status());
            assertTrue(response.conflicts().get(0).world());
            assertArrayEquals(bytes(this.radius, 5), response.conflicts().get(0).current());
            assertEquals("Alex", response.conflicts().get(0).changedBy());

            // Someone whose edit is for the config file as the world had no value of its own yet
            response = this.save(STEVE, new Edit(CONFIG, "radius", false, false, bytes(this.radius, 2), bytes(this.radius, 6)));
            assertEquals(Status.CONFLICT, response.status());
            assertTrue(response.conflicts().get(0).world());
            assertArrayEquals(bytes(this.radius, 5), response.conflicts().get(0).current());
            assertEquals(2L, this.readToml(FILE).get("radius").asLong());

            // Both at once, the world follows the new default
            assertEquals(Status.OK, this.save(ALEX, edit(this.radius, 2, 3), worldEdit(this.radius, 5, null)).status());
            assertEquals(3, this.radius.get());
            assertNull(find(this.fetch(), "radius").worldValue());

            // The world lost its value in the meantime
            response = this.save(STEVE, worldEdit(this.radius, 5, 6));
            assertEquals(Status.CONFLICT, response.status());
            assertNull(response.conflicts().get(0).current());
        }finally{
            ConfigManager.onServerStopped();
        }
    }

    @Test
    public void noticesOfBothFilesHaveTheirOwnOldValue(){
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        this.radius = builder.intValue("radius").range(1, 6).defaultValue(2).live().perWorld();
        builder.build();
        ConfigManager.onServerStarting(this.gameDirectory.resolve("world"));
        try{
            this.platform.notices.clear();
            assertEquals(Status.OK, this.save(ALEX, edit(this.radius, 2, 3), worldEdit(this.radius, null, 5)).status());
            List<String> notices = this.platform.notices.stream().map(Message::getText).toList();
            assertTrue(notices.contains("Alex changed radius of Test Mod from 2 to 3"), notices.toString());
            assertTrue(notices.contains("Alex changed radius of Test Mod from 2 to 5 in this world"), notices.toString());
        }finally{
            ConfigManager.onServerStopped();
        }
    }

    // Failed writes

    @Test
    public void whenOneFileFailsTheWorldGetsNoFile() throws IOException{
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        this.radius = builder.intValue("radius").range(1, 6).defaultValue(2).live().perWorld();
        builder.build();
        Path world = this.gameDirectory.resolve("world");
        ConfigManager.onServerStarting(world);
        try{
            Path blocker = this.configFile(FILE + ".tmp").resolve("blocker.txt");
            this.writeFile(blocker, "blocker");
            assertEquals(Status.FAILED, this.save(ALEX, worldEdit(this.radius, null, 5), edit(this.radius, 2, 3)).status());
            assertFalse(Files.exists(world.resolve("serverconfig").resolve(FILE)));
            assertEquals(2, this.radius.get());
            assertNull(impl(this.radius).getLayer(ValueLayer.WORLD_FILE));
        }finally{
            ConfigManager.onServerStopped();
        }
    }

    @Test
    public void unwritableFilesFailAndKeepTheValues() throws IOException{
        this.build();
        // Saving starts with this temporary file, which can't be written with a folder in its place
        Path file = this.configFile(FILE + ".tmp");
        this.writeFile(file.resolve("blocker.txt"), "blocker");
        String before = this.readConfig(FILE);

        Response response = this.save(ALEX, edit(this.radius, 2, 5));
        assertEquals(Status.FAILED, response.status());
        assertEquals(List.of(FILE), response.failedFiles());
        assertArrayEquals(bytes(this.radius, 2), find(response, "radius").stored());
        assertEquals(2, this.radius.get());
        assertEquals(2, impl(this.radius).fileTarget());
        assertEquals(before, this.readConfig(FILE));
        this.assertNothingSent();
    }

    @Test
    public void whenOneFileFailsNoneIsSaved() throws IOException{
        this.build();
        ConfigBuilder builder = Papyrus.builder("testmod", "second", ConfigSide.COMMON);
        ConfigValue<Integer> second = builder.intValue("second").defaultValue(1).live();
        builder.build();
        Path file = this.configFile(impl(second).getConfig().getFile().getRelativePath() + ".tmp");
        this.writeFile(file.resolve("blocker.txt"), "blocker");
        String before = this.readConfig(FILE);
        this.platform.sentSyncs.clear();

        for(boolean secondFirst : new boolean[]{false, true}){
            Edit radius = edit(this.radius, 2, 5), other = edit(second, 1, 7);
            Response response = secondFirst ? this.save(ALEX, other, radius) : this.save(ALEX, radius, other);
            assertEquals(Status.FAILED, response.status());
            assertEquals(before, this.readConfig(FILE));
            assertEquals(2, this.radius.get());
            assertEquals(2, impl(this.radius).fileTarget());
            assertEquals(1, second.get());
            this.assertNothingSent();
        }
    }

    // Files changed by hand

    @Test
    public void fetchReadsAFileThatWasJustEdited() throws IOException{
        this.build();
        this.writeConfig(FILE, "radius = 4\n");
        assertArrayEquals(bytes(this.radius, 4), find(this.fetch(), "radius").stored());
        assertEquals(4, this.radius.get());
    }

    @Test
    public void savingKeepsAnEditOfTheFileThatWasntReadYet() throws IOException{
        this.build();
        this.writeConfig(FILE, "radius = 4\nmin = 3\n");
        Response response = this.save(ALEX, edit(this.radius, 2, 5));
        assertEquals(Status.CONFLICT, response.status());
        assertEquals(4L, this.readToml(FILE).get("radius").asLong());

        assertEquals(Status.OK, this.save(ALEX, edit(this.max, 8, 9)).status());
        assertEquals(4L, this.readToml(FILE).get("radius").asLong());
        assertEquals(3L, this.readToml(FILE).get("min").asLong());
        assertEquals(9L, this.readToml(FILE).get("max").asLong());
        assertEquals(3, this.min.get());
    }

    @Test
    public void savingDoesntReplaceAFileWithMistakes() throws IOException{
        this.build();
        String broken = "radius = = 4\n";
        this.writeConfig(FILE, broken);
        for(int i = 0; i < 2; i++){
            Response response = this.save(ALEX, edit(this.radius, 2, 5));
            assertEquals(Status.FAILED, response.status());
            assertEquals(List.of(FILE), response.failedFiles());
            assertEquals(broken, this.readConfig(FILE));
            assertEquals(2, this.radius.get());
        }
        // Works again once the file is right
        this.writeConfig(FILE, "radius = 3\n");
        assertEquals(Status.OK, this.save(ALEX, edit(this.radius, 3, 5)).status());
        assertEquals(5L, this.readToml(FILE).get("radius").asLong());
    }

    // Checks and sizes

    @Test
    public void checksOfAnotherConfigRefuseTheSave() throws IOException{
        this.build();
        ConfigBuilder builder = Papyrus.builder("testmod", "second", ConfigSide.COMMON);
        ConfigValue<Integer> limit = builder.intValue("limit").defaultValue(4).live();
        builder.check(values -> values.get(this.radius) <= values.get(limit), Message.literal("Radius must not be above the limit"), this.radius, limit);
        builder.build();
        String before = this.readConfig(FILE);
        Response response = this.save(ALEX, edit(this.radius, 2, 5));
        assertEquals(Status.INVALID, response.status());
        assertEquals("Radius must not be above the limit", response.problems().get(0).text());
        assertEquals(before, this.readConfig(FILE));
        assertEquals(Status.OK, this.save(ALEX, edit(this.radius, 2, 5), edit(limit, 4, 5)).status());
    }

    @Test
    public void valuesTooLargeToSyncAreRefused(){
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        ConfigValue<String> text = builder.stringValue("text").maxLength(10_000_000).defaultValue("").live();
        builder.build();
        assertEquals(Status.OK, this.save(ALEX, edit(text, "", "a".repeat(1000))).status());
        Response response = this.save(ALEX, edit(text, "a".repeat(1000), "a".repeat(RemoteEditing.MAX_VALUE_BYTES + 1)));
        assertEquals(Status.INVALID, response.status());
        assertEquals("Too large to send to the players", response.problems().get(0).text());
        assertEquals(1000, text.get().length());
    }
}
