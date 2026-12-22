package com.supermartijn642.configlib;

import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.loading.FMLPaths;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;

/**
 * Created 7/7/2020 by SuperMartijn642
 * <p>
 * The compatibility mod for mods built against Config Lib 1.1.x. Configs are built on Papyrus; this class only keeps the
 * statics 1.1.x had.
 */
@Mod("supermartijn642configlib")
public class ConfigLib {

    public static final Logger LOGGER = LoggerFactory.getLogger("configlib");

    public ConfigLib(){
    }

    public static boolean isClientEnvironment(){
        return FMLEnvironment.getDist().isClient();
    }

    public static boolean isServerEnvironment(){
        return FMLEnvironment.getDist().isDedicatedServer();
    }

    public static String getModVersion(){
        return ModList.get().getModContainerById("supermartijn642configlib").orElseThrow().getModInfo().getVersion().toString();
    }

    public static File getConfigFolder(){
        return FMLPaths.CONFIGDIR.get().toFile();
    }
}
