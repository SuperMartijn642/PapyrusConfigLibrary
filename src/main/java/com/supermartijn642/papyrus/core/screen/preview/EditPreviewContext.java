package com.supermartijn642.papyrus.core.screen.preview;

import com.supermartijn642.papyrus.api.ConfigValue;
import com.supermartijn642.papyrus.api.screen.preview.ValuePreviewContext;
import com.supermartijn642.papyrus.api.type.ValueType;
import com.supermartijn642.papyrus.core.screen.model.ValueEdit;

import java.util.function.Supplier;

/**
 * What the preview of a value can read.
 */
public final class EditPreviewContext<T> extends SessionPreviewContext implements ValuePreviewContext<T> {

    private final ValueEdit<T> edit;

    public EditPreviewContext(ValueEdit<T> edit, Supplier<ConfigValue<?>> selected){
        super(edit.getSession(), selected);
        this.edit = edit;
    }

    @Override
    public ValueType<T> getType(){
        return this.edit.getType();
    }

    @Override
    public T getValue(){
        return this.edit.getValue();
    }

    @Override
    public T getDefault(){
        return this.edit.getDefault();
    }
}
