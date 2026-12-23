package com.supermartijn642.papyrus.forge;

import cpw.mods.modlauncher.api.IModuleLayerManager;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraftforge.fml.loading.FMLLoader;
import net.minecraftforge.fml.loading.LoadingModList;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.ExtensionContext;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Optional;

/**
 * Sets up the game's registries before any test class runs. Forge has no test runtime which does that, so JUnit finds this
 * through {@code META-INF/services} and calls it for every test class.
 */
public class GameBootstrap implements BeforeAllCallback {

    @Override
    public void beforeAll(ExtensionContext context){
        SharedConstants.tryDetectVersion();
        prepareModLoader();
        Bootstrap.bootStrap();
    }

    /**
     * Registering the items makes Forge create its mod loader, which needs what Forge finds out while it starts: the list
     * of mods and the module layers
     */
    private static void prepareModLoader(){
        if(FMLLoader.getLoadingModList() != null)
            return;
        LoadingModList mods = LoadingModList.of(List.of(), List.of(), null);
        mods.setBrokenFiles(List.of());
        IModuleLayerManager layers = layer -> Optional.of(ModuleLayer.boot());
        set("loadingModList", mods);
        set("moduleLayerManager", layers);
    }

    private static void set(String name, Object value){
        try{
            Field field = FMLLoader.class.getDeclaredField(name);
            field.setAccessible(true);
            field.set(null, value);
        }catch(ReflectiveOperationException e){
            throw new IllegalStateException("Could not set '" + name + "' of the Forge loader!", e);
        }
    }
}
