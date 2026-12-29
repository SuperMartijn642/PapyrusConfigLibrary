package com.supermartijn642.papyrus.core.screen.editor;

import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.ScreenContext;
import com.supermartijn642.papyrus.api.screen.editor.EditorContext;
import com.supermartijn642.papyrus.api.value.IntRangeWithDefault;
import com.supermartijn642.papyrus.core.screen.widget.RangeSlider;
import com.supermartijn642.papyrus.core.types.IntRangeWithDefaultType;

/**
 * A slider with a knob for each end of a range and a pin for its default. Clicking the values shows a text field over it
 * to type all three.
 */
final class RangeWithDefaultEditor extends EditorWidget<IntRangeWithDefault> {

    private final RangeSlider slider;
    private final TextEditor<IntRangeWithDefault> text;
    private boolean dragging;

    RangeWithDefaultEditor(EditorContext<IntRangeWithDefault> editContext, IntRangeWithDefaultType type){
        super(editContext, new TypingOverlay());
        IntRangeWithDefault value = editContext.getValue();
        this.slider = this.add(new RangeSlider(type.getLowest(), type.getHighest(), 1, value.min(), value.defaultValue(), value.max(),
            this::slid, number -> Long.toString(Math.round(number)), type.getDefaultName()));
        this.slider.dragListener(this::dragged).editListener(this::startTyping);
        this.slider.setEnabled(editContext.isEditable());
        this.text = this.add(new TextEditor<>(editContext));
        this.text.field().submitListener(this::finishTyping);
        this.text.setVisible(false);
    }

    private void dragged(boolean dragging){
        this.dragging = dragging;
        this.groupWhile(dragging);
    }

    private void slid(double low, double high, double defaultValue){
        IntRangeWithDefault value = new IntRangeWithDefault((int)Math.round(low), (int)Math.round(high), (int)Math.round(defaultValue));
        this.editContext.setValue(value);
        this.text.showValue(value);
    }

    private void startTyping(){
        TypingOverlay.open(this.text, this.getContext());
    }

    private void finishTyping(){
        ScreenContext context = this.getContext();
        if(context == null)
            return;
        this.slider.setVisible(true);
        context.setFocus(this.slider);
    }

    @Override
    public void showValue(IntRangeWithDefault value){
        this.text.showValue(value);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY){
        IntRangeWithDefault value = this.editContext.getValue();
        // A default outside the range, typed in a file, is only shown at the nearest end
        this.slider.setValues(value.min(), value.defaultValue(), value.max());
        // The slider stays while it's being used, also when the value it sets has a problem
        boolean typing = !this.dragging && !this.slider.isFocused() && this.text.needsShowing();
        this.text.setVisible(typing);
        this.slider.setVisible(!typing);
        super.render(context, mouseX, mouseY);
    }
}
