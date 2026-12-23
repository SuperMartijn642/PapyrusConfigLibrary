package com.supermartijn642.papyrus.core.screen;

import com.supermartijn642.papyrus.api.ScreenSettings;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The screen settings of each mod, kept for its config screen.
 */
public final class ScreenSettingsImpl implements ScreenSettings {

    private static final Map<String,ScreenSettingsImpl> SETTINGS = new ConcurrentHashMap<>();

    private final String modid;
    private volatile ResourceLocation icon, background;

    private ScreenSettingsImpl(String modid){
        this.modid = modid;
    }

    public static ScreenSettingsImpl get(String modid){
        if(modid == null || modid.isEmpty())
            throw new IllegalArgumentException("Mod id must not be empty!");
        return SETTINGS.computeIfAbsent(modid, ScreenSettingsImpl::new);
    }

    /**
     * The settings of the mod, or null when it set none.
     */
    public static ScreenSettingsImpl find(String modid){
        return SETTINGS.get(modid);
    }

    @Override
    public ScreenSettings icon(ResourceLocation texture){
        this.icon = Objects.requireNonNull(texture);
        return this;
    }

    @Override
    public ScreenSettings background(ResourceLocation texture){
        this.background = Objects.requireNonNull(texture);
        return this;
    }

    public String getModid(){
        return this.modid;
    }

    /**
     * The icon texture, or null.
     */
    public ResourceLocation getIcon(){
        return this.icon;
    }

    /**
     * The background texture, or null.
     */
    public ResourceLocation getBackground(){
        return this.background;
    }
}
