package com.supermartijn642.papyrus.core.remote;

import com.supermartijn642.papyrus.api.ConfigSide;
import com.supermartijn642.papyrus.api.ConfigValue;
import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.Papyrus;
import com.supermartijn642.papyrus.api.builder.ConfigBuilder;
import com.supermartijn642.papyrus.api.condition.Condition;
import com.supermartijn642.papyrus.core.CoreTestBase;
import com.supermartijn642.papyrus.core.config.ConfigManager;
import com.supermartijn642.papyrus.core.remote.RemoteCommands.CommandProblem;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

public class RemoteCommandsTest extends CoreTestBase {

    private static final String FILE = "testmod-common.toml";
    private static final RemoteActor CONSOLE = new RemoteActor(null, "Server");

    public enum Mode {
        FAST, SLOW
    }

    private ConfigValue<Integer> radius;
    private ConfigValue<Integer> restart;
    private ConfigValue<Integer> locked;
    private ConfigValue<Integer> min;
    private ConfigValue<Integer> max;
    private ConfigValue<Boolean> glow;
    private ConfigValue<Mode> mode;
    private ConfigValue<Integer> extra;

    @BeforeEach
    public void forgetEarlierChanges(){
        RemoteEditing.reset();
    }

    private void build(){
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        this.radius = builder.intValue("radius").range(1, 6).defaultValue(2).live();
        this.restart = builder.intValue("restart").defaultValue(10).gameRestart();
        this.locked = builder.intValue("locked").defaultValue(3).live().locked();
        builder.intValue("hidden").defaultValue(4).live().hidden();
        this.min = builder.intValue("min").defaultValue(1).live();
        this.max = builder.intValue("max").defaultValue(8).live();
        this.glow = builder.booleanValue("glow").defaultValue(false).live();
        this.mode = builder.enumValue("mode", Mode.class).defaultValue(Mode.FAST).live();
        this.extra = builder.intValue("extra").defaultValue(1).fallback(0).live().condition(Condition.value(this.glow));
        builder.check(values -> values.get(this.min) <= values.get(this.max), Message.literal("Min must not be above max"), this.min, this.max);
        builder.build();
        this.platform.sentSyncs.clear();
    }

    private static ConfigValue<Integer> buildExtraConfig(){
        ConfigBuilder builder = Papyrus.builder("testmod", "extra", ConfigSide.COMMON);
        ConfigValue<Integer> radius = builder.intValue("radius").defaultValue(7).live();
        builder.build();
        return radius;
    }

    private static List<String> texts(List<Message> lines){
        return lines.stream().map(Message::getText).toList();
    }

    private static List<String> keys(List<Message> lines){
        return lines.stream().map(Message::getTranslationKey).toList();
    }

    private static Message problem(String key, Executable command){
        Message reason = assertThrows(CommandProblem.class, command).getReason();
        assertEquals("papyrus.command." + key, reason.getTranslationKey(), reason.getText());
        return reason;
    }

    private void assertUnchanged(String before) throws IOException{
        assertEquals(before, this.readConfig(FILE));
        assertTrue(this.platform.sentSyncs.isEmpty());
        assertTrue(this.platform.notices.isEmpty());
    }

    // Get

    @Test
    public void getShowsTheValueAndDefault() throws Exception{
        this.writeConfig(FILE, "radius = 4\n");
        this.build();
        List<Message> lines = RemoteCommands.get("testmod", "radius");
        assertEquals(List.of("papyrus.command.get"), keys(lines));
        assertEquals(List.of("radius is 4 (default: 2)"), texts(lines));
    }

    @Test
    public void getAcceptsTheConfigInFrontOfAUniquePath() throws Exception{
        this.build();
        assertEquals(List.of("testmod-common/radius is 2 (default: 2)"), texts(RemoteCommands.get("testmod", "testmod-common/radius")));
    }

    @Test
    public void modsWithValuesAreListed(){
        this.build();
        ConfigBuilder client = Papyrus.builder("clientmod", ConfigSide.CLIENT);
        client.intValue("value").defaultValue(1).live();
        client.build();
        Set<String> mods = RemoteCommands.getMods(false);
        assertTrue(mods.contains("testmod"));
        assertFalse(mods.contains("clientmod"));
        assertFalse(RemoteCommands.getValues("testmod").containsKey("hidden"));
        assertTrue(RemoteCommands.getValues("testmod").containsKey("locked"));
    }

    // Set and reset

