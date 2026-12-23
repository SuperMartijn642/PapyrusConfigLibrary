package com.supermartijn642.papyrus.core.screen;

/**
 * Where the player is when a screen opens; decides what the Server tab can edit.
 */
public enum WorldState {
    /**
     * The main menu: server and common values edit the global config files.
     */
    NONE,
    /**
     * A singleplayer world, opened to LAN or not: the player hosts the integrated server and edits its values directly.
     */
    SINGLEPLAYER,
    /**
     * Connected to another server (a dedicated server or someone else's LAN world): its values are read-only
     * unless it lets the player edit them.
     */
    REMOTE
}
