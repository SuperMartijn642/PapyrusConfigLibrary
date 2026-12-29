package com.supermartijn642.papyrus.core.screen.editor;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.ScreenContext;
import com.supermartijn642.papyrus.api.screen.WidgetBase;
import com.supermartijn642.papyrus.api.screen.editor.EditorContext;
import com.supermartijn642.papyrus.core.screen.widget.Slider;
import com.supermartijn642.papyrus.core.screen.widget.Stepper;
import com.supermartijn642.papyrus.core.screen.widget.ToggleChip;
import com.supermartijn642.papyrus.core.types.NumberType;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * A slider for a number when the type has a range a slider can cover, else a stepper. Clicking the number shows a text
 * field to type it in. A type with a special number gets a chip for it, and the slider or stepper only covers the
 * other numbers.
 */
public class NumberEditor<N extends Number> extends EditorWidget<N> {

    /**
     * The number each value had before its special number was picked, as editors are made anew when the screen is.
     */
    private static final Map<EditorContext<?>,Number> LAST_NORMAL = new WeakHashMap<>();

    private final NumberType<N> numberType;
    private final TextEditor<N> text;
    private final Slider slider;
    private final Stepper stepper;
    private final ToggleChip chip;
    private final double step;

    public NumberEditor(EditorContext<N> editContext, NumberType<N> numberType, boolean allowSlider){
        super(editContext, numberType.getSpecial() == null ? new TypingOverlay() : new ChipLayout());
        this.numberType = numberType;
        this.step = NumberLogic.sliderStep(numberType);
        N value = editContext.getValue();
        if(allowSlider && NumberLogic.wantsSlider(numberType) && NumberLogic.stepsReach(numberType, editContext.getDefault())){
            N position = numberType.isSpecial(value) ? this.normalNumber() : value;
            this.slider = this.add(new Slider(NumberLogic.normalMin(numberType).doubleValue(), NumberLogic.normalMax(numberType).doubleValue(),
                this.step, position.doubleValue(), this::slid, number -> Message.literal(this.label(number))));
            this.slider.showEnds().dragListener(this::groupWhile).editListener(this::startTyping);
            if(numberType.getSpecial() != null)
                this.slider.alternative(numberType.getSpecialLabel());
            this.stepper = null;
        }else{
            this.slider = null;
            this.stepper = this.add(new Stepper(this::stepBy));
            this.stepper.holdListener(this::groupWhile).editListener(this::startTyping);
            // A range too wide for a slider still says what its ends are, except where there's no room, as in a table cell
            if(allowSlider && numberType.isBounded())
                this.showEnds();
        }
        this.text = this.add(new TextEditor<>(editContext));
        this.text.follow(this::moveControl);
        this.text.field().submitListener(this::finishTyping);
        this.text.setVisible(false);
        if(numberType.getSpecial() == null)
            this.chip = null;
        else{
            this.chip = this.add(new ToggleChip(numberType.getSpecialLabel(), numberType.isSpecial(value), this::pickSpecial));
            this.chip.setEnabled(editContext.isEditable());
        }
        this.moveControl(value);
    }

    private void showEnds(){
        String low = NumberLogic.endText(this.numberType, NumberLogic.normalMin(this.numberType));
        String high = NumberLogic.endText(this.numberType, NumberLogic.normalMax(this.numberType));
        Message lowest = low == null ? null : high != null ? Message.literal(low)
            : Message.translatable("papyrus.widget.range.at_least", "At least %s", low);
        Message highest = high == null ? null : low != null ? Message.literal(high)
            : Message.translatable("papyrus.widget.range.at_most", "At most %s", high);
        this.stepper.showEnds(lowest, highest);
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
        boolean skipped = this.numberType.isSpecial(number);
        if(skipped){
            // A special number in the middle of the range is jumped over
            double direction = this.editContext.getValue().doubleValue() < number.doubleValue() ? this.step : -this.step;
            number = NumberLogic.offsetNormal(this.numberType, number, direction);
        }
        this.editContext.setValue(number);
        this.text.showValue(number);
        if(skipped)
            this.slider.setValue(number.doubleValue());
        if(this.chip != null)
            LAST_NORMAL.put(this.editContext, number);
    }

    private void stepBy(int steps){
        N value = this.editContext.getValue();
        N next = NumberLogic.offsetNormal(this.numberType, value, steps * this.step);
        if(next.equals(value) && this.editContext.getInvalidText() == null)
            return;
        this.editContext.setValue(next);
        this.text.showValue(next);
        this.moveControl(next);
    }

    /**
     * The number to go back to from the special one: the last one, else the default, else zero or the lowest.
     */
    private N normalNumber(){
        Number last = LAST_NORMAL.get(this.editContext);
        if(last != null)
            //noinspection unchecked
            return (N)last;
        N fallback = this.editContext.getDefault();
        if(!this.numberType.isSpecial(fallback))
            return fallback;
        //noinspection unchecked
        N zero = (N)NumberLogic.convert(this.numberType, 0, this.step);
        return this.numberType.isSpecial(zero) ? NumberLogic.normalMin(this.numberType) : zero;
    }

    private void pickSpecial(boolean special){
        N value = special ? this.numberType.getSpecial() : this.normalNumber();
        this.editContext.setValue(value);
        this.text.showValue(value);
        this.moveControl(value);
    }

    private void startTyping(){
        TypingOverlay.open(this.text, this.getContext());
    }

    private void finishTyping(){
        ScreenContext context = this.getContext();
        if(context != null)
            context.setFocus(this.control().isEnabled() || this.chip == null ? this.control() : this.chip);
    }

    private void moveControl(N value){
        boolean special = this.numberType.isSpecial(value);
        // The number doesn't apply while the special one is picked
        this.control().setEnabled(this.editContext.isEditable() && !special);
        if(this.chip != null){
            this.chip.setOn(special);
            if(!special)
                LAST_NORMAL.put(this.editContext, value);
        }
        if(this.stepper != null){
            this.stepper.setDimmed(special);
            this.stepper.setValue(value.doubleValue(), special ? this.specialText() : this.numberType.toText(value));
        }else{
            this.slider.showAlternative(special);
            // The slider clamps with Math.max and Math.min, which let NaN through
            if(!special && !Double.isNaN(value.doubleValue()))
                this.slider.setValue(value.doubleValue());
        }
    }

    private String specialText(){
        ScreenContext context = this.getContext();
        Message label = this.numberType.getSpecialLabel();
        return context == null ? label.getText() : context.getText().translate(label);
    }

    @Override
    public void showValue(N value){
        this.text.showValue(value);
        this.moveControl(value);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY){
        this.text.setVisible(this.text.needsShowing());
        // The label is only translated once the editor is on the screen
        if(this.stepper != null && this.numberType.isSpecial(this.editContext.getValue()))
            this.stepper.setValue(this.editContext.getValue().doubleValue(), this.specialText());
        super.render(context, mouseX, mouseY);
    }
}