    @Test
    public void setChangesTheValueAndTellsTheEditors() throws Exception{
        this.build();
        List<Message> lines = RemoteCommands.set("testmod", "radius", false, "5", CONSOLE);
        assertEquals(List.of("papyrus.command.set"), keys(lines));
        assertEquals(List.of("Set radius to 5"), texts(lines));
        assertEquals(5, this.radius.get());
        assertEquals(5L, this.readToml(FILE).get("radius").asLong());
        assertEquals(List.of("testmod-common"), this.platform.sentSyncs);
        assertEquals(1, this.platform.notices.size());
        assertEquals("Server changed radius of Test Mod from 2 to 5", this.platform.notices.get(0).getText());
        // The console has no player to leave out
        assertEquals(Arrays.asList((Object)null), this.platform.noticeExceptions);
    }

    @Test
    public void setReadsBooleansAndEnums() throws Exception{
        this.build();
        RemoteCommands.set("testmod", "glow", false, "true", CONSOLE);
        assertTrue(this.glow.get());
        assertEquals(List.of("Set mode to slow"), texts(RemoteCommands.set("testmod", "mode", false, "SLOW", CONSOLE)));
        assertEquals(Mode.SLOW, this.mode.get());
    }

    @Test
    public void resetGoesBackToTheDefault() throws Exception{
        this.writeConfig(FILE, "radius = 5\n");
        this.build();
        assertEquals(List.of("Set radius to 2"), texts(RemoteCommands.reset("testmod", "radius", false, CONSOLE)));
        assertEquals(2, this.radius.get());
        assertEquals(2L, this.readToml(FILE).get("radius").asLong());
    }

    @Test
    public void resetGoesBackToTheModpacksDefault() throws Exception{
        this.writeFile(this.gameDirectory.resolve("defaultconfigs").resolve(FILE), "radius = 3\n");
        this.writeConfig(FILE, "radius = 5\n");
        this.build();
        RemoteCommands.reset("testmod", "radius", false, CONSOLE);
        assertEquals(3, this.radius.get());
    }

    // Problems

    @Test
    public void unknownModsAreReported(){
        this.build();
        Message reason = problem("no_server_values", () -> RemoteCommands.get("nomod", "radius"));
        assertEquals("There is no mod 'nomod' with values on the server", reason.getText());
        problem("no_server_values", () -> RemoteCommands.set("nomod", "radius", false, "5", CONSOLE));
        problem("no_server_values", () -> RemoteCommands.reset("nomod", "radius", false, CONSOLE));
        problem("no_server_values", () -> RemoteCommands.file("nomod"));
    }

    @Test
    public void unknownAndHiddenPathsAreReported(){
        this.build();
        Message reason = problem("unknown_value", () -> RemoteCommands.get("testmod", "nope"));
        assertEquals("Test Mod has no value 'nope' on the server", reason.getText());
        problem("unknown_value", () -> RemoteCommands.set("testmod", "hidden", false, "5", CONSOLE));
        problem("unknown_value", () -> RemoteCommands.reset("testmod", "testmod-common/hidden", false, CONSOLE));
    }

    @Test
    public void pathsInTwoConfigsNeedTheConfig() throws Exception{
        this.build();
        ConfigValue<Integer> extraRadius = buildExtraConfig();
        Set<String> names = RemoteCommands.getValues("testmod").keySet();
        assertTrue(names.contains("testmod-common/radius"));
        assertTrue(names.contains("testmod-extra-common/radius"));
        assertFalse(names.contains("radius"));
        assertTrue(names.contains("glow"));

        Message reason = problem("ambiguous", () -> RemoteCommands.get("testmod", "radius"));
        assertEquals("Several configs have 'radius', use one of: \"testmod-common/radius\", \"testmod-extra-common/radius\"", reason.getText());
        problem("ambiguous", () -> RemoteCommands.set("testmod", "radius", false, "5", CONSOLE));

        RemoteCommands.set("testmod", "testmod-extra-common/radius", false, "5", CONSOLE);
        assertEquals(5, extraRadius.get());
        assertEquals(2, this.radius.get());
    }

    @Test
    public void textThatIsntAValueIsRefused() throws Exception{
        this.build();
        String before = this.readConfig(FILE);
        for(String name : List.of("radius", "mode")){
            Message reason = problem("invalid", () -> RemoteCommands.set("testmod", name, false, "abc", CONSOLE));
            assertEquals(name, reason.getArguments()[0]);
            assertTrue(reason.getText().startsWith("Can't change " + name + ": "), reason.getText());
        }
        assertEquals(2, this.radius.get());
        assertEquals(Mode.FAST, this.mode.get());
        this.assertUnchanged(before);
    }

