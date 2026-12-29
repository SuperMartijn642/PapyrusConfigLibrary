package com.supermartijn642.papyrus.core.screen;

/**
 * A sound that a preview started.
 */
public interface PlayingSound {

    /**
     * How long it takes in milliseconds, or -1 when the game doesn't tell.
     */
    int getLength();

    boolean isPlaying();

    void stop();
}
