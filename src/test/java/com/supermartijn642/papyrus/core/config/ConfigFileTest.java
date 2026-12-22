package com.supermartijn642.papyrus.core.config;

import com.supermartijn642.papyrus.api.ConfigSide;
import com.supermartijn642.papyrus.api.ConfigValue;
import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.Papyrus;
import com.supermartijn642.papyrus.api.ValueLayer;
import com.supermartijn642.papyrus.api.builder.ConfigBuilder;
import com.supermartijn642.papyrus.api.element.ConfigTable;
import com.supermartijn642.papyrus.api.type.ValueTypes;
import com.supermartijn642.papyrus.core.CoreTestBase;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

public class ConfigFileTest extends CoreTestBase {

    private static final String FILE = "testmod-common.toml";

    private ConfigValue<Integer> radius;
    private ConfigValue<Boolean> glow;

    private void build(){
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        this.radius = builder.intValue("radius").comment("The radius.").range(1, 6).defaultValue(2).live();
        builder.push("blocks").comment("About blocks.");
        this.glow = builder.booleanValue("glow").defaultValue(false).live();
        builder.pop();
        builder.build();
    }

    private ConfigFile file(){
        return ConfigManager.getConfig("testmod-common").getFile();
    }

    @Test
    public void writesDefaultsWithCommentsAndHeader() throws Exception{
        this.build();
        String text = this.readConfig(FILE);
        assertTrue(text.contains("Config of Test Mod (testmod)."), text);
        assertTrue(text.contains("The radius."), text);
        assertTrue(text.contains("About blocks."), text);
        assertTrue(text.contains("Default: 2"), text);
        ConfigTable table = this.readToml(FILE);
        assertEquals(2, table.get("radius").asLong());
        assertFalse(table.get(new String[]{"blocks", "glow"}).asBoolean());
        assertTrue(Files.exists(this.platform.getConfigDirectory().resolve("papyrus/defaults/testmod-common.toml")));
    }

    @Test
    public void readsValuesFromTheFile() throws Exception{
        this.writeConfig(FILE, "radius = 4\n[blocks]\nglow = true\n");
        this.build();
        assertEquals(4, this.radius.get());
        assertTrue(this.glow.get());
        assertEquals(ValueLayer.CONFIG_FILE, this.radius.getSource());
    }

    @Test
    public void roundTripKeepsValues() throws Exception{
        this.writeConfig(FILE, "radius = 5\n");
        this.build();
        ConfigManager.reset();
        this.build();
        assertEquals(5, this.radius.get());
        assertEquals(5, this.readToml(FILE).get("radius").asLong());
    }

    @Test
    public void writesOnlyWhenTheTextChanged() throws Exception{
        this.build();
        Path path = this.configFile(FILE);
        FileTime old = FileTime.fromMillis(1000000000000L);
        Files.setLastModifiedTime(path, old);
        ConfigManager.reset();
        this.build();
        assertEquals(old, Files.getLastModifiedTime(path));
    }

    @Test
    public void wrongTypeUsesTheDefault() throws Exception{
        this.writeConfig(FILE, "radius = \"far\"\n");
        this.build();
        assertEquals(2, this.radius.get());
        assertEquals(2, this.readToml(FILE).get("radius").asLong());
    }

    @Test
    public void outOfRangeValueIsCorrected() throws Exception{
        this.writeConfig(FILE, "radius = 99\n");
        this.build();
        assertEquals(6, this.radius.get());
        assertEquals(6, this.readToml(FILE).get("radius").asLong());
    }

    @Test
    public void failedCheckUsesTheDefault() throws Exception{
        this.writeConfig(FILE, "radius = 3\n");
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        this.radius = builder.intValue("radius").range(1, 6).defaultValue(2).validate(value -> value % 2 == 0, Message.literal("Must be even"));
        builder.build();
        assertEquals(2, this.radius.get());
    }

