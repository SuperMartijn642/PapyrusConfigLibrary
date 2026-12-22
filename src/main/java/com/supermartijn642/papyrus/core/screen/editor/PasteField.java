package com.supermartijn642.papyrus.core.screen.editor;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.CharInput;
import com.supermartijn642.papyrus.api.screen.KeyInput;
import com.supermartijn642.papyrus.api.screen.Keys;
import com.supermartijn642.papyrus.core.screen.widget.TextField;

import java.util.function.Consumer;

/**
 * The text field for adding entries to a list. It hands its text to the submit callback on Enter, when a comma ends an
 * entry, and when the pasted text holds several entries (separated by commas or line breaks).
 */
public class PasteField extends TextField {

    private final Consumer<String> submit;

    public PasteField(Message hint, Consumer<String> submit){
        super(hint);
        this.submit = submit;
    }

    @Override
    public boolean keyPressed(KeyInput input){
        if(this.isEnabled() && this.isFocused()){
            if(input.hasControl() && input.is(Keys.V) && this.isAttached()){
                String clipboard = this.getContext().getClipboard();
                if(clipboard != null && (PasteParser.isMultiple(clipboard) || clipboard.indexOf('\n') >= 0)){
                    this.submit.accept(clipboard);
                    return true;
                }
            }else if((input.is(Keys.ENTER) || input.is(Keys.KEYPAD_ENTER)) && !this.getText().isBlank()){
                this.submit.accept(this.getText());
                return true;
            }
        }
        return super.keyPressed(input);
    }

    @Override
    public boolean charTyped(CharInput input){
        boolean typed = super.charTyped(input);
        if(typed && ",".equals(input.text()) && !this.getText().isBlank() && PasteParser.isComplete(this.getText()))
            this.submit.accept(this.getText());
        return typed;
    }
}
