package com.supermartijn642.papyrus.core.screen.editor;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.Layouts;
import com.supermartijn642.papyrus.api.screen.editor.EditorContext;
import com.supermartijn642.papyrus.core.screen.widget.Label;
import com.supermartijn642.papyrus.core.screen.widget.TextField;
import com.supermartijn642.papyrus.core.screen.widget.Theme;

import java.util.List;

/**
 * Two text fields for a value of two numbers, such as a range ({@code 1..5}) or a size ({@code 3x9}). The fields join into
 * the type's text form and go through its {@code parseText}.
 */
public class PairEditor<T> extends EditorWidget<T> {

    private final String separator;
    private final TextField first;
    private final TextField second;
    private int focused;
    private List<Message> shownProblems = List.of();

    /**
     * @param separator the text between the two numbers in the type's text form
     */
    public PairEditor(EditorContext<T> editContext, String separator, Message firstHint, Message secondHint){
        super(editContext, Layouts.row(Theme.GAP, 1, 0, 1));
        this.separator = separator;
        this.first = this.add(new TextField(firstHint));
        this.add(new Label(Message.literal(separator)));
        this.second = this.add(new TextField(secondHint));
        for(TextField field : List.of(this.first, this.second)){
            field.responder(text -> this.typed());
            field.focusListener(this::focusChanged);
            field.setEditable(editContext.isEditable());
        }
        this.showValue(editContext.getValue());
    }

    TextField firstField(){
        return this.first;
    }

    /**
     * Whether the fields are in use or have something to correct.
     */
    boolean needsShowing(){
        return this.focused > 0 || this.editContext.getInvalidText() != null || !this.editContext.getProblems().isEmpty();
    }

    /**
     * Called when Enter is pressed in one of the fields.
     */
    void submitListener(Runnable listener){
        this.first.submitListener(listener);
        this.second.submitListener(listener);
    }

    private void focusChanged(boolean gained){
        this.focused += gained ? 1 : -1;
        this.groupWhile(this.focused > 0);
    }

    private String joined(){
        return this.first.getText().trim() + this.separator + this.second.getText().trim();
    }

    private void typed(){
        String text = this.joined();
        TextParsing.Result<T> result = TextParsing.tryParse(this.editContext.getType(), text);
        if(!result.isValid()){
            this.mark(true, List.of(result.problem()));
            this.editContext.setInvalid(text, List.of(result.problem()));
            return;
        }
        this.editContext.setValue(result.value());
        List<Message> problems = this.editContext.getProblems();
        this.mark(!problems.isEmpty(), problems);
    }

    /**
     * Edits of other values can change this value's problems through checks over several values.
     */
    @Override
    public void render(DrawContext context, int mouseX, int mouseY){
        if(!this.editContext.getProblems().equals(this.shownProblems))
            this.mark(!this.editContext.getProblems().isEmpty(), this.editContext.getProblems());
        super.render(context, mouseX, mouseY);
    }

    private void mark(boolean invalid, List<Message> problems){
        this.shownProblems = problems;
        this.first.setInvalid(invalid);
        this.second.setInvalid(invalid);
    }

    @Override
    public void showValue(T value){
        String invalid = this.editContext.getInvalidText();
        if(invalid != null){
            this.setTexts(invalid);
            this.mark(true, this.editContext.getProblems());
            return;
        }
        if(!this.showsValue(value))
            this.setTexts(this.editContext.getType().toText(value));
        List<Message> problems = this.editContext.getProblems();
        this.mark(!problems.isEmpty(), problems);
    }

    private void setTexts(String text){
        int index = text.indexOf(this.separator);
        this.first.setText(index < 0 ? text : text.substring(0, index));
        this.second.setText(index < 0 ? "" : text.substring(index + this.separator.length()));
    }

    private boolean showsValue(T value){
        TextParsing.Result<T> result = TextParsing.tryParse(this.editContext.getType(), this.joined());
        return result.isValid() && this.editContext.getType().areEqual(result.value(), value);
    }
}