    @Test
    public void brokenFileIsMovedAndRewritten() throws Exception{
        this.writeConfig(FILE, "radius = = =\n");
        this.build();
        assertEquals(2, this.radius.get());
        assertEquals(2, this.readToml(FILE).get("radius").asLong());
        boolean moved;
        try(Stream<Path> files = Files.list(this.platform.getConfigDirectory())){
            moved = files.anyMatch(path -> path.getFileName().toString().contains(".broken-"));
        }
        assertTrue(moved);
    }

    @Test
    public void unknownKeysAreDropped() throws Exception{
        this.writeConfig(FILE, "radius = 3\nremoved = 1\n");
        this.build();
        assertNull(this.readToml(FILE).get("removed"));
        assertEquals(3, this.radius.get());
    }

    @Test
    public void migratesOldKeys() throws Exception{
        this.writeConfig(FILE, "oldRadius = 4\n[blocks]\nshine = true\n");
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        this.radius = builder.intValue("radius").range(1, 6).defaultValue(2).migrateFrom("oldRadius");
        builder.push("blocks");
        this.glow = builder.booleanValue("glow").defaultValue(false).migrateFrom("shine");
        builder.pop();
        builder.build();
        assertEquals(4, this.radius.get());
        assertTrue(this.glow.get());
        ConfigTable table = this.readToml(FILE);
        assertEquals(4, table.get("radius").asLong());
        assertNull(table.get("oldRadius"));
    }

    @Test
    public void migratesOldTypes() throws Exception{
        this.writeConfig(FILE, "radius = true\n");
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        this.radius = builder.intValue("radius").range(1, 6).defaultValue(2).migrateFrom(ValueTypes.booleanType(), big -> big ? 5 : 1);
        builder.build();
        assertEquals(5, this.radius.get());
        assertEquals(5, this.readToml(FILE).get("radius").asLong());
    }

    @Test
    public void packDefaultsReplaceTheCodeDefault() throws Exception{
        this.writeFile(this.gameDirectory.resolve("defaultconfigs").resolve(FILE), "radius = 4\n");
        this.build();
        assertEquals(4, this.radius.get());
        assertEquals(4, this.radius.getDefault());
        assertEquals(ValueLayer.PACK_DEFAULT, this.radius.getSource());
        assertEquals(4, this.readToml(FILE).get("radius").asLong());
    }

    @Test
    public void valuesAtTheOldDefaultFollowTheNewDefault() throws Exception{
        // Written by an older version with defaults radius = 3 and glow = true
        this.writeConfig(FILE, "radius = 3\n[blocks]\nglow = false\n");
        this.writeConfig("papyrus/defaults/testmod-common.toml", "radius = 3\n[blocks]\nglow = true\n");
        this.build();
        assertEquals(2, this.radius.get());
        assertEquals(ValueLayer.CODE_DEFAULT, this.radius.getSource());
        // Changed by the player, though it now equals the new default
        assertFalse(this.glow.get());
        assertEquals(2, this.readToml(FILE).get("radius").asLong());
        assertEquals(2, this.readToml("papyrus/defaults/testmod-common.toml").get("radius").asLong());
    }

    @Test
    public void changedValuesStayWhenTheDefaultChanges() throws Exception{
        this.writeConfig(FILE, "radius = 5\n");
        this.writeConfig("papyrus/defaults/testmod-common.toml", "radius = 3\n");
        this.build();
        assertEquals(5, this.radius.get());
    }

    @Test
    public void failedCrossCheckResetsTheValues() throws Exception{
        this.writeConfig(FILE, "min = 8\nmax = 3\n");
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        ConfigValue<Integer> min = builder.intValue("min").defaultValue(1);
        ConfigValue<Integer> max = builder.intValue("max").defaultValue(10);
        builder.check(values -> values.get(min) <= values.get(max), Message.literal("The minimum must not be above the maximum"), min, max);
        builder.build();
        assertEquals(1, min.get());
        assertEquals(10, max.get());
    }

