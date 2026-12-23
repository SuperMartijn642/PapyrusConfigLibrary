package com.supermartijn642.papyrus.api;

/**
 * Why the values in effect of a config changed, given to a {@link ConfigChangeListener}.
 */
public enum ChangeCause {

    /**
     * The config file or the world's file changed on disk, or the config was read when it was registered.
     */
    FILE("file"),
    /**
     * A player saved the config screen.
     */
    SCREEN("screen"),
    /**
     * A command set the value.
     */
    COMMAND("command"),
    /**
     * A mod set the value from its own code, with {@link ConfigValue#set} or {@link Papyrus#edit()}.
     */
    CODE("code"),
    /**
     * A player with permission edited the server's values from their own game.
     */
    REMOTE("remote"),
    /**
     * The server sent its values to this client.
     */
    SERVER("server"),
    /**
     * A world started, stopped, was joined or was left: values waiting for a rejoin took effect, the world's own
     * values came or went, or the server's values were dropped.
     */
    WORLD("world");

    private final String name;

    ChangeCause(String name){
        this.name = name;
    }

    /**
     * The lowercase name, as used in the log.
     */
    public String getName(){
        return this.name;
    }
}
