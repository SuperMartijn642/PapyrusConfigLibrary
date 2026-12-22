package com.supermartijn642.papyrus.core.config;

import com.supermartijn642.papyrus.api.ValueLayer;

/**
 * A value to save: the new value for the value's config file, or for the open world's file.
 *
 * @param layer    {@link ValueLayer#CONFIG_FILE} or {@link ValueLayer#WORLD_FILE}
 * @param newValue for the world's file, null makes the world follow the config file again
 */
public record ScreenEdit<T>(ValueImpl<T,?> value, ValueLayer layer, T newValue) {

    /**
     * An edit of the config file.
     */
    public ScreenEdit(ValueImpl<T,?> value, T newValue){
        this(value, ValueLayer.CONFIG_FILE, newValue);
    }
}
