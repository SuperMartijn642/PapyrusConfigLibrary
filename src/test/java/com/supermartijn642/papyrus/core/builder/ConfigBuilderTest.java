package com.supermartijn642.papyrus.core.builder;

import com.supermartijn642.papyrus.api.ApplyTiming;
import com.supermartijn642.papyrus.api.ConfigSide;
import com.supermartijn642.papyrus.api.ConfigValue;
import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.Papyrus;
import com.supermartijn642.papyrus.api.builder.ConfigBuilder;
import com.supermartijn642.papyrus.api.builder.IntValueBuilder;
import com.supermartijn642.papyrus.core.CoreTestBase;
import com.supermartijn642.papyrus.core.PapyrusCore;
import com.supermartijn642.papyrus.core.config.ConfigImpl;
import com.supermartijn642.papyrus.core.config.ConfigManager;
import com.supermartijn642.papyrus.core.config.ValueImpl;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;

import static org.junit.jupiter.api.Assertions.*;

public class ConfigBuilderTest extends CoreTestBase {

    @Test
    public void buildsAConfigAndWritesItsFile(){
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        ConfigValue<Integer> radius = builder.intValue("radius").range(1, 6).defaultValue(2);
        builder.push("blocks").comment("About blocks");
        ConfigValue<Boolean> glow = builder.booleanValue("glow").defaultValue(false).live();
        builder.pop();
        builder.build();

        assertEquals(2, radius.get());
        assertFalse(glow.get());
        assertEquals("blocks.glow", glow.getPath());
        assertEquals(ApplyTiming.REJOIN, radius.getTiming());
        assertEquals(ApplyTiming.LIVE, glow.getTiming());
        ConfigImpl config = ConfigManager.getConfig("testmod-common");
        assertNotNull(config);
        assertSame(radius, config.getValue("radius"));
        assertTrue(Files.exists(this.configFile("testmod-common.toml")));
        assertEquals(2, this.readToml("testmod-common.toml").get("radius").asLong());
    }

    @Test
    public void namedConfigsGetTheNameInTheirFile(){
        ConfigBuilder builder = Papyrus.builder("testmod", "worldgen", ConfigSide.SERVER);
        builder.intValue("size").defaultValue(3);
        builder.build();
        assertNotNull(ConfigManager.getConfig("testmod-worldgen-server"));
        assertTrue(Files.exists(this.configFile("testmod-worldgen-server.toml")));
    }

    @Test
    public void missingDefaultFails(){
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        builder.intValue("radius");
        assertThrows(IllegalStateException.class, builder::build);
    }

    @Test
    public void unpoppedCategoryFails(){
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        builder.push("blocks");
        builder.intValue("radius").defaultValue(1);
        assertThrows(IllegalStateException.class, builder::build);
    }

    @Test
    public void popWithoutPushFails(){
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        assertThrows(IllegalStateException.class, builder::pop);
    }

    @Test
    public void duplicateKeysFail(){
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        builder.intValue("radius").defaultValue(1);
        assertThrows(RuntimeException.class, () -> builder.intValue("radius"));
    }

    @Test
    public void invalidNamesFail(){
        assertThrows(IllegalArgumentException.class, () -> Papyrus.builder("test mod", ConfigSide.COMMON));
        assertThrows(IllegalArgumentException.class, () -> Papyrus.builder("testmod", "a.b", ConfigSide.COMMON));
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        assertThrows(RuntimeException.class, () -> builder.push("a.b"));
    }

