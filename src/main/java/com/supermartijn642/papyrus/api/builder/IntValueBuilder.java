package com.supermartijn642.papyrus.api.builder;

public interface IntValueBuilder extends ValueBuilder<Integer,IntValueBuilder> {

    /**
     * The smallest and largest allowed values, both included. Values outside are clamped.
     */
    IntValueBuilder range(int min, int max);
}
