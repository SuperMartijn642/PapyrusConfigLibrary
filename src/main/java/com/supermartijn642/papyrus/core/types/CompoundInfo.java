package com.supermartijn642.papyrus.core.types;

import com.supermartijn642.papyrus.api.type.CompoundType;

import java.util.List;

/**
 * Implemented by the value types made with {@link CompoundType}, so editors can edit them field by field.
 */
public interface CompoundInfo<T> {

    List<CompoundType.Field<T,?>> getFields();

    /**
     * Makes a value from the field values. Throws an InvalidValueException when the values don't make a valid value.
     */
    T create(CompoundType.FieldValues values);
}
