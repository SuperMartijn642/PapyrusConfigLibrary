package com.supermartijn642.papyrus.api.screen.editor;

import com.supermartijn642.papyrus.core.screen.editor.EditorsImpl;

import java.util.Collection;
import java.util.List;
import java.util.function.Supplier;

/**
 * Editors from parts, for custom value types that want something other than the default (see
 * {@link com.supermartijn642.papyrus.api.type.ValueType#getEditor()}).
 */
public final class Editors {

    private Editors(){
    }

    /**
     * A text field that reads the value with the type's {@code parseText} and shows it with {@code toText}. Text that
     * doesn't parse shows in red with the reason. The editor every type gets when it names none.
     */
    public static <T> EditorFactory<T> text(){
        return EditorsImpl.text();
    }

    /**
     * A button that cycles through a few choices; Shift goes back.
     */
    public static <T> EditorFactory<T> cycle(List<Choice<T>> choices){
        return EditorsImpl.cycle(choices);
    }

    /**
     * A button that opens a searchable list of choices with icons, for long lists. The choices are asked for each time
     * the picker opens. Values that aren't among the choices can still be typed in.
     */
    public static <T> EditorFactory<T> picker(Supplier<? extends Collection<Choice<T>>> choices){
        return EditorsImpl.picker(choices);
    }

    /**
     * The list editor, with each entry edited by the element editor: add, remove, reorder by dragging or with the
     * keyboard, and paste text separated by commas or lines to add one entry per item.
     */
    public static <E> EditorFactory<List<E>> list(EditorFactory<E> elementEditor){
        return EditorsImpl.list(elementEditor);
    }
}
