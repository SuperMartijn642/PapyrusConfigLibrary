package com.supermartijn642.papyrus.core.screen.model;

/**
 * Whether the screen can edit a value right now, and why not.
 */
public enum Editability {
    EDITABLE("editable"),
    /**
     * The value is {@code locked()}: only its file can change it. Shown with a lock and its tooltip.
     */
    LOCKED("locked"),
    /**
     * A synced value while connected to a remote server: shows the server's value, read-only as the player may not edit
     * the server's config, or the server doesn't have remote editing.
     */
    REMOTE("remote"),
    /**
     * A SERVER value while connected to a remote server: the server doesn't send it to players who may not edit
     * its config, so its value isn't known here. Listed in the tab's "Set on the server" group without a value.
     */
    SERVER_ONLY("server_only");

    private final String name;

    Editability(String name){
        this.name = name;
    }

    public String getName(){
        return this.name;
    }
}
