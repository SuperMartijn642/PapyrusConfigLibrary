package com.supermartijn642.papyrus.api.screen;

/**
 * A mouse button event, independent of the Minecraft version.
 *
 * @param x         the mouse position in GUI pixels
 * @param y         the mouse position in GUI pixels
 * @param button    the button, see {@link Keys#MOUSE_LEFT}
 * @param modifiers the modifier bits, see {@link Keys#MOD_SHIFT}
 */
public record MouseInput(double x, double y, int button, int modifiers) {

    public boolean isLeft(){
        return this.button == Keys.MOUSE_LEFT;
    }

    public boolean hasShift(){
        return (this.modifiers & Keys.MOD_SHIFT) != 0;
    }

    public boolean hasControl(){
        return (this.modifiers & Keys.MOD_CONTROL) != 0;
    }
}
