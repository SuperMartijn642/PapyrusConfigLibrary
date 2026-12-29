package com.supermartijn642.papyrus.core.screen.root;

/**
 * A widget that keeps the scroll wheel while the mouse button it got is held down, so dragging in it doesn't scroll what
 * is around it, also once the mouse has left it.
 */
public interface ScrollHolder {

    /**
     * @return whether this widget is being dragged in and took the scroll
     */
    boolean holdScroll(double mouseX, double mouseY, double scrollX, double scrollY);
}
