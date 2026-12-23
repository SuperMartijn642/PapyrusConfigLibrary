package com.supermartijn642.papyrus.core.screen.editor;

import com.supermartijn642.papyrus.api.screen.editor.EditorContext;
import com.supermartijn642.papyrus.core.screen.widget.Toggle;

/**
 * An on/off switch for booleans.
 */
public class ToggleEditor extends EditorWidget<Boolean> {

    private final Toggle toggle;

    public ToggleEditor(EditorContext<Boolean> editContext){
        super(editContext);
        this.toggle = this.add(new Toggle(editContext.getValue(), editContext::setValue));
        this.toggle.setEnabled(editContext.isEditable());
    }

    @Override
    public void showValue(Boolean value){
        this.toggle.setValue(value);
    }
}
