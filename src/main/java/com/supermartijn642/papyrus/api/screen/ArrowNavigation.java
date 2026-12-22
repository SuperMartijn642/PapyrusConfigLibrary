package com.supermartijn642.papyrus.api.screen;

/**
 * How the arrow keys move focus between the focusable widgets inside a container, when the focused widget doesn't use
 * the arrow key itself. Tab and Shift-Tab always move through every focusable widget in tree order.
 */
public enum ArrowNavigation {
    /**
     * Arrow keys don't move focus inside this container; the next container up decides.
     */
    NONE,
    /**
     * Up and Down move to the previous and next widget: lists, rows.
     */
    VERTICAL,
    /**
     * Left and Right move to the previous and next widget: tabs, button rows.
     */
    HORIZONTAL,
    /**
     * All four arrows move to the nearest widget in that direction: grids.
     */
    GRID
}
