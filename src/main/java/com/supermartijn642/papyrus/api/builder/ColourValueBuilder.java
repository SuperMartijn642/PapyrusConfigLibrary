package com.supermartijn642.papyrus.api.builder;

/**
 * A colour as an ARGB integer, written as {@code "#RRGGBB"} (or {@code "#AARRGGBB"} with alpha). Without alpha the
 * value's alpha is always 255.
 */
public interface ColourValueBuilder extends ValueBuilder<Integer,ColourValueBuilder> {

    /**
     * Lets the colour have transparency.
     */
    ColourValueBuilder withAlpha();
}
