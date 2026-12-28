package com.supermartijn642.papyrus.core.screen.editor;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.editor.EditorContext;
import com.supermartijn642.papyrus.core.screen.widget.TextField;
import com.supermartijn642.papyrus.core.types.DurationType;
import com.supermartijn642.papyrus.core.types.IdentifierType;
import com.supermartijn642.papyrus.core.types.RegistryType;
import com.supermartijn642.papyrus.core.types.TagType;

import java.util.List;
import java.util.function.Consumer;

/**
 * A text field over the type's {@code toText} and {@code parseText}: the fallback for every type without a better editor.
 */
public class TextEditor<T> extends EditorWidget<T> {

    private static final int SHORT_WIDTH = 110;
    /**
     * For ids and longer texts.
     */
    private static final int LONG_WIDTH = 140;
    private static final int SHORT_LENGTH = 16;

    private final TextField field;
    private final int width;
    private Consumer<T> listener = value -> {
    };
    private List<Message> shownProblems = List.of();
    private boolean problemTooltip;

    public TextEditor(EditorContext<T> editContext){
        super(editContext);
        String hint = editContext.getType().getHint();
        this.field = this.add(new TextField(Message.literal(hint == null ? "" : hint)));
        // Long texts must not be cut, since any edit would save the cut text
        this.field.maxLength(Integer.MAX_VALUE);
        this.field.responder(this::onTyped);
        this.field.focusListener(this::groupWhile);
        this.field.setEditable(editContext.isEditable());
        if(editContext.getType() instanceof DurationType duration)
            this.field.annotation(Durations.annotation(duration));
        this.showValue(editContext.getValue());
        boolean id = editContext.getType() instanceof IdentifierType || editContext.getType() instanceof RegistryType<?>
            || editContext.getType() instanceof TagType<?>;
        // Decided once, so the field doesn't change size while the player types
        this.width = id || this.field.getText().length() > SHORT_LENGTH ? LONG_WIDTH : SHORT_WIDTH;
    }

    private void onTyped(String text){
        TextParsing.Result<T> result = TextParsing.tryParse(this.editContext.getType(), text);
        if(!result.isValid()){
            this.markField(List.of(result.problem()));
            this.editContext.setInvalid(text, List.of(result.problem()));
            return;
        }
        this.editContext.setValue(result.value());
        this.showState();
        this.listener.accept(result.value());
    }

    /**
     * Calls the listener with each valid value the player types, so editors built around this one can follow along.
     */
    public TextEditor<T> follow(Consumer<T> listener){
        this.listener = listener;
        return this;
    }

    /**
     * The field itself, for editors that only show it while the player types.
     */
    TextField field(){
        return this.field;
    }

    /**
     * Whether an editor that only shows the field while it matters has to show it: it has focus, or the value has a problem.
     */
    boolean needsShowing(){
        this.updateState();
        return this.field.isFocused() || this.field.isInvalid();
    }

    /**
     * Lists the problems in the field's tooltip too, for places where nothing around the field shows them.
     */
    TextEditor<T> showProblemsAsTooltip(){
        this.problemTooltip = true;
        this.showValue(this.editContext.getValue());
        return this;
    }

    private void showState(){
        List<Message> problems = this.editContext.getProblems();
        this.shownProblems = problems;
        this.markField(problems);
    }

    private void markField(List<Message> problems){
        this.field.setInvalid(!problems.isEmpty());
        if(this.problemTooltip)
            this.field.setTooltip(problems);
    }

    /**
     * Edits of other values can change this value's problems through checks over several values, without an edit of this one.
     */
    private void updateState(){
        if(!this.editContext.getProblems().equals(this.shownProblems))
            this.showState();
    }

    @Override
    public int getPreferredWidth(){
        return this.width;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY){
        this.updateState();
        super.render(context, mouseX, mouseY);
    }

    @Override
    public void showValue(T value){
        String invalid = this.editContext.getInvalidText();
        if(invalid != null){
            this.field.setText(invalid);
            this.showState();
            this.field.setInvalid(true);
            return;
        }
        if(!this.showsValue(value))
            this.field.setText(this.written(value));
        this.showState();
    }

    /**
     * The value as the field shows it: durations as a number of their unit, which the field names behind it.
     */
    private String written(T value){
        return this.editContext.getType() instanceof DurationType ? value.toString() : this.editContext.getType().toText(value);
    }

    /**
     * Whether the text typed so far already means the value, so refreshing doesn't rewrite what the player is typing.
     */
    private boolean showsValue(T value){
        TextParsing.Result<T> result = TextParsing.tryParse(this.editContext.getType(), this.field.getText());
        return result.isValid() && this.editContext.getType().areEqual(result.value(), value);
    }
}