    @Test
    public void passingCrossCheckKeepsTheValues() throws Exception{
        this.writeConfig(FILE, "min = 3\nmax = 8\n");
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        ConfigValue<Integer> min = builder.intValue("min").defaultValue(1);
        ConfigValue<Integer> max = builder.intValue("max").defaultValue(10);
        builder.check(values -> values.get(min) <= values.get(max), Message.literal("The minimum must not be above the maximum"), min, max);
        builder.build();
        assertEquals(3, min.get());
        assertEquals(8, max.get());
    }

    @Test
    public void worldFilesOverridePerWorldValues() throws Exception{
        this.writeConfig(FILE, "radius = 3\n[blocks]\nglow = true\n");
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        this.radius = builder.intValue("radius").range(1, 6).defaultValue(2).perWorld();
        builder.push("blocks");
        this.glow = builder.booleanValue("glow").defaultValue(false);
        builder.pop();
        builder.build();
        assertTrue(this.readConfig(FILE).contains("serverconfig/" + FILE));

        Path world = this.gameDirectory.resolve("saves").resolve("world");
        String worldText = "radius = 5\n[blocks]\nglow = false\n";
        this.writeFile(world.resolve("serverconfig").resolve(FILE), worldText);
        ConfigManager.onServerStarting(world);
        assertEquals(5, this.radius.get());
        assertEquals(ValueLayer.WORLD_FILE, this.radius.getSource());
        // Not per world, so the world can't change it
        assertTrue(this.glow.get());
        // World files are only read
        assertEquals(worldText, Files.readString(world.resolve("serverconfig").resolve(FILE)));

        ConfigManager.onServerStopped();
        assertEquals(3, this.radius.get());
    }

    @Test
    public void worldFilesLoadWhenTheWorldOpens() throws Exception{
        this.writeConfig(FILE, "radius = 3\n");
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        this.radius = builder.intValue("radius").range(1, 6).defaultValue(2).perWorld();
        builder.build();

        Path world = this.gameDirectory.resolve("saves").resolve("world");
        this.writeFile(world.resolve("serverconfig").resolve(FILE), "radius = 5\n");
        ConfigManager.onWorldOpening(world);
        assertEquals(5, this.radius.get());
        assertEquals(ValueLayer.WORLD_FILE, this.radius.getSource());

        // The server of the same folder keeps what was read
        this.writeFile(world.resolve("serverconfig").resolve(FILE), "radius = 4\n");
        ConfigManager.onServerStarting(world.resolve("."));
        assertEquals(5, this.radius.get());
        // Its folder closing while it runs changes nothing, it stopping does
        ConfigManager.onWorldClosed(world);
        assertEquals(5, this.radius.get());
        ConfigManager.onServerStopped();
        assertEquals(3, this.radius.get());
    }

    @Test
    public void worldValuesGoWhenOpeningIsCancelled() throws Exception{
        this.writeConfig(FILE, "radius = 3\n");
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        this.radius = builder.intValue("radius").range(1, 6).defaultValue(2).perWorld();
        builder.build();

        Path world = this.gameDirectory.resolve("saves").resolve("world");
        Path other = this.gameDirectory.resolve("saves").resolve("other");
        this.writeFile(world.resolve("serverconfig").resolve(FILE), "radius = 5\n");
        this.writeFile(other.resolve("serverconfig").resolve(FILE), "radius = 6\n");
        ConfigManager.onWorldOpening(world);
        assertEquals(5, this.radius.get());
        // Another folder closing is ignored
        ConfigManager.onWorldClosed(other);
        assertEquals(5, this.radius.get());
        ConfigManager.onWorldClosed(world);
        assertEquals(3, this.radius.get());

        // Opening another world replaces the first one's values
        ConfigManager.onWorldOpening(world);
        ConfigManager.onWorldOpening(other);
        assertEquals(6, this.radius.get());
        ConfigManager.onServerStarting(other);
        assertEquals(6, this.radius.get());
        ConfigManager.onServerStopped();
        assertEquals(3, this.radius.get());
    }

