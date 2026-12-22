package com.supermartijn642.papyrus.api;

import java.util.List;

/**
 * The values of one config that changed in one apply, and why.
 */
public interface ConfigChanges {

    ChangeCause getCause();

    /**
     * Every changed value, in the order the values were added to the config. Never empty.
     */
    List<ValueChange<?>> getChanges();

    /**
     * Whether the value is among the changes.
     */
    boolean contains(ConfigValue<?> value);

    /**
     * The change of the value, or null when it didn't change.
     */
    <T> ValueChange<T> get(ConfigValue<T> value);

    /**
     * One value's change.
     */
    record ValueChange<T>(ConfigValue<T> value, T oldValue, T newValue) {
    }
}
