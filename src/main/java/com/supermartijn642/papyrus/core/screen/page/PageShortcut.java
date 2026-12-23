package com.supermartijn642.papyrus.core.screen.page;

import com.supermartijn642.papyrus.api.screen.KeyInput;
import com.supermartijn642.papyrus.api.screen.Keys;

import java.util.Locale;

/**
 * The config screen's keyboard shortcuts. Keys reach the page after the focused widget left them unused.
 */
public enum PageShortcut {
    SEARCH,
    UNDO,
    REDO,
    SAVE,
    PAGE_UP,
    PAGE_DOWN,
    HOME,
    END,
    NEXT_TAB,
    PREVIOUS_TAB;

    public static final int KEY_S = 83;

    public String getName(){
        return this.name().toLowerCase(Locale.ROOT);
    }

    /**
     * The shortcut of the key, or null for none.
     */
    public static PageShortcut of(KeyInput input){
        if(input.hasControl() && !input.hasAlt()){
            if(input.is(Keys.F) && !input.hasShift())
                return SEARCH;
            if(input.is(Keys.Z))
                return input.hasShift() ? REDO : UNDO;
            if(input.is(Keys.Y) && !input.hasShift())
                return REDO;
            if(input.is(KEY_S) && !input.hasShift())
                return SAVE;
            if(input.is(Keys.TAB))
                return input.hasShift() ? PREVIOUS_TAB : NEXT_TAB;
            if(input.is(Keys.HOME))
                return HOME;
            if(input.is(Keys.END))
                return END;
            return null;
        }
        if(input.hasAlt() || input.hasShift())
            return null;
        if(input.is(Keys.PAGE_UP))
            return PAGE_UP;
        if(input.is(Keys.PAGE_DOWN))
            return PAGE_DOWN;
        if(input.is(Keys.HOME))
            return HOME;
        if(input.is(Keys.END))
            return END;
        return null;
    }
}