    @Test
    public void clientValuesArentLoadedOnServers() throws Exception{
        this.platform.physicalClient = false;
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.CLIENT);
        ConfigValue<Integer> particles = builder.intValue("particles").defaultValue(3);
        builder.build();
        assertEquals(3, particles.get());
        assertFalse(Files.exists(this.configFile("testmod-client.toml")));
    }

    @Test
    public void reloadingTheFileAppliesChanges() throws Exception{
        this.build();
        this.writeConfig(FILE, "radius = 4\n");
        ConfigManager.reloadFile(this.file());
        assertEquals(4, this.radius.get());
        List<ConfigImpl> configs = ConfigManager.getConfigs();
        assertEquals(1, configs.size());
    }

    private static boolean hasBrokenFile(Path folder) throws Exception{
        try(Stream<Path> files = Files.list(folder)){
            return files.anyMatch(path -> path.getFileName().toString().contains(".broken-"));
        }
    }

    @Test
    public void crossChecksIgnoreServerValues() throws Exception{
        this.writeConfig(FILE, "min = 3\nmax = 5\n");
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        ConfigValue<Integer> min = builder.intValue("min").defaultValue(1).live();
        ConfigValue<Integer> max = builder.intValue("max").defaultValue(10).live();
        builder.check(values -> values.get(min) <= values.get(max), Message.literal("The minimum must not be above the maximum"), min, max);
        builder.build();
        // The server this client is connected to uses a minimum above the local maximum
        ((ValueImpl<Integer,?>)min).setLayer(ValueLayer.SERVER, 10);

        this.writeConfig(FILE, "min = 3\nmax = 4\n");
        ConfigManager.reloadFile(this.file());
        ConfigTable table = this.readToml(FILE);
        assertEquals(3, table.get("min").asLong());
        assertEquals(4, table.get("max").asLong());
        assertEquals(3, ((ValueImpl<Integer,?>)min).getLayer(ValueLayer.CONFIG_FILE));
        assertEquals(4, ((ValueImpl<Integer,?>)max).getLayer(ValueLayer.CONFIG_FILE));
    }

    @Test
    public void crossChecksStillFailForTheFilesOwnValues() throws Exception{
        this.writeConfig(FILE, "min = 3\nmax = 5\n");
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        ConfigValue<Integer> min = builder.intValue("min").defaultValue(1).live();
        ConfigValue<Integer> max = builder.intValue("max").defaultValue(10).live();
        builder.check(values -> values.get(min) <= values.get(max), Message.literal("The minimum must not be above the maximum"), min, max);
        builder.build();
        this.writeConfig(FILE, "min = 8\nmax = 4\n");
        ConfigManager.reloadFile(this.file());
        assertEquals(1, min.get());
        assertEquals(10, max.get());
        assertEquals(1, this.readToml(FILE).get("min").asLong());
    }

    @Test
    public void unreadableFileKeepsTheRecordOfDefaults() throws Exception{
        // A directory where the file should be can't be read
        Files.createDirectories(this.configFile(FILE));
        this.writeConfig("papyrus/defaults/testmod-common.toml", "radius = 3\n");
        this.build();
        assertEquals(2, this.radius.get());
        assertTrue(Files.isDirectory(this.configFile(FILE)));
        assertEquals(3, this.readToml("papyrus/defaults/testmod-common.toml").get("radius").asLong());
    }

    @Test
    public void unreadableFileKeepsTheCurrentValuesOnReload() throws Exception{
        this.writeConfig(FILE, "radius = 4\n");
        this.build();
        assertEquals(4, this.radius.get());
        Files.delete(this.configFile(FILE));
        Files.createDirectories(this.configFile(FILE));
        ConfigManager.reloadFile(this.file());
        assertEquals(4, this.radius.get());
        assertEquals(4, ((ValueImpl<Integer,?>)this.radius).getLayer(ValueLayer.CONFIG_FILE));
        assertTrue(Files.isDirectory(this.configFile(FILE)));
    }

    @Test
    public void brokenFileOnReloadKeepsTheValuesAndTheFile() throws Exception{
        this.build();
        this.writeConfig(FILE, "radius = 4\n");
        ConfigManager.reloadFile(this.file());
        assertEquals(4, this.radius.get());

        // A typo saved in an editor
        String broken = "radius = = =\n";
        this.writeConfig(FILE, broken);
        ConfigManager.reloadFile(this.file());
        assertEquals(4, this.radius.get());
        assertEquals(ValueLayer.CONFIG_FILE, this.radius.getSource());
        assertEquals(broken, this.readConfig(FILE));
        assertFalse(hasBrokenFile(this.platform.getConfigDirectory()));

        // A file an editor emptied for a moment
        this.writeConfig(FILE, "  \n\n");
        ConfigManager.reloadFile(this.file());
        assertEquals(4, this.radius.get());
        assertEquals("  \n\n", this.readConfig(FILE));
        assertFalse(hasBrokenFile(this.platform.getConfigDirectory()));

        // Fixed
        this.writeConfig(FILE, "radius = 5\n");
        ConfigManager.reloadFile(this.file());
        assertEquals(5, this.radius.get());
    }

    @Test
    public void ignoringAWorldValueRunsTheChecksAgain() throws Exception{
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        ConfigValue<Integer> low = builder.intValue("low").defaultValue(1).perWorld().live();
        ConfigValue<Integer> middle = builder.intValue("middle").defaultValue(5).perWorld().live();
        ConfigValue<Integer> high = builder.intValue("high").defaultValue(6).perWorld().live();
        builder.check(values -> values.get(low) <= values.get(middle), Message.literal("Low must not be above middle"), low, middle);
        builder.check(values -> values.get(middle) <= values.get(high), Message.literal("Middle must not be above high"), middle, high);
        builder.build();

        // Low only goes together with the world's middle, which is too high
        Path world = this.gameDirectory.resolve("saves").resolve("world");
        this.writeFile(world.resolve("serverconfig").resolve(FILE), "low = 8\nmiddle = 9\n");
        ConfigManager.onServerStarting(world);
        try{
            assertEquals(5, middle.get());
            assertEquals(1, low.get());
        }finally{
            ConfigManager.onServerStopped();
        }
    }

    @Test
    public void brokenWorldFileStaysWhereItIs() throws Exception{
        this.writeConfig(FILE, "radius = 3\n");
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        this.radius = builder.intValue("radius").range(1, 6).defaultValue(2).perWorld().live();
        builder.build();

        Path world = this.gameDirectory.resolve("saves").resolve("world");
        Path worldFile = world.resolve("serverconfig").resolve(FILE);
        this.writeFile(worldFile, "radius = 5\n");
        ConfigManager.onServerStarting(world);
        assertEquals(5, this.radius.get());

        // A typo while the server runs
        String broken = "radius = = =\n";
        this.writeFile(worldFile, broken);
        this.file().reloadWorld();
        assertNull(((ValueImpl<Integer,?>)this.radius).getLayer(ValueLayer.WORLD_FILE));
        assertEquals(broken, Files.readString(worldFile));
        assertFalse(hasBrokenFile(worldFile.getParent()));

        // Also when the world's file is broken from the start
        ConfigManager.onServerStopped();
        ConfigManager.onServerStarting(world);
        assertEquals(3, this.radius.get());
        assertEquals(broken, Files.readString(worldFile));
        assertFalse(hasBrokenFile(worldFile.getParent()));
    }
}
