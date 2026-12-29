package com.supermartijn642.papyrus.core.screen.preview;

/**
 * Where an animated preview is: it runs from 0 to its length, rests there for a moment and starts again, unless it's
 * paused or held by the mouse.
 */
final class Playback {

    /**
     * How long the end is shown before it starts again.
     */
    static final long HOLD_MILLIS = 700;

    private long length = 1;
    /**
     * Past the length it is resting.
     */
    private long position;
    private boolean paused, held, touched;
    private long lastMillis = -1;

    void update(long millis){
        if(this.lastMillis >= 0 && !this.paused && !this.held)
            this.position = (this.position + Math.max(0, millis - this.lastMillis)) % (this.length + HOLD_MILLIS);
        this.lastMillis = millis;
    }

    void setLength(long length){
        length = Math.max(1, length);
        // A rest goes on where it was
        if(this.position > this.length)
            this.position = length + (this.position - this.length);
        else
            this.position = Math.min(this.position, length);
        this.length = length;
    }

    /**
     * Until the player does something with it: stands at the moment while animations are off, and plays from the start
     * once they're on.
     */
    void follow(boolean animationsOff, long stillMoment){
        if(this.touched)
            return;
        if(animationsOff){
            this.paused = true;
            this.position = Math.max(0, Math.min(this.length, stillMoment));
        }else if(this.paused){
            this.paused = false;
            this.position = 0;
        }
    }

    /**
     * For showing it again: a playing animation starts over, a paused one stays where it is.
     */
    void restart(){
        if(!this.paused)
            this.position = 0;
        this.held = false;
        this.lastMillis = -1;
    }

    void toggle(){
        this.touched = true;
        // Playing from the end starts over
        if(this.paused && this.position >= this.length)
            this.position = 0;
        this.paused = !this.paused;
    }

    void seek(long time){
        this.touched = true;
        this.position = Math.max(0, Math.min(this.length, time));
    }

    /**
     * Stands still while the mouse moves through it.
     */
    void hold(){
        this.held = true;
    }

    void release(){
        this.held = false;
    }

    boolean isHeld(){
        return this.held;
    }

    boolean isPaused(){
        return this.paused;
    }

    long getTime(){
        return Math.min(this.position, this.length);
    }

    long getLength(){
        return this.length;
    }

    float getProgress(){
        return (float)this.getTime() / this.length;
    }
}
