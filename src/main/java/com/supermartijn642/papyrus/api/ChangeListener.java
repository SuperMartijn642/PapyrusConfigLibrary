package com.supermartijn642.papyrus.api;

/**
 * Called after the value in effect of a {@link ConfigValue} changed.
 */
@FunctionalInterface
public interface ChangeListener<T> {

    void onChange(T oldValue, T newValue);
}
