package com.supermartijn642.papyrus.api.screen;

/**
 * A typed character, independent of the Minecraft version. Only characters allowed in chat are passed on.
 *
 * @param codePoint the Unicode code point
 * @param modifiers the modifier bits, see {@link Keys#MOD_SHIFT}
 */
public record CharInput(int codePoint, int modifiers) {

    public String text(){
        return Character.toString(this.codePoint);
    }
}
