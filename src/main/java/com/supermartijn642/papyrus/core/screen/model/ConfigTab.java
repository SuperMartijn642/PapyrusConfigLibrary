package com.supermartijn642.papyrus.core.screen.model;

/**
 * The tabs of a mod's config screen. A tab shows only when it has a value to show.
 */
public enum ConfigTab {
    /**
     * CLIENT values.
     */
    CLIENT("client"),
    /**
     * SERVER and COMMON values: those of the open world, of the server the player is connected to, or those for all worlds
     * when no world is open.
     */
    SERVER("server");

    private final String name;

    ConfigTab(String name){
        this.name = name;
    }

    public String getName(){
        return this.name;
    }
}
