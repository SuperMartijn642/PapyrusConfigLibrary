package com.supermartijn642.papyrus.api.condition;

import com.supermartijn642.papyrus.api.ConfigValue;

/**
 * A view of config values that conditions and checks read through. It may hold values that are being edited and
 * aren't saved yet, so conditions and checks must read other values through it rather than through
 * {@link ConfigValue#get()}.
 */
@FunctionalInterface
public interface Values {

    <T> T get(ConfigValue<T> value);
}
