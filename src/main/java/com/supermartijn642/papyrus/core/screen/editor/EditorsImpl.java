package com.supermartijn642.papyrus.core.screen.editor;

import com.supermartijn642.papyrus.api.screen.editor.Choice;
import com.supermartijn642.papyrus.api.screen.editor.EditorFactory;

import java.util.Collection;
import java.util.List;
import java.util.function.Supplier;

/**
 * The implementations behind {@link com.supermartijn642.papyrus.api.screen.editor.Editors}.
 */
public final class EditorsImpl {

    private EditorsImpl(){
    }

    public static <T> EditorFactory<T> text(){
        return TextEditor::new;
    }

    public static <T> EditorFactory<T> cycle(List<Choice<T>> choices){
        List<Choice<T>> copy = List.copyOf(choices);
        return context -> new ChoiceEditor<>(context, copy);
    }

    public static <T> EditorFactory<T> picker(Supplier<? extends Collection<Choice<T>>> choices){
        return context -> new PickerEditor<>(context, choices);
    }

    /**
     * An editor for lists of the element type, with the given editor for each entry. Types that aren't lists are edited as
     * text.
     */
    public static <E> EditorFactory<List<E>> list(EditorFactory<E> elementEditor){
        return context -> BuiltinEditors.listEditorWith(context, elementEditor);
    }
}
