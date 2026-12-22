package com.supermartijn642.papyrus.api;

/**
 * Called once per apply with every value of a config whose value in effect changed, see
 * {@link com.supermartijn642.papyrus.api.builder.ConfigBuilder#onChange(ConfigChangeListener)}.
 * <p>
 * Runs on the main thread of the side the values belong to, after the listeners of the single values and before the
 * reload actions.
 */
@FunctionalInterface
public interface ConfigChangeListener {

    void onChange(ConfigChanges changes);
}
