package com.supermartijn642.papyrus.api.screen;

/**
 * The time a screen and its widgets animate by. One clock per screen; it only moves between frames, so every widget
 * sees the same time within a frame.
 */
public interface AnimationClock {

    /**
     * Client ticks since the screen opened.
     */
    long getTicks();

    /**
     * How far the current tick has progressed, from 0 to 1.
     */
    float getPartialTick();

    /**
     * Milliseconds since the screen opened, for animations measured in time rather than ticks.
     */
    long getMillis();

    /**
     * The player's animation setting. {@link AnimatedValue} follows it already.
     */
    AnimationMode getMode();
}
