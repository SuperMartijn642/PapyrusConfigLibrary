package com.supermartijn642.papyrus.api.screen.preview;

import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.Rect;

/**
 * Draws one moment of an animation, see {@link Previews#animated(int, int, int, TimedPainter)}. It should only depend on
 * the time and the values it shows, so that the player can jump to any moment.
 */
@FunctionalInterface
public interface TimedPainter {

    /**
     * Draws the animation as it is at the time.
     *
     * @param area the space above the progress line, which can be lower than the preview asked for
     * @param time milliseconds since the start, from 0 up to and including the length
     */
    void draw(DrawContext context, Rect area, long time);
}
