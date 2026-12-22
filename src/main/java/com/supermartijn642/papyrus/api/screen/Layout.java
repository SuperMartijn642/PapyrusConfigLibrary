package com.supermartijn642.papyrus.api.screen;

import java.util.List;

/**
 * Places a container's children. Invisible children take no space. See {@link Layouts} for the built-in layouts.
 */
public interface Layout {

    int getPreferredWidth(List<? extends Widget> children);

    int getMinimumWidth(List<? extends Widget> children);

    int getPreferredHeight(List<? extends Widget> children, int width);

    /**
     * Sets the bounds of every visible child within the area.
     */
    void arrange(List<? extends Widget> children, Rect area);
}
