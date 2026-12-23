package com.supermartijn642.papyrus.api.builder;

public interface FloatValueBuilder extends ValueBuilder<Float,FloatValueBuilder> {

    /**
     * The smallest and largest allowed values, both included. Values outside are clamped.
     */
    FloatValueBuilder range(float min, float max);

    FloatValueBuilder defaultValue(float value);
}
