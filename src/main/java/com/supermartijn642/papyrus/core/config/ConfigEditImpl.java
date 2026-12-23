package com.supermartijn642.papyrus.core.config;

import com.supermartijn642.papyrus.api.ConfigEdit;
import com.supermartijn642.papyrus.api.ConfigValue;
import com.supermartijn642.papyrus.api.EditResult;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

public class ConfigEditImpl implements ConfigEdit {

    /**
     * The new values, null for the default.
     */
    private final Map<ValueImpl<?,?>,Object> newValues = new LinkedHashMap<>();

    @Override
    public <T> ConfigEdit set(ConfigValue<T> value, T newValue){
        this.newValues.put(cast(value), Objects.requireNonNull(newValue, "The new value can't be null, use reset for the default!"));
        return this;
    }

    @Override
    public ConfigEdit reset(ConfigValue<?> value){
        this.newValues.put(cast(value), null);
        return this;
    }

    @Override
    public EditResult apply(){
        return CodeEdits.apply(this.newValues);
    }

    private static ValueImpl<?,?> cast(ConfigValue<?> value){
        return (ValueImpl<?,?>)Objects.requireNonNull(value, "The config value can't be null!");
    }
}
