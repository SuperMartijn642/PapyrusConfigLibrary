package com.supermartijn642.papyrus.core.screen.preview;

import com.supermartijn642.papyrus.api.screen.AnimationClock;
import com.supermartijn642.papyrus.api.screen.AnimationMode;

/**
 * The turn of a model that turns by itself until it's dragged, and on from there after. With reduced animations it only
 * turns by dragging and the arrow keys.
 */
final class Spin {

    /**
     * How far one press of an arrow key turns.
     */
    static final double KEY_STEP = Math.PI / 12;
    private static final double RADIANS_PER_MILLI = Math.PI * 2 / 16000;
    private static final double RADIANS_PER_PIXEL = 0.015;
    private static final double MAXIMUM_TILT = 1.4;

    private double turn, tilt;
    private long lastMillis = -1;
    private boolean dragging;

    Spin(double turn, double tilt){
        this.turn = turn;
        this.tilt = tilt;
    }

    void update(AnimationClock clock){
        long millis = clock.getMillis();
        if(this.lastMillis >= 0 && !this.dragging && clock.getMode() == AnimationMode.ON)
            this.turn += (millis - this.lastMillis) * RADIANS_PER_MILLI;
        this.lastMillis = millis;
    }

    /**
     * How far it's turned around the vertical axis, in radians.
     */
    double getTurn(){
        return this.turn;
    }

    /**
     * How far it's seen from above, in radians.
     */
    double getTilt(){
        return this.tilt;
    }

    void startDrag(){
        this.dragging = true;
    }

    boolean drag(double x, double y){
        if(!this.dragging)
            return false;
        this.turnBy(x * RADIANS_PER_PIXEL, y * RADIANS_PER_PIXEL);
        return true;
    }

    /**
     * Turns it, and tilts it as far as it goes.
     */
    void turnBy(double turn, double tilt){
        this.turn += turn;
        this.tilt = Math.max(-MAXIMUM_TILT, Math.min(MAXIMUM_TILT, this.tilt + tilt));
    }

    boolean endDrag(){
        boolean dragging = this.dragging;
        this.dragging = false;
        return dragging;
    }
}
