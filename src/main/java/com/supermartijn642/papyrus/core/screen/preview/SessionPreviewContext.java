package com.supermartijn642.papyrus.core.screen.preview;

import com.supermartijn642.papyrus.api.ConfigValue;
import com.supermartijn642.papyrus.api.screen.preview.PreviewContext;
import com.supermartijn642.papyrus.core.screen.ScreenPlatform;
import com.supermartijn642.papyrus.core.screen.WorldState;
import com.supermartijn642.papyrus.core.screen.model.EditSession;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;

import java.util.function.Supplier;

/**
 * What the preview of a section can read: the values as edited on the screen.
 */
public class SessionPreviewContext implements PreviewContext {

    private final EditSession session;
    private final Supplier<ConfigValue<?>> selected;

    /**
     * @param selected the setting the player is on, or null
     */
    public SessionPreviewContext(EditSession session, Supplier<ConfigValue<?>> selected){
        this.session = session;
        this.selected = selected;
    }

    @Override
    public ConfigValue<?> getSelected(){
        return this.selected.get();
    }

    @Override
    public <V> V get(ConfigValue<V> value){
        return this.session.getValues().get(value);
    }

    @Override
    public <R> Registry<R> getRegistry(ResourceKey<? extends Registry<R>> registry){
        ScreenPlatform platform = this.session.getPlatform();
        return platform == null ? null : platform.getRegistry(registry);
    }

    @Override
    public boolean isWorldLoaded(){
        return this.session.getWorldState() != WorldState.NONE;
    }
}
