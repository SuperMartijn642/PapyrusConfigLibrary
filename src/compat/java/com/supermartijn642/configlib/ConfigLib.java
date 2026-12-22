package com.supermartijn642.configlib;

import net.fabricmc.api.EnvType;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;

/**
 * Created 7/7/2020 by SuperMartijn642
 * <p>
 * The compatibility mod for mods built against Config Lib 1.1.x. Configs are built on Papyrus; this class only keeps
 * the statics 1.1.x had.
 */
public class ConfigLib {

    public static final Logger LOGGER = LoggerFactory.getLogger("configlib");

    public ConfigLib(){
    }

    public static boolean isClientEnvironment(){
        return FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT;
    }

    public static boolean isServerEnvironment(){
        return FabricLoader.getInstance().getEnvironmentType() == EnvType.SERVER;
    }

    public static String getModVersion(){
        return FabricLoader.getInstance().getModContainer("supermartijn642configlib").orElseThrow().getMetadata().getVersion().getFriendlyString();
    }

    public static File getConfigFolder(){
        return FabricLoader.getInstance().getConfigDir().toFile();
    }
}
