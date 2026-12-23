package com.supermartijn642.papyrus.api.builder;

public interface LongValueBuilder extends ValueBuilder<Long,LongValueBuilder> {

    /**
     * The smallest and largest allowed values, both included. Values outside are clamped.
     */
    LongValueBuilder range(long min, long max);

    LongValueBuilder defaultValue(long value);
}
