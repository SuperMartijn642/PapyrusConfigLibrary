package com.supermartijn642.papyrus.core;

import com.supermartijn642.papyrus.api.ConfigSide;
import com.supermartijn642.papyrus.api.ConfigValue;
import com.supermartijn642.papyrus.api.Papyrus;
import com.supermartijn642.papyrus.api.builder.ConfigBuilder;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class PapyrusCoreTest extends CoreTestBase {

    @Test
    public void displayNamesSplitKeysIntoWords(){
        assertEquals("Max loaded chunks per player", PapyrusCore.displayName("maxLoadedChunksPerPlayer"));
        assertEquals("Enable GUI", PapyrusCore.displayName("enableGUI"));
        assertEquals("HTTP server port", PapyrusCore.displayName("HTTPServerPort"));
        assertEquals("Level 2 name", PapyrusCore.displayName("level2Name"));
        assertEquals("Snake case key", PapyrusCore.displayName("snake_case_key"));
        assertEquals("Radius", PapyrusCore.displayName("radius"));
    }

    @Test
    public void valuesGetTranslationKeysAndNamesFromTheirPath(){
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        builder.push("blocks");
        ConfigValue<Boolean> glow = builder.booleanValue("glowInTheDark").defaultValue(true);
        builder.pop();
        builder.build();
        assertEquals("config.testmod.blocks.glowInTheDark", PapyrusCore.translationKey(glow));
        assertEquals("Glow in the dark", PapyrusCore.displayName(glow));
    }

    @Test
    public void modNamesComeFromThePlatform(){
        assertEquals("Test Mod", PapyrusCore.modName("testmod"));
        assertFalse(PapyrusCore.isModLoaded("othermod"));
        this.platform.loadedMods.add("othermod");
        assertTrue(PapyrusCore.isModLoaded("othermod"));
    }

    @Test
    public void ownConfigHasItsSettings(){
        Papyrus.register(PapyrusConfig.class);
        assertTrue(PapyrusConfig.CLIENT_WATCH_FILES.get());
        assertTrue(PapyrusConfig.REMOTE_EDITING_ENABLED.get());
        assertEquals(2, PapyrusConfig.REMOTE_EDITING_OP_LEVEL.get());
        assertEquals("remoteEditing.opLevel", PapyrusConfig.REMOTE_EDITING_OP_LEVEL.getPath());
        assertEquals(ConfigSide.SERVER, PapyrusConfig.SERVER_WATCH_FILES.getSide());
        assertEquals(ConfigSide.CLIENT, PapyrusConfig.CLIENT_WATCH_FILES.getSide());
        // Files aren't checked: the game's mod loading may have built this config earlier, in another folder
    }
}
