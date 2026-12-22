package com.supermartijn642.papyrus.core.screen.model;

/**
 * A value that matches a search.
 *
 * @param field          the best field that matched
 * @param score          higher is better: an exact name match first, then a name prefix, a word prefix, then the rest
 * @param hiddenAdvanced whether the value is advanced while the Advanced toggle is off; the page counts these but
 *                       doesn't show them
 */
public record SearchResult(ValueEdit<?> edit, Field field, int score, boolean hiddenAdvanced) {

    public enum Field {
        NAME, KEY, DESCRIPTION, SECTION, VALUE
    }
}
