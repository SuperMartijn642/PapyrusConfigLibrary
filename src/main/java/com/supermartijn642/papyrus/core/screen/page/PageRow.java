package com.supermartijn642.papyrus.core.screen.page;

import java.util.Locale;

/**
 * One row of the config screen's value list, before it becomes a widget.
 *
 * @param depth   how deep the row is indented: 0 for the tab's top level
 * @param section the section of a section header, a "Not available" group or a table; else null
 * @param value   the value of a value row; else null
 * @param count   the number of values in a group, or of hidden advanced matches for the hint; else 0
 */
public record PageRow<S,V>(Kind kind, int depth, S section, V value, int count) {

    public enum Kind {
        /**
         * A section's header with its name, counts and reset button.
         */
        SECTION,
        VALUE,
        /**
         * The collapsed group of values whose condition is false, at the end of their section.
         */
        NOT_AVAILABLE,
        /**
         * A table category shown as one table.
         */
        TABLE,
        /**
         * The "Set on the server" group at the end of the tab.
         */
        SERVER_ONLY,
        SERVER_ONLY_VALUE,
        /**
         * "N more in advanced" while searching with Advanced off.
         */
        ADVANCED_HINT,
        /**
         * Nothing to show: no matches, or nothing changed under Changed only.
         */
        EMPTY;

        public String getName(){
            return this.name().toLowerCase(Locale.ROOT);
        }
    }

    public static <S,V> PageRow<S,V> section(S section, int depth){
        return new PageRow<>(Kind.SECTION, depth, section, null, 0);
    }

    public static <S,V> PageRow<S,V> value(V value, int depth){
        return new PageRow<>(Kind.VALUE, depth, null, value, 0);
    }

    public static <S,V> PageRow<S,V> notAvailable(S section, int depth, int count){
        return new PageRow<>(Kind.NOT_AVAILABLE, depth, section, null, count);
    }

    public static <S,V> PageRow<S,V> table(S section, int depth){
        return new PageRow<>(Kind.TABLE, depth, section, null, 0);
    }

    public static <S,V> PageRow<S,V> serverOnly(int count){
        return new PageRow<>(Kind.SERVER_ONLY, 0, null, null, count);
    }

    public static <S,V> PageRow<S,V> serverOnlyValue(V value){
        return new PageRow<>(Kind.SERVER_ONLY_VALUE, 1, null, value, 0);
    }

    public static <S,V> PageRow<S,V> advancedHint(int count){
        return new PageRow<>(Kind.ADVANCED_HINT, 0, null, null, count);
    }

    public static <S,V> PageRow<S,V> empty(){
        return new PageRow<>(Kind.EMPTY, 0, null, null, 0);
    }
}
