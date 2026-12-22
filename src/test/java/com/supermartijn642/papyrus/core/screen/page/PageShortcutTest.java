package com.supermartijn642.papyrus.core.screen.page;

import com.supermartijn642.papyrus.api.screen.KeyInput;
import com.supermartijn642.papyrus.api.screen.Keys;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

public class PageShortcutTest {

    private static KeyInput key(int key, int modifiers){
        return new KeyInput(key, 0, modifiers);
    }

    @Test
    public void controlShortcuts(){
        assertEquals(PageShortcut.SEARCH, PageShortcut.of(key(Keys.F, Keys.MOD_CONTROL)));
        assertEquals(PageShortcut.UNDO, PageShortcut.of(key(Keys.Z, Keys.MOD_CONTROL)));
        assertEquals(PageShortcut.REDO, PageShortcut.of(key(Keys.Y, Keys.MOD_CONTROL)));
        assertEquals(PageShortcut.REDO, PageShortcut.of(key(Keys.Z, Keys.MOD_CONTROL | Keys.MOD_SHIFT)));
        assertEquals(PageShortcut.SAVE, PageShortcut.of(key(PageShortcut.KEY_S, Keys.MOD_CONTROL)));
        assertEquals(PageShortcut.NEXT_TAB, PageShortcut.of(key(Keys.TAB, Keys.MOD_CONTROL)));
        assertEquals(PageShortcut.PREVIOUS_TAB, PageShortcut.of(key(Keys.TAB, Keys.MOD_CONTROL | Keys.MOD_SHIFT)));
    }

    @Test
    public void scrollKeys(){
        assertEquals(PageShortcut.PAGE_UP, PageShortcut.of(key(Keys.PAGE_UP, 0)));
        assertEquals(PageShortcut.PAGE_DOWN, PageShortcut.of(key(Keys.PAGE_DOWN, 0)));
        assertEquals(PageShortcut.HOME, PageShortcut.of(key(Keys.HOME, 0)));
        assertEquals(PageShortcut.END, PageShortcut.of(key(Keys.END, Keys.MOD_CONTROL)));
    }

    @Test
    public void otherKeysAreNotShortcuts(){
        assertNull(PageShortcut.of(key(Keys.F, 0)));
        assertNull(PageShortcut.of(key(Keys.TAB, 0)));
        assertNull(PageShortcut.of(key(Keys.Z, Keys.MOD_CONTROL | Keys.MOD_ALT)));
        assertNull(PageShortcut.of(key(Keys.PAGE_UP, Keys.MOD_SHIFT)));
        assertNull(PageShortcut.of(key(Keys.A, Keys.MOD_CONTROL)));
    }
}
