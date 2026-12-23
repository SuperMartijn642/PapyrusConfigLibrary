package com.supermartijn642.papyrus.api;

/**
 * The places a value can come from, from lowest to highest priority.
 */
public enum ValueLayer {

    /**
     * The default the mod gives in its code.
     */
    CODE_DEFAULT,
    /**
     * A modpack's default, from {@code defaultconfigs/<modid>-<name>.toml}.
     */
    PACK_DEFAULT,
    /**
     * The config file in the config folder.
     */
    CONFIG_FILE,
    /**
     * The world's own file in {@code <world>/serverconfig/}, for per-world values.
     */
    WORLD_FILE,
    /**
     * Sent by the server the client is connected to.
     */
    SERVER
}
