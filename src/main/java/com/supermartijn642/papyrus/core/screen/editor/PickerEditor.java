package com.supermartijn642.papyrus.core.screen.editor;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.Layouts;
import com.supermartijn642.papyrus.api.screen.ScreenContext;
import com.supermartijn642.papyrus.api.screen.editor.Choice;
import com.supermartijn642.papyrus.api.screen.editor.EditorContext;
import com.supermartijn642.papyrus.core.screen.widget.IconButton;
import com.supermartijn642.papyrus.core.screen.widget.Theme;

import java.util.Collection;
import java.util.function.Supplier;

/**
 * A text field with a button that opens a searchable list of choices. The text field stays, so values that aren't in the
 * list (an id of a mod that isn't installed) can still be typed.
 */
public class PickerEditor<T> extends EditorWidget<T> {

    private static final int MAXIMUM_WIDTH = 150;

    private final TextEditor<T> text;
    private final ChoiceDialog<T> dialog;

    public PickerEditor(EditorContext<T> editContext, Supplier<? extends Collection<Choice<T>>> choices){
        super(editContext, Layouts.row(Theme.GAP, 1, 0));
        this.dialog = new ChoiceDialog<>(editContext.getName(), choices, false, this::pick);
        this.text = this.add(new TextEditor<>(editContext));
        IconButton button = this.add(new IconButton(Theme.ICON_SEARCH,
            Message.translatable("papyrus.editor.picker.open", "Pick from a list"), this::open));
        button.setEnabled(editContext.isEditable());
    }

    private void open(){
        ScreenContext screen = this.getContext();
        if(screen != null)
            this.dialog.open(screen, this.editContext.getValue());
    }

    private void pick(T value){
        this.editContext.setValue(value);
        this.text.showValue(value);
    }

    @Override
    public int getPreferredWidth(){
        return Math.min(MAXIMUM_WIDTH, super.getPreferredWidth());
    }

    @Override
    public void showValue(T value){
        this.text.showValue(value);
    }

    @Override
    public void detach(){
        this.dialog.close();
        super.detach();
    }
}
