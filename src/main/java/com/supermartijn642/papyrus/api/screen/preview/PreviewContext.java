package com.supermartijn642.papyrus.api.screen.preview;

import com.supermartijn642.papyrus.api.ConfigValue;
import com.supermartijn642.papyrus.api.condition.Values;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;

/**
 * What a preview shows: the config's values as edited in the screen. Read them while drawing rather than once, so the
 * preview follows a slider while it moves.
 */
public interface PreviewContext extends Values {

    /**
     * The value as edited, unsaved changes included.
     */
    @Override
    <V> V get(ConfigValue<V> value);

    /**
     * The registry, or null when it isn't available: world registries and tags only exist with a world.
     */
    <R> Registry<R> getRegistry(ResourceKey<? extends Registry<R>> registry);

    /**
     * Whether the player is in a world. Entities can only be drawn in one.
     */
    boolean isWorldLoaded();

    /**
     * Whether tags have their entries. Without that, on the title screen, a filter with tags can't be tested, see
     * {@link com.supermartijn642.papyrus.api.value.Filter#tryTest(Object)}.
     */
    default boolean areTagsKnown(){
        return this.isWorldLoaded();
    }

    /**
     * The setting the player is on, or null when they are on none. A section's preview can use it to show what belongs
     * to that setting.
     */
    default ConfigValue<?> getSelected(){
        return null;
    }
}
