package com.supermartijn642.configlib;

/**
 * Created 24/03/2022 by SuperMartijn642
 * <p>
 * Only {@link Type} is kept from 1.1.x; configs are handled by Papyrus now.
 */
public final class ModConfig {

    private ModConfig(){
    }

    /**
     * Just needed for backwards compatibility. Don't use this!
     */
    @Deprecated
    public enum Type {
        CLIENT,
        SERVER,
        COMMON
    }
}
