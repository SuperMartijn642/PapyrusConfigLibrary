package com.supermartijn642.papyrus.core.screen;

import com.supermartijn642.papyrus.core.screen.page.ConfigScreenPage;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ScreenWarmUpTest {

    private static final String PACKAGE = "com/supermartijn642/papyrus/core/screen/";

    private static boolean initialized;

    private static class Start {

        // Longs and doubles take two places in a class file's list of constants
        static double use(long number){
            return number == 1234567890123L ? 12.345 : Used.VALUE.length();
        }
    }

    private static class Used {

        static final String VALUE = String.valueOf(1);

        static{
            initialized = true;
        }
    }

    @Test
    public void usedClassesAreLoadedButNotInitialized(){
        String test = PACKAGE + "ScreenWarmUpTest";
        Set<String> loaded = ScreenWarmUp.load(List.of(Start.class));
        assertTrue(loaded.containsAll(Set.of(test, test + "$Start", test + "$Used")), loaded.toString());
        assertFalse(initialized);
        assertEquals(12.345, Start.use(1234567890123L));
    }

    @Test
    public void reachesTheClassesOfTheConfigScreen(){
        Set<String> loaded = ScreenWarmUp.load(List.of(ConfigScreenPage.class));
        for(String name : List.of("page/ValueRow", "widget/Theme", "widget/Toggle", "root/ScreenRoot", "model/EditSession", "editor/NumberEditor", "editor/ColourEditor"))
            assertTrue(loaded.contains(PACKAGE + name), name + " is missing in " + loaded);
    }
}
