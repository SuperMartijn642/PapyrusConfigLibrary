package com.supermartijn642.papyrus.api.screen;

import com.supermartijn642.papyrus.api.Message;

import java.util.List;

/**
 * Measures and translates text with the game's font and language, for layout outside of drawing.
 */
public interface TextMetrics {

    int width(String text);

    int width(Message message);

    /**
     * The height of one line of text, including spacing.
     */
    int lineHeight();

    /**
     * The message in the player's language, or its English fallback when the key has no translation.
     */
    String translate(Message message);

    /**
     * Splits the text into lines no wider than the width, breaking at spaces where possible.
     */
    List<String> wrap(String text, int width);

    /**
     * The text cut to fit the width, ending in an ellipsis when it was cut.
     */
    String shorten(String text, int width);
}
