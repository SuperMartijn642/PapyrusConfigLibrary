package com.supermartijn642.papyrus.core.screen.widget;

import com.supermartijn642.papyrus.api.screen.Rect;

/**
 * A widget that is a row or has rows. The tooltips of it and of what is inside it go clear of the row, so they don't
 * cover what they are about.
 */
public interface TooltipAnchor {

    /**
     * The row at the point, both in the widget's coordinates; null when there is none, for a tooltip at the mouse.
     */
    Rect getTooltipAnchor(double x, double y);

    /**
     * Whether the tooltips go to the right of the row instead of above or below it.
     */
    default boolean isTooltipBeside(){
        return false;
    }
}
