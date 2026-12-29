package com.supermartijn642.papyrus.api.builder;

import com.supermartijn642.papyrus.api.Message;

public interface DoubleValueBuilder extends ValueBuilder<Double,DoubleValueBuilder> {

    /**
     * The smallest and largest allowed values, both included. Values outside are clamped.
     */
    DoubleValueBuilder range(double min, double max);

    DoubleValueBuilder defaultValue(double value);

    /**
     * A value with a meaning of its own, such as -1 for no limit. It may be at the end of the range or outside it. The
     * screen offers it as a separate choice with the label, next to the control for the normal values. Files, commands
     * and synced values hold the number. Calling this again replaces it.
     */
    DoubleValueBuilder specialValue(double value, Message label);
}
