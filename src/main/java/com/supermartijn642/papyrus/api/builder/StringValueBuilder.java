package com.supermartijn642.papyrus.api.builder;

import com.supermartijn642.papyrus.api.Message;

public interface StringValueBuilder extends ValueBuilder<String,StringValueBuilder> {

    /**
     * The smallest and largest allowed length in characters, both included.
     */
    StringValueBuilder length(int min, int max);

    StringValueBuilder maxLength(int max);

    /**
     * A regular expression the whole string must match, with a message that says what's allowed.
     */
    StringValueBuilder pattern(String regex, Message description);
}
