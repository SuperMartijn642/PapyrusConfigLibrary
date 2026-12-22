package com.supermartijn642.papyrus.core.screen.page;

import com.supermartijn642.papyrus.api.screen.AnimatedValue;
import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.core.screen.widget.Entrance;
import com.supermartijn642.papyrus.core.screen.widget.Shapes;
import com.supermartijn642.papyrus.core.screen.widget.Theme;

/**
 * One row's piece of the rounded card behind the rows of a section, with the row's hover highlight, the line to the next
 * row and the bar that marks unsaved changes.
 */
final class Card {

    private static final int BAR_WIDTH = 2;
    private static final int BAR_HEIGHT = 14;

    private final Entrance entrance = new Entrance();
    private final AnimatedValue hover = new AnimatedValue(0, Theme.HOVER_MILLIS, true);
    private final AnimatedValue changed = new AnimatedValue(0, Theme.SLIDE_MILLIS, false);
    private boolean first = true, last = true;
    private boolean drawn;

    /**
     * Which end of the card this row is; a row can be both.
     */
    void setEdges(boolean first, boolean last){
        this.first = first;
        this.last = last;
    }

    Entrance getEntrance(){
        return this.entrance;
    }

    /**
     * Draws the row's background. Call it inside the entrance's push and pop, before the row's content.
     */
    void draw(DrawContext context, Rect bounds, boolean hovered, boolean unsaved){
        this.hover.set(hovered ? 1 : 0, context.getClock());
        // A row that shows for the first time has its bar at once
        if(!this.drawn){
            this.changed.jump(unsaved ? 1 : 0);
            this.drawn = true;
        }
        this.changed.set(unsaved ? 1 : 0, context.getClock());
        int corners = (this.first ? Shapes.TOP : 0) | (this.last ? Shapes.BOTTOM : 0);
        Shapes.round(context, bounds.x(), bounds.y(), bounds.width(), bounds.height(), Theme.CARD_RADIUS, Theme.CARD, corners);
        float hoverAmount = this.hover.get(context.getClock());
        if(hoverAmount > 0)
            Shapes.round(context, bounds.inset(2, 1, 2, 1), 3, Shapes.withAlpha(Theme.CARD_HOVER, hoverAmount));
        if(!this.last)
            context.fill(bounds.x() + 8, bounds.bottom() - 1, bounds.width() - 16, 1, Shapes.withAlpha(Theme.SEPARATOR, 0.6f));
        int barHeight = Math.round(BAR_HEIGHT * this.changed.get(context.getClock()));
        if(barHeight > 0)
            context.fill(bounds.x() + 2, bounds.y() + (bounds.height() - barHeight) / 2, BAR_WIDTH, barHeight, Theme.TEXT_CHANGED);
    }
}
