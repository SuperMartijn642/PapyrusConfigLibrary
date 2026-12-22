package com.supermartijn642.papyrus.core.screen.widget;

import com.supermartijn642.papyrus.api.screen.AnimationMode;

/**
 * The scroll position of a scroll panel, without drawing: wheel scrolls glide to their target (instantly with
 * animations off), drags of the scrollbar follow the mouse, the position stays within 0 and the maximum.
 */
public final class ScrollState {

    /**
     * How long a glide takes, in milliseconds.
     */
    public static final long GLIDE_MILLIS = 170;

    private double maximum;
    private double target;
    private double glideStart;
    private long glideStartMillis = -1;

    public ScrollState(){
    }

    public void setMaximum(double maximum){
        this.maximum = Math.max(0, maximum);
        if(this.target > this.maximum)
            this.target = this.maximum;
        if(this.glideStart > this.maximum)
            this.glideStart = this.maximum;
    }

    public double getMaximum(){
        return this.maximum;
    }

    /**
     * The position to draw at the time.
     */
    public double getPosition(long millis){
        if(this.glideStartMillis < 0)
            return this.target;
        double progress = (double)(millis - this.glideStartMillis) / GLIDE_MILLIS;
        if(progress >= 1)
            return this.target;
        progress = Math.max(0, progress);
        double eased = 1 - Math.pow(1 - progress, 3);
        double position = this.glideStart + (this.target - this.glideStart) * eased;
        return Math.max(0, Math.min(this.maximum, position));
    }

    public double getTarget(){
        return this.target;
    }

    /**
     * Whether a glide is still going at the time.
     */
    public boolean isMoving(long millis){
        return this.glideStartMillis >= 0 && millis - this.glideStartMillis < GLIDE_MILLIS && this.glideStart != this.target;
    }

    /**
     * Moves the target by the amount, gliding from where the position is at the time. With reduced or no animations
     * the position jumps.
     */
    public void scrollBy(double amount, long millis, AnimationMode mode){
        this.moveTo(this.target + amount, millis, mode);
    }

    /**
     * Moves the target and the position at once, for drags and for keeping focus in view.
     */
    public void jumpTo(double position){
        this.target = this.clamp(position);
        this.glideStartMillis = -1;
    }

    /**
     * Scrolls the least so the range from top to bottom (in content pixels) is in the view of the height. A range
     * taller than the view is aligned to its top.
     */
    public void ensureVisible(double top, double bottom, double viewHeight, long millis, AnimationMode mode){
        double wanted = this.target;
        if(bottom - top > viewHeight || top < this.target)
            wanted = top;
        else if(bottom > this.target + viewHeight)
            wanted = bottom - viewHeight;
        if(wanted != this.target)
            this.moveTo(wanted, millis, mode);
    }

    private void moveTo(double position, long millis, AnimationMode mode){
        double current = this.getPosition(millis);
        double clamped = this.clamp(position);
        if(mode == AnimationMode.ON && clamped != current){
            this.target = clamped;
            this.glideStart = current;
            this.glideStartMillis = millis;
        }else{
            this.target = clamped;
            this.glideStartMillis = -1;
        }
    }

    private double clamp(double position){
        return Math.max(0, Math.min(this.maximum, position));
    }
}
