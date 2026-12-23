package com.supermartijn642.papyrus.core.types;

import com.supermartijn642.papyrus.api.type.ValueType;

/**
 * Types for values built with the 1.1.x API, which keep 1.1.x's file forms.
 */
public final class LegacyTypes {

    private LegacyTypes(){
    }

    /**
     * Enum constants written by their exact {@code name()} (1.1.x reads them case-sensitively), read in any case.
     */
    public static <E extends Enum<E>> ValueType<E> uppercaseEnum(Class<E> enumClass){
        return new EnumType<>(enumClass, true);
    }
}
