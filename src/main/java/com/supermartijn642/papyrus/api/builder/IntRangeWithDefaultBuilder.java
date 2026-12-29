package com.supermartijn642.papyrus.api.builder;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.value.IntRangeWithDefault;

public interface IntRangeWithDefaultBuilder extends ValueBuilder<IntRangeWithDefault,IntRangeWithDefaultBuilder> {

    /**
     * What the default is called in the screen, such as "Usual size", shown as "3 to 11, Usual size: 8". Without a name
     * it reads "3 to 11, starts at 8".
     */
    IntRangeWithDefaultBuilder defaultName(Message name);
}
