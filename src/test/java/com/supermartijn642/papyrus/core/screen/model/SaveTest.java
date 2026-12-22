package com.supermartijn642.papyrus.core.screen.model;

import com.supermartijn642.papyrus.api.ChangeCause;
import com.supermartijn642.papyrus.api.ConfigSide;
import com.supermartijn642.papyrus.api.ConfigValue;
import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.Papyrus;
import com.supermartijn642.papyrus.api.ValueLayer;
import com.supermartijn642.papyrus.api.builder.ConfigBuilder;
import com.supermartijn642.papyrus.core.CoreTestBase;
import com.supermartijn642.papyrus.core.config.ConfigManager;
import com.supermartijn642.papyrus.core.config.FileLayer;
import com.supermartijn642.papyrus.core.config.ScreenEdit;
import com.supermartijn642.papyrus.core.config.ValueImpl;
import com.supermartijn642.papyrus.core.screen.WorldState;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static com.supermartijn642.papyrus.core.screen.model.EditSessionTest.edit;
import static org.junit.jupiter.api.Assertions.*;

public class SaveTest extends CoreTestBase {

    private static final String COMMON_FILE = "testmod-common.toml";
    private static final String CLIENT_FILE = "testmod-client.toml";

    private final List<String> radiusChanges = new ArrayList<>();
    private final List<ChangeCause> causes = new ArrayList<>();
    private ConfigValue<Integer> radius;
    private ConfigValue<Integer> local;
    private ConfigValue<Integer> zoom;

    private void build(){
        ConfigBuilder common = Papyrus.builder("testmod", ConfigSide.COMMON);
        this.radius = common.intValue("radius").range(1, 6).defaultValue(2).live().onChange((oldValue, newValue) -> this.radiusChanges.add(oldValue + "->" + newValue));
        this.local = common.intValue("local").defaultValue(1).live();
        common.onChange(changes -> this.causes.add(changes.getCause()));
        common.build();
        ConfigBuilder client = Papyrus.builder("testmod", ConfigSide.CLIENT);
        this.zoom = client.intValue("zoom").defaultValue(1).live();
        client.build();
    }

    @SuppressWarnings("unchecked")
    private static <T> ValueImpl<T,?> impl(ConfigValue<T> value){
        return (ValueImpl<T,?>)value;
    }

    @Test
    public void savesToTheFilesAndAppliesLiveValues() throws Exception{
        this.build();
        EditSession session = EditSession.create("testmod", WorldState.NONE, null);
        edit(session, this.radius).setValue(5);
        edit(session, this.zoom).setValue(3);
        this.platform.taskSides.clear();

        SaveResult result = session.save().join();
        assertTrue(result.isSuccess());
        assertFalse(result.needsExitMessage());
        assertEquals(5, this.radius.get());
        assertEquals(3, this.zoom.get());
        assertEquals(5, impl(this.radius).getLayer(ValueLayer.CONFIG_FILE));
        assertTrue(this.readConfig(COMMON_FILE).contains("radius = 5"));
        assertTrue(this.readConfig(CLIENT_FILE).contains("zoom = 3"));
        assertEquals(List.of("2->5"), this.radiusChanges);
        assertEquals(List.of(ChangeCause.SCREEN), this.causes);
        // The common file on the server thread, the client file on the client thread
        assertTrue(this.platform.taskSides.contains(true));
        assertTrue(this.platform.taskSides.contains(false));

        // The session starts over from the saved values
        ValueEdit<Integer> radius = edit(session, this.radius);
        assertEquals(5, radius.getStoredValue());
        assertFalse(radius.isChanged());
        assertTrue(radius.isNotDefault());
        assertFalse(session.hasChanges());
        assertFalse(session.canUndo());
    }

    @Test
    public void defaultValuesClearTheLayer() throws Exception{
        this.writeConfig(COMMON_FILE, "radius = 4\n");
        this.build();
        assertEquals(4, impl(this.radius).getLayer(ValueLayer.CONFIG_FILE));
        EditSession session = EditSession.create("testmod", WorldState.NONE, null);
        edit(session, this.radius).resetToDefault();
        assertTrue(session.save().join().isSuccess());
        assertNull(impl(this.radius).getLayer(ValueLayer.CONFIG_FILE));
        assertEquals(2, this.radius.get());
        assertFalse(edit(session, this.radius).isNotDefault());
    }

    @Test
    public void untouchedFilesArentWritten() throws Exception{
        this.build();
        Files.delete(this.configFile(COMMON_FILE));
        EditSession session = EditSession.create("testmod", WorldState.NONE, null);
        edit(session, this.zoom).setValue(3);
        assertTrue(session.save().join().isSuccess());
        assertFalse(Files.exists(this.configFile(COMMON_FILE)));
        assertTrue(this.causes.isEmpty());
    }

