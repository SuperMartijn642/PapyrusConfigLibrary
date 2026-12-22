package com.supermartijn642.papyrus.api.screen.editor;

import com.supermartijn642.papyrus.api.screen.Widget;

/**
 * The widget that edits a value in its row. It reports edits to its {@link EditorContext} and shows values it's given
 * through {@link #showValue(Object)}.
 *
 * @param <T> the type of the value
 */
public interface ValueEditor<T> extends Widget {

    /**
     * Shows the value without reporting an edit: after undo, redo or a reset, or when the value changed elsewhere.
     */
    void showValue(T value);

    /**
     * Wide editors (lists, filters) take the full row width below the value's name instead of the column beside it.
     */
    default boolean isWide(){
        return false;
    }
}
