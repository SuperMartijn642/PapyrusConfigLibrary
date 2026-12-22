package com.supermartijn642.papyrus.api.screen.editor;

/**
 * Creates the editor for a value of a type; see {@link com.supermartijn642.papyrus.api.type.ValueType#getEditor()}.
 * Called once per row each time the screen builds its rows.
 *
 * @param <T> the type of the value
 */
@FunctionalInterface
public interface EditorFactory<T> {

    ValueEditor<T> create(EditorContext<T> context);
}