    @Test
    public void secondConfigForTheSameFileFails(){
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.CLIENT);
        builder.booleanValue("a").defaultValue(true);
        builder.build();
        assertThrows(IllegalStateException.class, () -> Papyrus.builder("testmod", ConfigSide.CLIENT));
    }

    @Test
    public void settingsCantChangeAfterBuild(){
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        IntValueBuilder radius = builder.intValue("radius").defaultValue(1);
        builder.build();
        assertThrows(IllegalStateException.class, () -> radius.defaultValue(2));
        assertThrows(IllegalStateException.class, () -> builder.intValue("other"));
    }

    @Test
    public void outOfRangeDefaultIsCorrected(){
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        ConfigValue<Integer> radius = builder.intValue("radius").range(1, 6).defaultValue(10);
        builder.build();
        assertEquals(6, radius.get());
    }

    @Test
    public void invalidFallbackFails(){
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        builder.intValue("radius").range(1, 6).defaultValue(2).fallback(0);
        assertThrows(IllegalArgumentException.class, builder::build);
    }

    @Test
    public void defaultFailingTheValuesOwnCheckFails(){
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        builder.intValue("radius").validate(value -> value % 2 == 0, Message.literal("Must be even")).defaultValue(3);
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, builder::build);
        assertTrue(exception.getMessage().contains("radius"), exception.getMessage());
        assertTrue(exception.getMessage().contains("Must be even"), exception.getMessage());
        assertNull(ConfigManager.getConfig("testmod-common"));
    }

    @Test
    public void fallbackFailingTheValuesOwnCheckFails(){
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        builder.intValue("radius").validate(value -> value % 2 == 0, Message.literal("Must be even")).defaultValue(2).fallback(3);
        assertThrows(IllegalArgumentException.class, builder::build);
    }

    @Test
    public void defaultPassingTheValuesOwnCheckBuilds(){
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        ConfigValue<Integer> radius = builder.intValue("radius").validate(value -> value % 2 == 0, Message.literal("Must be even")).defaultValue(4);
        builder.build();
        assertEquals(4, radius.get());
    }

    @Test
    public void syncedValuesNeedAShortPath(){
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        builder.intValue("a".repeat(1025)).defaultValue(1);
        assertThrows(IllegalArgumentException.class, builder::build);
        assertNull(ConfigManager.getConfig("testmod-common"));

        // The limit counts UTF-8 bytes, not characters: 400 times 3 bytes
        ConfigBuilder wide = Papyrus.builder("testmod", ConfigSide.COMMON);
        wide.intValue(String.valueOf((char)0x20AC).repeat(400)).defaultValue(1);
        assertThrows(IllegalArgumentException.class, wide::build);

        // 1024 bytes are allowed
        ConfigBuilder exact = Papyrus.builder("testmod", ConfigSide.COMMON);
        exact.intValue("a".repeat(1024)).defaultValue(1);
        exact.build();
        assertNotNull(ConfigManager.getConfig("testmod-common"));
    }

    @Test
    public void valuesThatArentSyncedMayHaveALongPath(){
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        builder.intValue("a".repeat(1025)).defaultValue(1).dontSync();
        builder.build();
        assertNotNull(ConfigManager.getConfig("testmod-common"));
    }

    @Test
    public void valuesSentToTheServerNeedAShortPathAndId(){
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.CLIENT);
        builder.intValue("a".repeat(1025)).defaultValue(1).sentToServer();
        assertThrows(IllegalArgumentException.class, builder::build);

        ConfigBuilder longId = Papyrus.builder("testmod", "n".repeat(1100), ConfigSide.CLIENT);
        longId.intValue("a").defaultValue(1).sentToServer();
        assertThrows(IllegalArgumentException.class, longId::build);
    }

    @Test
    public void lateConfigCrashesInDevelopment(){
        this.platform.developmentEnvironment = true;
        PapyrusCore.closeRegistration();
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        builder.intValue("radius").defaultValue(2);
        IllegalStateException exception = assertThrows(IllegalStateException.class, builder::build);
        assertTrue(exception.getMessage().contains("testmod-common.toml"));
    }

    @Test
    public void lateConfigIsRefusedOutsideDevelopment(){
        PapyrusCore.closeRegistration();
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        ConfigValue<Integer> radius = builder.intValue("radius").defaultValue(2);
        builder.build();
        assertEquals(2, radius.get());
        assertNull(ConfigManager.getConfig("testmod-common"));
        assertFalse(Files.exists(this.configFile("testmod-common.toml")));
    }

    @Test
    public void categorySideNarrowsValues(){
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        ConfigValue<Integer> shared = builder.intValue("shared").defaultValue(1);
        builder.push("visuals").side(ConfigSide.CLIENT);
        ConfigValue<Integer> visual = builder.intValue("particles").defaultValue(1);
        builder.pop();
        builder.build();
        assertEquals(ConfigSide.COMMON, shared.getSide());
        assertEquals(ConfigSide.CLIENT, visual.getSide());
        assertFalse(((ValueImpl<?,?>)visual).isSynced());
        assertTrue(((ValueImpl<?,?>)shared).isSynced());
    }

    @Test
    public void dontSyncAndGameRestartValuesArentSynced(){
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        ConfigValue<Integer> local = builder.intValue("local").defaultValue(1).dontSync();
        ConfigValue<Integer> restart = builder.intValue("restart").defaultValue(1).gameRestart();
        builder.build();
        assertFalse(((ValueImpl<?,?>)local).isSynced());
        assertFalse(((ValueImpl<?,?>)restart).isSynced());
        assertFalse(ConfigManager.getConfig("testmod-common").isSynced());
    }
}
