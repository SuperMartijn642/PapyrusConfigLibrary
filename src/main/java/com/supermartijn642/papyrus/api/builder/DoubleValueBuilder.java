package com.supermartijn642.papyrus.api.builder;

public interface DoubleValueBuilder extends ValueBuilder<Double,DoubleValueBuilder> {

    /**
     * The smallest and largest allowed values, both included. Values outside are clamped.
     */
    DoubleValueBuilder range(double min, double max);

    DoubleValueBuilder defaultValue(double value);
}
