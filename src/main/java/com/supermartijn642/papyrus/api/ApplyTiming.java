package com.supermartijn642.papyrus.api;

/**
 * When a changed value takes effect.
 */
public enum ApplyTiming {

    /**
     * At once; change listeners are called.
     */
    LIVE,
    /**
     * When a world is loaded or joined next. At once when no world is loaded.
     */
    REJOIN,
    /**
     * After the game (or the server) restarts.
     */
    GAME_RESTART
}
