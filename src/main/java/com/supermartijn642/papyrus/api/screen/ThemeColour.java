package com.supermartijn642.papyrus.api.screen;

import com.supermartijn642.papyrus.core.screen.widget.Theme;

import java.util.function.IntSupplier;

/**
 * The colours of the screen by name, for previews and widgets that should look like the rest of it. Some follow the
 * player's and the mod's settings, so ask for them while drawing and don't keep them.
 */
public enum ThemeColour {

    TEXT(() -> Theme.TEXT),
    TEXT_MUTED(() -> Theme.TEXT_MUTED),
    TEXT_DISABLED(() -> Theme.TEXT_DISABLED),
    TEXT_INVALID(() -> Theme.TEXT_INVALID),
    /**
     * The colour of unsaved changes, also fit for warnings.
     */
    TEXT_CHANGED(() -> Theme.TEXT_CHANGED),
    /**
     * Text and icons on top of {@link #ACCENT}.
     */
    TEXT_ON_ACCENT(() -> Theme.TEXT_ON_ACCENT),
    ACCENT(() -> Theme.ACCENT),
    BLUE(() -> Theme.tint(Theme.BLUE)),
    VIOLET(() -> Theme.tint(Theme.VIOLET)),
    CYAN(() -> Theme.tint(Theme.CYAN)),
    CORAL(() -> Theme.tint(Theme.CORAL)),
    AMBER(() -> Theme.tint(Theme.AMBER)),
    GREEN(() -> Theme.tint(Theme.GREEN)),
    PINK(() -> Theme.tint(Theme.PINK)),
    /**
     * The surface of the cards in the list.
     */
    CARD(() -> Theme.CARD),
    /**
     * The recessed surface of text fields, which previews are drawn on.
     */
    WELL(() -> Theme.WELL),
    SEPARATOR(() -> Theme.SEPARATOR);

    private final IntSupplier argb;

    ThemeColour(IntSupplier argb){
        this.argb = argb;
    }

    /**
     * The colour as it is right now, as ARGB. The colours for icons are grey when the player turned colours off.
     */
    public int argb(){
        return this.argb.getAsInt();
    }
}
