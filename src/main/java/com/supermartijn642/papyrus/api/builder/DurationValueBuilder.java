package com.supermartijn642.papyrus.api.builder;

/**
 * A duration, written with a unit such as {@code "5s"}, {@code "100t"} or {@code "7d"}. The value is a number of the
 * builder's unit (ticks or milliseconds).
 */
public interface DurationValueBuilder extends ValueBuilder<Long,DurationValueBuilder> {

    /**
     * The shortest and longest allowed durations in the value's unit, both included. Values outside are clamped.
     */
    DurationValueBuilder range(long min, long max);

    DurationValueBuilder defaultValue(long value);
}