    @Test
    public void nothingToSaveCompletesAtOnce(){
        this.build();
        EditSession session = EditSession.create("testmod", WorldState.NONE, null);
        SaveResult result = session.save().join();
        assertTrue(result.isSuccess());
        assertFalse(result.needsExitMessage());
    }

    @Test
    public void failedWritesKeepTheOldValues() throws Exception{
        this.build();
        EditSession session = EditSession.create("testmod", WorldState.NONE, null);
        edit(session, this.radius).setValue(5);
        edit(session, this.zoom).setValue(3);
        // A folder in the file's place can't be replaced
        Path file = this.configFile(COMMON_FILE);
        Files.delete(file);
        this.writeFile(file.resolve("blocker.txt"), "blocker");

        SaveResult result = session.save().join();
        assertFalse(result.isSuccess());
        assertEquals(List.of(FileLayer.global(ConfigManager.getConfig("testmod-common").getFile())), result.failedFiles());
        assertNull(impl(this.radius).getLayer(ValueLayer.CONFIG_FILE));
        assertEquals(2, this.radius.get());
        assertTrue(this.radiusChanges.isEmpty());
        // The other file still saved
        assertEquals(3, this.zoom.get());
        // The failed edit stays as edited, so saving can be tried again
        ValueEdit<Integer> radius = edit(session, this.radius);
        assertEquals(5, radius.getValue());
        assertTrue(radius.isChanged());
        assertFalse(edit(session, this.zoom).isChanged());
        assertTrue(session.canSave());
    }

    @Test
    public void invalidEditsArentSaved(){
        this.build();
        EditSession session = EditSession.create("testmod", WorldState.NONE, null);
        edit(session, this.radius).setValue(9);
        edit(session, this.local).setValue(7);
        assertFalse(session.canSave());
        assertTrue(session.save().join().isSuccess());
        assertEquals(2, this.radius.get());
        assertEquals(7, this.local.get());
        assertTrue(edit(session, this.radius).isChanged());
    }

    @Test
    public void restartAndRejoinValuesAreListed(){
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        ConfigValue<Integer> restart = builder.intValue("restart").defaultValue(1).gameRestart();
        ConfigValue<Integer> rejoin = builder.intValue("rejoin").defaultValue(1).rejoin();
        ConfigValue<Integer> live = builder.intValue("live").defaultValue(1).live();
        builder.build();
        ConfigManager.onServerStarting(this.gameDirectory.resolve("world"));

        EditSession session = EditSession.create("testmod", WorldState.SINGLEPLAYER, null);
        edit(session, restart).setValue(2);
        edit(session, rejoin).setValue(2);
        edit(session, live).setValue(2);
        SaveResult result = session.save().join();
        assertTrue(result.isSuccess());
        assertTrue(result.needsExitMessage());
        assertEquals(List.of(edit(session, restart)), result.gameRestart());
        assertEquals(List.of(edit(session, rejoin)), result.rejoin());
        assertEquals(1, restart.get());
        assertEquals(1, rejoin.get());
        assertEquals(2, live.get());
        assertEquals(2, edit(session, restart).getPendingValue().orElseThrow());
        assertEquals(2, edit(session, restart).getStoredValue());
        assertEquals(2, ConfigCounts.countPending("testmod"));
        assertEquals(3, ConfigCounts.countNotDefault("testmod"));
        assertEquals(3, ConfigCounts.countShown("testmod"));
        ConfigManager.onServerStopped();
    }

    @Test
    public void invalidEditsAreCorrectedOrSkipped(){
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        ConfigValue<Integer> radius = builder.intValue("radius").range(1, 6).defaultValue(2).live();
        ConfigValue<Integer> even = builder.intValue("even").defaultValue(2).live().validate(value -> value % 2 == 0, Message.literal("Must be even"));
        builder.build();
        List<FileLayer> failed = ConfigManager.applyScreenEdits(List.of(new ScreenEdit<>(impl(radius), 99), new ScreenEdit<>(impl(even), 3))).join();
        assertTrue(failed.isEmpty());
        // Clamped to the range
        assertEquals(6, radius.get());
        assertEquals(6, impl(radius).getLayer(ValueLayer.CONFIG_FILE));
        // Can't be corrected: left alone
        assertEquals(2, even.get());
        assertNull(impl(even).getLayer(ValueLayer.CONFIG_FILE));
    }
}
