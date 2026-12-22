package com.supermartijn642.papyrus.api.type;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.element.ConfigElement;
import com.supermartijn642.papyrus.api.screen.editor.EditorFactory;
import com.supermartijn642.papyrus.api.screen.editor.Editors;
import com.supermartijn642.papyrus.api.screen.preview.PreviewFactory;
import com.supermartijn642.papyrus.api.screen.preview.ValuePreviewContext;

import java.util.List;
import java.util.Objects;

/**
 * Describes one kind of config value: how it's stored in files, sent over the network, checked and shown as text. The
 * built-in types ({@link ValueTypes}) use this API too. Values of a type are treated as immutable.
 * <p>
 * The config screen edits a value with the type's {@link #getEditor()} and can show it with its {@link #getPreview()}.
 *
 * @param <T> the Java type of the values
 */
public interface ValueType<T> {

    /**
     * A stable id such as {@code papyrus:int} or {@code mymod:cost}. Parameters (ranges, element types) aren't part of
     * it.
     */
    String getId();

    /**
     * The file form of the value. The same element tree is written as TOML or JSON.
     */
    ConfigElement write(T value);

    /**
     * Reads a value from its file form.
     *
     * @throws InvalidValueException when the element can't be read as a value of this type
     */
    T read(ConfigElement element) throws InvalidValueException;

    void encode(T value, PapyrusBuffer buffer);

    /**
     * @throws InvalidValueException or {@link IllegalStateException} when the data is malformed
     */
    T decode(PapyrusBuffer buffer) throws InvalidValueException;

    /**
     * Checks a value that was read or entered: ranges, lengths, sizes. An empty list means the value is fine.
     */
    default List<Message> validate(T value){
        return List.of();
    }

    /**
     * Turns an invalid value into the nearest valid one, for example by clamping a number to its range. Returns null
     * when the value can't be corrected; then the default is used.
     */
    default T correct(T value){
        return null;
    }

    /**
     * Checks that need the game's registries, such as whether an id exists. Called once registries are loaded. The
     * problems are logged as warnings and never reset the value (an id of a mod that isn't installed stays).
     */
    default List<Message> checkLoaded(T value){
        return List.of();
    }

    /**
     * The value as text, as shown in the screen and accepted by commands.
     */
    String toText(T value);

    /**
     * Parses text as written by {@link #toText(Object)}.
     *
     * @throws InvalidValueException when the text isn't a valid value
     */
    T parseText(String text) throws InvalidValueException;

    /**
     * A short description of the allowed values for the file comment, such as "Range: 1 to 6". Null when there is
     * nothing to say beyond the type.
     */
    default String getHint(){
        return null;
    }

    default boolean areEqual(T a, T b){
        return Objects.equals(a, b);
    }

    /**
     * The editor for values of this type in the config screen, or null for the default: the built-in types have their
     * own, compound types edit each field, and other types get a text field using {@link #toText(Object)} and
     * {@link #parseText(String)}. See {@link Editors} for editors from parts. Only called on the client.
     */
    default EditorFactory<T> getEditor(){
        return null;
    }

    /**
     * The preview for values of this type in the config screen, or null for the default: the built-in item, block,
     * entity, tag, filter and colour types have one, other types none. A value's own preview goes first. Only called on
     * the client.
     */
    default PreviewFactory<? super ValuePreviewContext<T>> getPreview(){
        return null;
    }
}