    @Test
    public void valuesOutOfRangeAreRefused() throws Exception{
        this.build();
        String before = this.readConfig(FILE);
        problem("invalid", () -> RemoteCommands.set("testmod", "radius", false, "9", CONSOLE));
        assertEquals(2, this.radius.get());
        this.assertUnchanged(before);
    }

    @Test
    public void checksOverSeveralValuesAreRun() throws Exception{
        this.build();
        String before = this.readConfig(FILE);
        Message reason = problem("invalid", () -> RemoteCommands.set("testmod", "min", false, "9", CONSOLE));
        assertEquals("Can't change min: Min must not be above max", reason.getText());
        assertEquals(1, this.min.get());
        assertEquals(8, this.max.get());
        this.assertUnchanged(before);
    }

    @Test
    public void lockedValuesCantBeChanged() throws Exception{
        this.writeConfig(FILE, "locked = 5\n");
        this.build();
        String before = this.readConfig(FILE);
        Message reason = problem("invalid", () -> RemoteCommands.set("testmod", "locked", false, "7", CONSOLE));
        assertEquals("Can't change locked: Can only be changed in the config file", reason.getText());
        problem("invalid", () -> RemoteCommands.reset("testmod", "locked", false, CONSOLE));
        assertEquals(5, this.locked.get());
        this.assertUnchanged(before);
        // Reading it is fine
        assertEquals(List.of("locked is 5 (default: 3)"), texts(RemoteCommands.get("testmod", "locked")));
    }

    @Test
    public void settingTheSameValueSaysSo() throws Exception{
        this.build();
        String before = this.readConfig(FILE);
        List<Message> lines = RemoteCommands.set("testmod", "radius", false, "2", CONSOLE);
        assertEquals(List.of("papyrus.command.same"), keys(lines));
        assertEquals(List.of("radius is already set to 2"), texts(lines));
        this.assertUnchanged(before);
    }

    @Test
    public void unwritableFilesAreReportedAndKeepTheValue() throws Exception{
        this.build();
        // Saving starts with this temporary file, which can't be written with a folder in its place
        Path file = this.configFile(FILE + ".tmp");
        this.writeFile(file.resolve("blocker.txt"), "blocker");
        String before = this.readConfig(FILE);

        problem("not_saved", () -> RemoteCommands.set("testmod", "radius", false, "5", CONSOLE));
        assertEquals(before, this.readConfig(FILE));
        assertEquals(2, this.radius.get());
        assertTrue(this.platform.notices.isEmpty());
        assertTrue(this.platform.sentSyncs.isEmpty());
    }

    // Notes on why the stored value isn't the one in use

    @Test
    public void valuesWaitingForARestartSaySo() throws Exception{
        this.build();
        List<Message> set = RemoteCommands.set("testmod", "restart", false, "20", CONSOLE);
        assertEquals(List.of("papyrus.command.set", "papyrus.command.pending"), keys(set));
        assertEquals(List.of("Set restart to 20", "It becomes 20 after a server restart"), texts(set));
        assertEquals(10, this.restart.get());

        List<Message> get = RemoteCommands.get("testmod", "restart");
        assertEquals(List.of("restart is 10 (default: 10)", "It becomes 20 after a server restart"), texts(get));
        assertEquals(List.of("papyrus.command.same", "papyrus.command.pending"), keys(RemoteCommands.set("testmod", "restart", false, "20", CONSOLE)));
    }

    @Test
    public void inactiveValuesSaySo() throws Exception{
        this.build();
        assertEquals(List.of("papyrus.command.get", "papyrus.command.inactive"), keys(RemoteCommands.get("testmod", "extra")));
        assertEquals(List.of("papyrus.command.set", "papyrus.command.inactive"), keys(RemoteCommands.set("testmod", "extra", false, "5", CONSOLE)));
        assertEquals(0, this.extra.get());

        RemoteCommands.set("testmod", "glow", false, "true", CONSOLE);
        assertEquals(List.of("papyrus.command.get"), keys(RemoteCommands.get("testmod", "extra")));
        assertEquals(5, this.extra.get());
    }

    // File

