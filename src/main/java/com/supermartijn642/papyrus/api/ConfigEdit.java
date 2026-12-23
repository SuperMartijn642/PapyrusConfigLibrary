package com.supermartijn642.papyrus.api;

/**
 * Sets several values together, such as when a mod's own screen resets a section. Made with {@link Papyrus#edit()}:
 * <pre>{@code
 * EditResult result = Papyrus.edit().set(MyConfig.RADIUS, 4).reset(MyConfig.COLOUR).apply();
 * }</pre>
 * The values are checked together, the config's change listeners are called once, and the file is written once. Nothing
 * changes until {@link #apply}. See {@link ConfigValue#set} for when values take effect and are saved.
 */
public interface ConfigEdit {

    /**
     * Sets the value to the new value when the edit is applied.
     */
    <T> ConfigEdit set(ConfigValue<T> value, T newValue);

    /**
     * Sets the value to its default ({@link ConfigValue#getDefault()}) when the edit is applied.
     */
    ConfigEdit reset(ConfigValue<?> value);

    /**
     * Applies and saves the values. When one of them is refused, none of them changes.
     * <p>
     * Client values and values of common and server configs belong to different threads in singleplayer, so an edit with
     * both applies them as two edits after checking all values. A config file that can't be read then only stops the
     * values of its own part.
     */
    EditResult apply();
}
