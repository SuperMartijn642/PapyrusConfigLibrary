package com.supermartijn642.papyrus.core.screen.editor;

import com.supermartijn642.papyrus.api.screen.Layouts;
import com.supermartijn642.papyrus.api.screen.editor.Choice;
import com.supermartijn642.papyrus.api.screen.editor.EditorContext;
import com.supermartijn642.papyrus.api.screen.editor.EditorFactory;
import com.supermartijn642.papyrus.core.screen.widget.Theme;
import com.supermartijn642.papyrus.core.types.ListType;
import com.supermartijn642.papyrus.core.types.Texts;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Supplier;

/**
 * Edits a list: one row per entry, which can be dragged to another place or removed, and a field to add entries by typing
 * or pasting several at once.
 */
public class ListEditor<E> extends EditorWidget<List<E>> {

    private final EntryList<E> list;

    /**
     * @param suggestions the choices for the pick button beside the add field, or null for no button
     */
    public ListEditor(EditorContext<List<E>> editContext, ListType<E> listType, EditorFactory<E> elementEditor,
                      Supplier<? extends Collection<Choice<E>>> suggestions){
        super(editContext, Layouts.column(Theme.GAP));
        this.list = this.add(new EntryList<>(editContext, listType.getElementType(), suggestions, elementEditor::create,
            listType.getMaxSize(), this::commit));
        this.list.setValues(editContext.getValue());
    }

    private void commit(){
        if(this.list.isInvalid()){
            List<String> texts = new ArrayList<>();
            for(String text : this.list.getTexts())
                texts.add(Texts.quoteIfNeeded(text));
            String text = "[" + String.join(", ", texts) + "]";
            this.editContext.setInvalid(text, this.list.getProblems(), new Snapshot<>(this.list.captureRows()));
            return;
        }
        this.editContext.setValue(List.copyOf(this.list.getValues()));
    }

    @Override
    public void showValue(List<E> value){
        if(this.editContext.getInvalidText() == null){
            this.list.setValues(value);
            return;
        }
        // After undo or redo into an invalid state the rows come back as they were, the invalid ones as typed
        if(this.editContext.getInvalidSnapshot() instanceof Snapshot<?> snapshot){
            //noinspection unchecked
            this.list.restoreRows(((Snapshot<E>)snapshot).rows());
        }
    }

    private record Snapshot<E>(List<ChildContext.State<E>> rows) {
    }

    @Override
    public boolean isWide(){
        return true;
    }
}
