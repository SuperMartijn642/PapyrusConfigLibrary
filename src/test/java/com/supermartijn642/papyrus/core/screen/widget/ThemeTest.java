package com.supermartijn642.papyrus.core.screen.widget;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ThemeTest {

    @AfterEach
    void resetTheme(){
        Theme.reset();
    }

    private static int brightness(int colour){
        return ((colour >> 16 & 0xFF) * 299 + (colour >> 8 & 0xFF) * 587 + (colour & 0xFF) * 114) / 1000;
    }

    @Test
    void resettingBringsBackTheDefaults(){
        Theme.reset();
        int accent = Theme.ACCENT, card = Theme.CARD_HOVER, onAccent = Theme.TEXT_ON_ACCENT;
        Theme.apply(0xFF202080, 0xFF402020, false);
        assertNotEquals(accent, Theme.ACCENT);
        assertNotEquals(card, Theme.CARD_HOVER);
        Theme.reset();
        assertEquals(accent, Theme.ACCENT);
        assertEquals(card, Theme.CARD_HOVER);
        assertEquals(onAccent, Theme.TEXT_ON_ACCENT);
        assertTrue(Theme.isColourful());
    }

    @Test
    void textStaysReadableOnEveryColour(){
        for(int colour : new int[]{0xFFFFFFFF, 0xFF000000, 0xFFFFFF00, 0xFF0000FF, 0xFFFF0000, 0xFF808080}){
            Theme.apply(colour, colour, true);
            String name = Integer.toHexString(colour);
            assertTrue(brightness(Theme.TEXT) - brightness(Theme.CARD_HOVER) > 100, "text on a card of " + name);
            assertTrue(Math.abs(brightness(Theme.TEXT_ON_ACCENT) - brightness(Theme.ACCENT)) > 80, "text on a button of " + name);
        }
    }

    @Test
    void iconsAreGreyWithoutColours(){
        Theme.apply(Theme.ACCENT, 0xFF1A2033, false);
        assertEquals(Theme.TEXT_MUTED, Theme.tint(Theme.CORAL));
        Theme.apply(Theme.ACCENT, 0xFF1A2033, true);
        assertEquals(Theme.CORAL, Theme.tint(Theme.CORAL));
    }
}
