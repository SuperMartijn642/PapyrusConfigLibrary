package com.supermartijn642.papyrus.core.format;

import com.supermartijn642.papyrus.api.element.ConfigTable;

/**
 * A file format configs are read from and written to.
 */
public interface ConfigFormat {

    /**
     * The file extension without the dot: {@code toml} or {@code json}.
     */
    String getExtension();

    /**
     * Parses a whole file. Tables written as {@code [header]} come back as sections, inline tables as inline tables.
     *
     * @throws ConfigParseException when the text isn't valid, with the line and column
     */
    ConfigTable read(String text) throws ConfigParseException;

    /**
     * Writes a whole file: the header (lines separated by '\n', each written as a comment; may be null), then the
     * table with the comments it holds.
     */
    String write(ConfigTable table, String header);
}
