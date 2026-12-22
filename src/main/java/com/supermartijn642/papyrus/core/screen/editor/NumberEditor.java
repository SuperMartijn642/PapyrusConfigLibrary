package com.supermartijn642.papyrus.core.screen.editor;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.ScreenContext;
import com.supermartijn642.papyrus.api.screen.WidgetBase;
import com.supermartijn642.papyrus.api.screen.editor.EditorContext;
import com.supermartijn642.papyrus.core.screen.widget.Slider;
import com.supermartijn642.papyrus.core.screen.widget.Stepper;
import com.supermartijn642.papyrus.core.types.NumberType;

/**
 * A slider for a number when the type has a range a slider can cover, else a stepper. Clicking the number shows a text
 * field to type it in.
 */
public class NumberEditor<N extends Number> extends EditorWidget<N> {

    private final NumberType<N> numberType;
    private final TextEditor<N> text;
    private final Slider slider;
    private final Stepper stepper;
    private final double step;

    public NumberEditor(EditorContext<N> editContext, NumberType<N> numberType, boolean allowSlider){
        super(editContext, new TypingOverlay());
        this.numberType = numberType;
        this.step = NumberLogic.sliderStep(numberType);
        if(allowSlider && NumberLogic.wantsSlider(numberType)){
            this.slider = this.add(new Slider(numberType.getMin().doubleValue(), numberType.getMax().doubleValue(), this.step,
                editContext.getValue().doubleValue(), this::slid, value -> Message.literal(this.label(value))));
            this.slider.showEnds().dragListener(this::groupWhile).editListener(this::startTyping);
            this.slider.setEnabled(editContext.isEditable());
            this.stepper = null;
        }else{
            this.slider = null;
            this.stepper = this.add(new Stepper(this::stepBy));
            this.stepper.holdListener(this::groupWhile).editListener(this::startTyping);
            this.stepper.setEnabled(editContext.isEditable());
        }
        this.text = this.add(new TextEditor<>(editContext));
        this.text.follow(this::moveControl);
        this.text.field().submitListener(this::finishTyping);
        this.text.setVisible(false);
        this.moveControl(editContext.getValue());
    }

    private WidgetBase control(){
        return this.slider != null ? this.slider : this.stepper;
    }

    /**
     * What the slider shows: the value exactly as it is, and positions in between rounded to the step.
     */
    private String label(double value){
        N current = this.editContext.getValue();
        return current.doubleValue() == value ? this.numberType.toText(current) : NumberLogic.format(value, this.step);
    }

    private void slid(double value){
        //noinspection unchecked
        N number = (N)NumberLogic.convert(this.numberType, value, this.step);
        this.editContext.setValue(number);
        this.text.showValue(number);
    }

    private void stepBy(int steps){
        N value = this.editContext.getValue();
        //noinspection unchecked
        N next = (N)NumberLogic.offset(this.numberType, value, steps * this.step);
        if(next.equals(value) && this.editContext.getInvalidText() == null)
            return;
        this.editContext.setValue(next);
        this.text.showValue(next);
        this.moveControl(next);
    }

    private void startTyping(){
        TypingOverlay.open(this.text, this.getContext());
    }

    private void finishTyping(){
        ScreenContext context = this.getContext();
        if(context != null)
            context.setFocus(this.control());
    }

    private void moveControl(N value){
        if(this.stepper != null)
            this.stepper.setValue(value.doubleValue(), this.numberType.toText(value));
        // The slider clamps with Math.max and Math.min, which let NaN through
        else if(!Double.isNaN(value.doubleValue()))
            this.slider.setValue(value.doubleValue());
    }

    @Override
    public void showValue(N value){
        this.text.showValue(value);
        this.moveControl(value);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY){
        this.text.setVisible(this.text.needsShowing());
        super.render(context, mouseX, mouseY);
    }
}
