package com.supermartijn642.papyrus.api;

/**
 * Where a config's values exist and whether they're sent from the server to its players.
 */
public enum ConfigSide {

    /**
     * Only on the player's own game; never sent, except values marked to be sent to the server.
     */
    CLIENT("client"),
    /**
     * On clients and servers; the server's values are sent to its players unless a value says otherwise.
     */
    COMMON("common"),
    /**
     * On servers, including the one inside singleplayer; never sent to players.
     */
    SERVER("server");

    private final String name;

    ConfigSide(String name){
        this.name = name;
    }

    /**
     * The lowercase name, used in file names such as {@code mymod-common.toml}.
     */
    public String getName(){
        return this.name;
    }
}
