package com.supermartijn642.papyrus.api.builder;

import com.supermartijn642.papyrus.api.type.ValueType;

import java.util.Optional;

/**
 * The old values in a config file, for {@link ValueBuilder#migrateFromKeys}. A key with dots is a full path, one without is
 * next to the value being built.
 */
public interface OldValues {

    /**
     * Whether the file has something at the key, readable or not.
     */
    boolean has(String oldKey);

    /**
     * The old value read with its old type, corrected as that type does it. Empty when the file doesn't have it or it
     * can't be read, which is logged.
     */
    <O> Optional<O> get(String oldKey, ValueType<O> type);

    /**
     * Like {@link #get(String, ValueType)}, with a value to take when the old one is missing or can't be read.
     */
    default <O> O get(String oldKey, ValueType<O> type, O fallback){
        return this.get(oldKey, type).orElse(fallback);
    }
}
