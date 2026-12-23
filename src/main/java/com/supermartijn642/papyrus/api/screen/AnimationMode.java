package com.supermartijn642.papyrus.api.screen;

/**
 * The player's "Animations" setting.
 */
public enum AnimationMode {
    /**
     * Every animation plays.
     */
    ON,
    /**
     * Only fades play; movement and size changes jump to their end.
     */
    REDUCED,
    /**
     * Everything jumps to its end.
     */
    OFF
}
