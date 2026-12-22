package com.supermartijn642.papyrus.core.screen.editor;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.editor.EditorContext;

import java.util.List;

/**
 * A box of several lines for long strings and strings that hold line breaks.
 */
public class MultiLineEditor extends EditorWidget<String> {

    private final MultiLineField field;
    private List<Message> shownProblems = List.of();

    public MultiLineEditor(EditorContext<String> editContext){
        super(editContext);
        String hint = editContext.getType().getHint();
        this.field = this.add(new MultiLineField(Message.literal(hint == null ? "" : hint)));
        this.field.responder(this::typed);
        this.field.focusListener(this::groupWhile);
        this.field.setEditable(editContext.isEditable());
        this.showValue(editContext.getValue());
    }

    private void typed(String text){
        TextParsing.Result<String> result = TextParsing.tryParse(this.editContext.getType(), text);
        if(!result.isValid()){
            this.field.setInvalid(true);
            this.editContext.setInvalid(text, List.of(result.problem()));
            return;
        }
        this.editContext.setValue(result.value());
        this.showState();
    }

    private void showState(){
        List<Message> problems = this.editContext.getProblems();
        this.shownProblems = problems;
        this.field.setInvalid(!problems.isEmpty());
    }

    /**
     * Edits of other values can change this value's problems through checks over several values.
     */
    @Override
    public void render(DrawContext context, int mouseX, int mouseY){
        if(!this.editContext.getProblems().equals(this.shownProblems))
            this.showState();
        super.render(context, mouseX, mouseY);
    }

    @Override
    public void showValue(String value){
        String invalid = this.editContext.getInvalidText();
        if(invalid != null){
            this.field.setText(invalid);
            this.field.setInvalid(true);
            return;
        }
        // Line breaks are kept as \n in the box
        String shown = this.editContext.getType().toText(value);
        if(!this.field.getText().equals(shown))
            this.field.setText(shown);
        this.showState();
    }

    @Override
    public boolean isWide(){
        return true;
    }
}
