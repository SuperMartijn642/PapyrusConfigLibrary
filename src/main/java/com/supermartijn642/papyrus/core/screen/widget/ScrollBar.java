package com.supermartijn642.papyrus.core.screen.widget;

import com.supermartijn642.papyrus.api.screen.AnimatedValue;
import com.supermartijn642.papyrus.api.screen.AnimationClock;
import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.Rect;

/**
 * The scrollbar the scroll panel and the selection list share: draws the thin thumb, and turns clicks and drags on the
 * wider track around it into scroll positions.
 */
final class ScrollBar {

    private static final int MINIMUM_THUMB_HEIGHT = 16;
    /**
     * How long the thumb stays bright after the last scroll.
     */
    private static final int ACTIVE_MILLIS = 600;
    private static final float FAINT_ALPHA = 0.3f, ACTIVE_ALPHA = 0.8f;

    private final AnimatedValue glow = new AnimatedValue(0, Theme.HOVER_MILLIS, true);
    private final AnimatedValue widen = new AnimatedValue(0, Theme.HOVER_MILLIS, false);
    private double lastPosition = Double.NaN;
    private long scrolledAt = Long.MIN_VALUE / 2;
    private boolean dragging;
    private double grabOffset;

    boolean isDragging(){
        return this.dragging;
    }

    /**
     * Starts a drag when the mouse is on the track: on the thumb it keeps the grabbed spot, elsewhere the thumb jumps
     * to the mouse.
     *
     * @return whether the click was on the track
     */
    boolean mouseClicked(Rect track, ScrollState scroll, double position, double viewHeight, double mouseX, double mouseY){
        if(!track.contains(mouseX, mouseY))
            return false;
        Rect thumb = thumb(track, position, scroll.getMaximum(), viewHeight);
        this.dragging = true;
        if(thumb.contains(mouseX, mouseY)){
            this.grabOffset = mouseY - thumb.y();
        }else{
            this.grabOffset = thumb.height() / 2.0;
            this.follow(track, scroll, viewHeight, mouseY);
        }
        return true;
    }

    boolean mouseDragged(Rect track, ScrollState scroll, double viewHeight, double mouseY){
        if(!this.dragging)
            return false;
        this.follow(track, scroll, viewHeight, mouseY);
        return true;
    }

    boolean mouseReleased(){
        boolean was = this.dragging;
        this.dragging = false;
        return was;
    }

    private void follow(Rect track, ScrollState scroll, double viewHeight, double mouseY){
        scroll.jumpTo(positionFor(track, scroll.getMaximum(), viewHeight, mouseY - this.grabOffset));
    }

    /**
     * The thumb for a scroll position. {@code viewHeight} is the height of the visible part, the content is that plus
     * the maximum.
     */
    static Rect thumb(Rect track, double position, double maximum, double viewHeight){
        double contentHeight = Math.max(1, viewHeight + maximum);
        int height = (int)Math.min(track.height(), Math.max(MINIMUM_THUMB_HEIGHT, Math.round(track.height() * viewHeight / contentHeight)));
        double range = track.height() - height;
        double fraction = maximum <= 0 ? 0 : Math.max(0, Math.min(1, position / maximum));
        return new Rect(track.x(), track.y() + (int)Math.round(range * fraction), track.width(), height);
    }

    /**
     * The scroll position that puts the top of the thumb at the given y.
     */
    static double positionFor(Rect track, double maximum, double viewHeight, double thumbTop){
        Rect thumb = thumb(track, 0, maximum, viewHeight);
        double range = track.height() - thumb.height();
        if(range <= 0)
            return 0;
        return Math.max(0, Math.min(maximum, (thumbTop - track.y()) / range * maximum));
    }

    /**
     * Draws the thumb at the right of the track, faint until it is hovered, dragged or the content scrolls.
     */
    void render(DrawContext context, Rect track, double position, double maximum, double viewHeight, boolean hovered){
        AnimationClock clock = context.getClock();
        if(!Double.isNaN(this.lastPosition) && position != this.lastPosition)
            this.scrolledAt = clock.getMillis();
        this.lastPosition = position;
        boolean active = hovered || this.dragging || clock.getMillis() - this.scrolledAt < ACTIVE_MILLIS;
        this.glow.set(active ? 1 : 0, clock);
        int colour = Shapes.withAlpha(Theme.TEXT_MUTED, FAINT_ALPHA + (ACTIVE_ALPHA - FAINT_ALPHA) * this.glow.get(clock));
        Rect thumb = thumb(track, position, maximum, viewHeight);
        this.widen.set(hovered || this.dragging ? 1 : 0, clock);
        int width = Theme.SCROLLBAR_WIDTH - 2 + Math.round(2 * this.widen.get(clock));
        Shapes.round(context, thumb.right() - width, thumb.y(), width, thumb.height(), 1, colour);
    }
}
