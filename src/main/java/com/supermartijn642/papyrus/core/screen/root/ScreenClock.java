package com.supermartijn642.papyrus.core.screen.root;

import com.supermartijn642.papyrus.api.screen.AnimationClock;
import com.supermartijn642.papyrus.api.screen.AnimationMode;

/**
 * The clock of one open screen: ticks counted by the screen, milliseconds from the game's monotonic timer, the mode
 * from the {@code animations} client option. Tests drive it by hand.
 */
public final class ScreenClock implements AnimationClock {

    private long ticks;
    private float partialTick;
    private long millis;
    private AnimationMode mode = AnimationMode.ON;

    public void tick(){
        this.ticks++;
    }

    /**
     * Called before each frame.
     */
    public void update(float partialTick, long millis){
        this.partialTick = partialTick;
        this.millis = millis;
    }

    public void setMode(AnimationMode mode){
        this.mode = mode;
    }

    @Override
    public long getTicks(){
        return this.ticks;
    }

    @Override
    public float getPartialTick(){
        return this.partialTick;
    }

    @Override
    public long getMillis(){
        return this.millis;
    }

    @Override
    public AnimationMode getMode(){
        return this.mode;
    }
}
