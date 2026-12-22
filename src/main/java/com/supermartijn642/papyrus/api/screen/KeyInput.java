package com.supermartijn642.papyrus.api.screen;

/**
 * A key press, independent of the Minecraft version.
 *
 * @param key       the key code, see {@link Keys}
 * @param scanCode  the platform scan code
 * @param modifiers the modifier bits, see {@link Keys#MOD_SHIFT}
 */
public record KeyInput(int key, int scanCode, int modifiers) {

    public boolean is(int key){
        return this.key == key;
    }

    public boolean hasShift(){
        return (this.modifiers & Keys.MOD_SHIFT) != 0;
    }

    /**
     * Control, or Command on macOS.
     */
    public boolean hasControl(){
        return (this.modifiers & Keys.MOD_CONTROL) != 0;
    }

    public boolean hasAlt(){
        return (this.modifiers & Keys.MOD_ALT) != 0;
    }

    /**
     * Enter, keypad Enter or Space: the keys that activate a button.
     */
    public boolean isActivate(){
        return this.key == Keys.ENTER || this.key == Keys.KEYPAD_ENTER || this.key == Keys.SPACE;
    }
}
