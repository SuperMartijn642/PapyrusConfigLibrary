package com.supermartijn642.papyrus.api.screen.preview;

import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.Rect;

/**
 * Draws a preview that needs no input, see {@link Previews#draw(int, PreviewPainter)}.
 */
@FunctionalInterface
public interface PreviewPainter {

    /**
     * Draws one frame.
     *
     * @param area the space the preview has, which can be lower than it asked for
     */
    void draw(DrawContext context, Rect area);
}
