package com.supermartijn642.papyrus.core.screen.model;

import com.supermartijn642.papyrus.api.ConfigSide;
import com.supermartijn642.papyrus.api.Papyrus;
import com.supermartijn642.papyrus.api.builder.ConfigBuilder;
import com.supermartijn642.papyrus.core.CoreTestBase;
import com.supermartijn642.papyrus.core.screen.WorldState;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

public class MissingTranslationsTest extends CoreTestBase {

    private TranslationScreenPlatform screenPlatform;

    @BeforeEach
    public void setUp(){
        MissingTranslations.setEnabled(true);
        MissingTranslations.reset();
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        builder.intValue("radius").defaultValue(2).live().comment("The radius");
        builder.push("blocks").comment("About blocks");
        builder.intValue("speed").defaultValue(1).live();
        builder.pop();
        builder.build();
        this.screenPlatform = new TranslationScreenPlatform();
        this.screenPlatform.translations.put("config.testmod.radius", "Radius");
    }

    @AfterEach
    public void tearDown(){
        MissingTranslations.setEnabled(false);
        MissingTranslations.reset();
    }

    @Test
    public void logsEachMissingKeyOnce(){
        EditSession.create("testmod", WorldState.NONE, this.screenPlatform);
        Set<String> expected = Set.of("config.testmod.radius.tooltip", "config.testmod.blocks", "config.testmod.blocks.tooltip", "config.testmod.blocks.speed");
        assertEquals(expected, MissingTranslations.getLogged());
        // Values without a comment aren't asked for a tooltip
        assertFalse(this.screenPlatform.lookups.contains("config.testmod.blocks.speed.tooltip"));

        int lookups = this.screenPlatform.lookups.size();
        EditSession.create("testmod", WorldState.NONE, this.screenPlatform);
        assertEquals(expected, MissingTranslations.getLogged());
        assertTrue(this.screenPlatform.lookups.size() > lookups);
    }

    @Test
    public void silentWhenDisabled(){
        MissingTranslations.setEnabled(false);
        EditSession.create("testmod", WorldState.NONE, this.screenPlatform);
        assertTrue(MissingTranslations.getLogged().isEmpty());
        assertFalse(MissingTranslations.check(this.screenPlatform, "config.testmod.other", "Other"));
        assertTrue(MissingTranslations.getLogged().isEmpty());
        assertTrue(MissingTranslations.check(this.screenPlatform, "config.testmod.radius"));
    }
}
