package com.supermartijn642.papyrus.core.legacy;

/**
 * Entry point for the compatibility mod.
 */
public final class LegacySupport {

    private LegacySupport(){
    }

    /**
     * A builder that names and places files the way 1.1.x did for the same arguments.
     *
     * @param name               the file name 1.1.x got, or null for the mod id
     * @param createSubDirectory whether 1.1.x put the files in a {@code config/<modid>/} folder
     * @param json               whether the files are JSON instead of TOML
     */
    public static LegacyConfigBuilder builder(String modid, String name, boolean createSubDirectory, boolean json){
        return new LegacyConfigBuilderImpl(modid, name, createSubDirectory, json);
    }
}