    @Test
    public void fileNamesTheModsFilesBelowTheGameFolder() throws Exception{
        this.build();
        assertEquals(List.of("config/testmod-common.toml"), texts(RemoteCommands.file("testmod")));
        buildExtraConfig();
        assertEquals(List.of("config/testmod-common.toml", "config/testmod-extra-common.toml"), texts(RemoteCommands.file("testmod")));
    }

    @Test
    public void fileNamesTheWorldsFileForPerWorldValues() throws Exception{
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        ConfigValue<Integer> height = builder.intValue("height").defaultValue(2).live().perWorld();
        builder.build();
        Path world = this.gameDirectory.resolve("world");
        this.writeFile(world.resolve("serverconfig").resolve(FILE), "height = 6\n");
        ConfigManager.onServerStarting(world);
        try{
            assertEquals(6, height.get());
            assertEquals(List.of("config/testmod-common.toml", "world/serverconfig/testmod-common.toml"), texts(RemoteCommands.file("testmod")));
            List<Message> lines = RemoteCommands.get("testmod", "height");
            assertEquals(List.of("papyrus.command.get", "papyrus.command.get_world"), keys(lines));
            assertEquals("This world has its own value, worlds without one use 2", lines.get(1).getText());
        }finally{
            ConfigManager.onServerStopped();
        }
    }

    // World

    @Test
    public void worldValuesAreSetAndResetForTheOpenWorld() throws Exception{
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        ConfigValue<Integer> height = builder.intValue("height").defaultValue(2).live().perWorld();
        ConfigValue<Integer> width = builder.intValue("width").defaultValue(2).live();
        builder.build();
        problem("invalid", () -> RemoteCommands.set("testmod", "height", true, "6", CONSOLE));
        Path world = this.gameDirectory.resolve("world"), worldFile = world.resolve("serverconfig").resolve(FILE);
        ConfigManager.onServerStarting(world);
        try{
            assertEquals(List.of("Set height to 6 in this world"), texts(RemoteCommands.set("testmod", "height", true, "6", CONSOLE)));
            assertEquals(6, height.get());
            assertTrue(Files.readString(worldFile).contains("height = 6"));
            assertTrue(this.readConfig(FILE).contains("height = 2"));
            assertEquals(List.of("height is already set to 6 in this world"), texts(RemoteCommands.set("testmod", "height", true, "6", CONSOLE)));
            // The default for all worlds changes, this world keeps its own value
            assertEquals(List.of("papyrus.command.set", "papyrus.command.world"), keys(RemoteCommands.set("testmod", "height", false, "4", CONSOLE)));
            assertEquals(6, height.get());
            assertEquals(List.of("This world now uses the default for all worlds for height, 4"), texts(RemoteCommands.reset("testmod", "height", true, CONSOLE)));
            assertEquals(4, height.get());
            assertEquals(List.of("papyrus.command.world_same_default"), keys(RemoteCommands.reset("testmod", "height", true, CONSOLE)));
            problem("invalid", () -> RemoteCommands.set("testmod", "width", true, "6", CONSOLE));
            assertEquals(2, width.get());
        }finally{
            ConfigManager.onServerStopped();
        }
    }

    // Suggestions

    @Test
    public void suggestionsListBooleansAndEnums(){
        this.build();
        assertEquals(List.of("true", "false"), RemoteCommands.getSuggestions("testmod", "glow", false));
        assertEquals(List.of("fast", "slow"), RemoteCommands.getSuggestions("testmod", "mode", false));
    }

    @Test
    public void otherValuesSuggestWhatIsStored(){
        this.build();
        assertEquals(List.of("2"), RemoteCommands.getSuggestions("testmod", "radius", false));
    }

    @Test
    public void thereAreNoSuggestionsForWhatCantBeSet(){
        this.build();
        assertEquals(List.of(), RemoteCommands.getSuggestions("testmod", "locked", false));
        assertEquals(List.of(), RemoteCommands.getSuggestions("testmod", "hidden", false));
        assertEquals(List.of(), RemoteCommands.getSuggestions("nomod", "radius", false));
    }

    @Test
    public void filesWithMistakesArentReplaced() throws Exception{
        this.build();
        String broken = "radius = = 4\n";
        this.writeConfig(FILE, broken);
        problem("unreadable", () -> RemoteCommands.set("testmod", "radius", false, "5", CONSOLE));
        assertEquals(broken, this.readConfig(FILE));
        this.writeConfig(FILE, "radius = 4\n");
        assertEquals(List.of("radius is 4 (default: 2)"), texts(RemoteCommands.get("testmod", "radius")));
    }
}
