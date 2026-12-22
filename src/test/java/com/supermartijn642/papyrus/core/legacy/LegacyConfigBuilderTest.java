package com.supermartijn642.papyrus.core.legacy;

import com.supermartijn642.papyrus.api.ApplyTiming;
import com.supermartijn642.papyrus.api.ConfigSide;
import com.supermartijn642.papyrus.api.ConfigValue;
import com.supermartijn642.papyrus.core.CoreTestBase;
import com.supermartijn642.papyrus.core.config.ConfigImpl;
import com.supermartijn642.papyrus.core.config.ConfigManager;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;

import static org.junit.jupiter.api.Assertions.*;

public class LegacyConfigBuilderTest extends CoreTestBase {

    private static String pathFor(String name, boolean createSubDirectory, boolean json, ConfigSide... sides){
        LegacyConfigBuilderImpl builder = (LegacyConfigBuilderImpl)LegacySupport.builder("testmod", name, createSubDirectory, json);
        int i = 0;
        for(ConfigSide side : sides){
            builder.valueSide(side);
            builder.intValue("value" + i++).defaultValue(1);
        }
        return builder.getRelativePath();
    }

    @Test
    public void namesFilesLikeTheOldVersion(){
        assertEquals("testmod-common.toml", pathFor(null, false, false, ConfigSide.COMMON));
        assertEquals("testmod-client.toml", pathFor(null, false, false, ConfigSide.CLIENT, ConfigSide.CLIENT));
        assertEquals("testmod-server.toml", pathFor(null, false, false, ConfigSide.SERVER));
        assertEquals("testmod-common.toml", pathFor(null, false, false, ConfigSide.CLIENT, ConfigSide.SERVER));
        assertEquals("testmod/common.toml", pathFor(null, true, false, ConfigSide.COMMON));
        assertEquals("testmod-common.json", pathFor(null, false, true, ConfigSide.COMMON));
        assertEquals("testmod-settings.toml", pathFor("settings", false, false, ConfigSide.CLIENT));
        assertEquals("testmod-common.toml", pathFor("", false, false, ConfigSide.COMMON));
    }

    @Test
    public void storesEachSideInOneFile() throws Exception{
        this.writeConfig("testmod/common.toml", "shared = 3\nlook = 4\n");
        LegacyConfigBuilder builder = LegacySupport.builder("testmod", null, true, false);
        ConfigValue<Integer> shared = builder.intValue("shared").defaultValue(1);
        builder.valueSide(ConfigSide.CLIENT);
        ConfigValue<Integer> look = builder.intValue("look").defaultValue(1);
        builder.valueSide(ConfigSide.SERVER);
        ConfigValue<Integer> rules = builder.intValue("rules").defaultValue(1);
        builder.build();

        ConfigImpl common = ConfigManager.getConfig("testmod/common:common");
        ConfigImpl client = ConfigManager.getConfig("testmod/common:client");
        ConfigImpl server = ConfigManager.getConfig("testmod/common:server");
        assertNotNull(common);
        assertNotNull(client);
        assertNotNull(server);
        assertSame(common.getFile(), client.getFile());
        assertEquals(ConfigSide.CLIENT, look.getSide());
        assertEquals(ConfigSide.SERVER, rules.getSide());
        assertEquals(3, shared.get());
        assertEquals(4, look.get());
        assertEquals(1, this.readToml("testmod/common.toml").get("rules").asLong());
    }

    @Test
    public void categoriesCanBeEnteredAgain(){
        LegacyConfigBuilder builder = LegacySupport.builder("testmod", null, false, false);
        builder.push("blocks");
        ConfigValue<Integer> a = builder.intValue("a").defaultValue(1);
        builder.pop();
        builder.push("blocks");
        ConfigValue<Integer> b = builder.intValue("b").defaultValue(2);
        builder.pop();
        builder.build();
        assertEquals("blocks.a", a.getPath());
        assertEquals("blocks.b", b.getPath());
        assertEquals(2, this.readToml("testmod-common.toml").get(new String[]{"blocks", "b"}).asLong());
    }

    @Test
    public void readsJsonFiles() throws Exception{
        this.writeConfig("testmod-common.json", "{\"radius\": 4}");
        LegacyConfigBuilder builder = LegacySupport.builder("testmod", null, false, true);
        ConfigValue<Integer> radius = builder.intValue("radius").defaultValue(2);
        builder.build();
        assertEquals(4, radius.get());
        assertTrue(Files.exists(this.configFile("testmod-common.json")));
        assertFalse(Files.exists(this.configFile("testmod-common.toml")));
    }

    @Test
    public void rootCommentIsKeptInTheHeader() throws Exception{
        LegacyConfigBuilder builder = LegacySupport.builder("testmod", null, false, false);
        builder.fileComment("General settings for the test mod.");
        builder.intValue("radius").defaultValue(2);
        builder.build();
        String text = this.readConfig("testmod-common.toml");
        int header = text.indexOf("Edit it in game");
        int comment = text.indexOf("General settings for the test mod.");
        assertTrue(header >= 0, text);
        assertTrue(comment > header, text);
        // And it survives a reload
        ConfigManager.reloadFile(ConfigManager.getConfig("testmod-common:common").getFile());
        assertTrue(this.readConfig("testmod-common.toml").contains("General settings for the test mod."));
    }

    @Test
    public void filesWithTheSameStemAreRefused(){
        LegacyConfigBuilder toml = LegacySupport.builder("testmod", null, false, false);
        toml.intValue("radius").defaultValue(2);
        toml.build();

        LegacyConfigBuilder json = LegacySupport.builder("testmod", null, false, true);
        json.intValue("radius").defaultValue(2);
        assertThrows(IllegalStateException.class, json::build);
        assertFalse(Files.exists(this.configFile("testmod-common.json")));
        assertEquals(1, ConfigManager.getConfigs().size());
    }

    @Test
    public void filesWithTheSameStemAreRefusedIgnoringCase(){
        LegacyConfigBuilder first = LegacySupport.builder("testmod", "settings", false, false);
        first.intValue("radius").defaultValue(2);
        first.build();

        LegacyConfigBuilder second = LegacySupport.builder("testmod", "SETTINGS", false, true);
        second.intValue("radius").defaultValue(2);
        assertThrows(IllegalStateException.class, second::build);
    }

    @Test
    public void emptyBuildersWriteNothing(){
        LegacySupport.builder("testmod", null, false, false).build();
        assertFalse(Files.exists(this.configFile("testmod-common.toml")));
        assertTrue(ConfigManager.getConfigs().isEmpty());
    }

    @Test
    public void legacyValuesWaitForRejoin(){
        LegacyConfigBuilder builder = LegacySupport.builder("testmod", null, false, false);
        ConfigValue<Integer> radius = builder.intValue("radius").defaultValue(2);
        builder.build();
        assertEquals(ApplyTiming.REJOIN, radius.getTiming());
    }
}
