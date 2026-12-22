package com.supermartijn642.papyrus.core.screen.editor;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.ScreenContext;
import com.supermartijn642.papyrus.api.screen.editor.Choice;
import com.supermartijn642.papyrus.api.screen.editor.EditorContext;
import com.supermartijn642.papyrus.core.screen.widget.CycleButton;
import com.supermartijn642.papyrus.core.screen.widget.SegmentedChoice;

import java.util.List;

/**
 * The editor for one of a few choices, such as the constants of an enum. Few and short choices stand next to each other,
 * few long ones get a button that cycles, and many get a button that opens a searchable list.
 */
public class ChoiceEditor<T> extends EditorWidget<T> {

    private static final int MAXIMUM_SEGMENTED_WIDTH = 170;

    private final List<Choice<T>> choices;
    private SegmentedChoice<T> segmented;
    private CycleButton<T> button;
    private ChoiceDialog<T> dialog;
    private T value;

    public ChoiceEditor(EditorContext<T> editContext, List<Choice<T>> choices){
        this(editContext, choices, false);
    }

    /**
     * @param compact whether there's little room, as in a table cell
     */
    ChoiceEditor(EditorContext<T> editContext, List<Choice<T>> choices, boolean compact){
        super(editContext);
        this.choices = List.copyOf(choices);
        this.value = editContext.getValue();
        if(this.choices.size() > BuiltinEditors.MAX_CYCLE_CONSTANTS){
            this.dialog = new ChoiceDialog<>(editContext.getName(), () -> this.choices, false, this::select);
            this.add(new PickerButton<>(this.choices, this::chosen, this::openList, this::step))
                .setEnabled(editContext.isEditable());
        }else if(compact || this.choices.stream().anyMatch(choice -> choice.icon() != null))
            this.addCycleButton();
        else{
            this.segmented = this.add(new SegmentedChoice<>(this.choices.stream().map(Choice::value).toList(), this::nameOf,
                this.value, this::select));
            this.segmented.setEnabled(editContext.isEditable());
        }
    }

    private void addCycleButton(){
        this.button = this.add(new CycleButton<>(this.choices, this.value, this::select));
        this.button.setEnabled(this.editContext.isEditable());
    }

    @Override
    public void attach(ScreenContext context){
        super.attach(context);
        // Whether the names fit next to each other is only known with the game's font
        if(this.segmented != null && this.segmented.getPreferredWidth() > MAXIMUM_SEGMENTED_WIDTH){
            this.remove(this.segmented);
            this.segmented = null;
            this.addCycleButton();
        }
    }

    private int indexOf(T value){
        for(int i = 0; i < this.choices.size(); i++){
            if(this.choices.get(i).value().equals(value))
                return i;
        }
        return -1;
    }

    private Choice<T> chosen(){
        String invalid = this.editContext.getInvalidText();
        int index = this.indexOf(this.value);
        if(invalid == null && index >= 0)
            return this.choices.get(index);
        return new Choice<>(this.value, Message.literal(invalid != null ? invalid : this.editContext.getType().toText(this.value)));
    }

    private Message nameOf(T value){
        int index = this.indexOf(value);
        return index >= 0 ? this.choices.get(index).name() : Message.literal(this.editContext.getType().toText(value));
    }

    private void select(T value){
        this.value = value;
        this.editContext.setValue(value);
    }

    private void step(int direction){
        if(this.choices.isEmpty())
            return;
        int index = this.indexOf(this.value);
        int next = index < 0 ? (direction > 0 ? 0 : this.choices.size() - 1) : Math.floorMod(index + direction, this.choices.size());
        this.select(this.choices.get(next).value());
    }

    private void openList(){
        ScreenContext screen = this.getContext();
        if(screen != null)
            this.dialog.open(screen, this.value);
    }

    @Override
    public void showValue(T value){
        this.value = value;
        if(this.segmented != null)
            this.segmented.setValue(value);
        if(this.button != null)
            this.button.setValue(value);
    }

    @Override
    public void detach(){
        if(this.dialog != null)
            this.dialog.close();
        super.detach();
    }
}
