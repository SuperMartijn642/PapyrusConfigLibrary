package com.supermartijn642.papyrus.core.types;

import com.supermartijn642.papyrus.core.PapyrusCore;
import com.supermartijn642.papyrus.core.PapyrusPlatform;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;

/**
 * Finds registries for the checks that need them. Never throws: without a registry the checks are skipped.
 */
final class RegistryLookup {

    private RegistryLookup(){
    }

    /**
     * Whether the registries of a running server or connected client are available, so tags and data-driven registries
     * can be checked.
     */
    static boolean hasAccess(){
        PapyrusPlatform platform = PapyrusCore.getPlatform();
        return platform != null && platform.getRegistryAccess() != null;
    }

    /**
     * The registry from the running game's registry access, else the built-in registry. Null when neither has it.
     */
    static <T> Registry<T> find(ResourceKey<? extends Registry<T>> key){
        try{
            PapyrusPlatform platform = PapyrusCore.getPlatform();
            RegistryAccess access = platform == null ? null : platform.getRegistryAccess();
            if(access != null){
                Registry<T> registry = access.lookup(key).orElse(null);
                if(registry != null)
                    return registry;
            }
            return findBuiltIn(key);
        }catch(Exception | LinkageError e){
            return null;
        }
    }

    private static <T> Registry<T> findBuiltIn(ResourceKey<? extends Registry<T>> key){
        ResourceLocation id = key.location();
        Registry<?> registry = BuiltInRegistries.REGISTRY.getValue(id);
        //noinspection unchecked
        return (Registry<T>)registry;
    }
}
