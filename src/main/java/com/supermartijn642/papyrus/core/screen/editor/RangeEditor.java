package com.supermartijn642.papyrus.core.screen.editor;

import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.ScreenContext;
import com.supermartijn642.papyrus.api.screen.editor.EditorContext;
import com.supermartijn642.papyrus.api.screen.editor.ValueEditor;
import com.supermartijn642.papyrus.api.value.DoubleRange;
import com.supermartijn642.papyrus.api.value.IntRange;
import com.supermartijn642.papyrus.api.value.IntRangeWithDefault;
import com.supermartijn642.papyrus.core.screen.widget.RangeSlider;
import com.supermartijn642.papyrus.core.types.DoubleRangeType;
import com.supermartijn642.papyrus.core.types.IntRangeType;
import com.supermartijn642.papyrus.core.types.IntRangeWithDefaultType;

import java.math.BigDecimal;
import java.util.function.BiFunction;
import java.util.function.ToDoubleFunction;

/**
 * A slider with two knobs for a range with limits a slider can cover. Clicking the values shows the two text fields over
 * it to type them.
 */
final class RangeEditor<T> extends EditorWidget<T> {

    /**
     * The slider editor for a range, or the text fields alone when the limits are too far apart for a slider.
     */
    static <T> ValueEditor<T> create(EditorContext<T> context, PairEditor<T> text){
        Object type = context.getType();
        if(type instanceof IntRangeType range && NumberLogic.sliderFits(range.getLowest(), range.getHighest(), 1)){
            //noinspection unchecked
            return (ValueEditor<T>)new RangeEditor<IntRange>((EditorContext<IntRange>)(EditorContext<?>)context,
                (PairEditor<IntRange>)(PairEditor<?>)text, range.getLowest(), range.getHighest(), 1, IntRange::min, IntRange::max,
                (low, high) -> new IntRange((int)Math.round(low), (int)Math.round(high)));
        }
        if(type instanceof DoubleRangeType range
            && NumberLogic.sliderFits(range.getLowest(), range.getHighest(), NumberLogic.decimalStep(range.getHighest() - range.getLowest()))){
            //noinspection unchecked
            return (ValueEditor<T>)new RangeEditor<DoubleRange>((EditorContext<DoubleRange>)(EditorContext<?>)context,
                (PairEditor<DoubleRange>)(PairEditor<?>)text, range.getLowest(), range.getHighest(),
                NumberLogic.decimalStep(range.getHighest() - range.getLowest()), DoubleRange::min, DoubleRange::max, DoubleRange::new);
        }
        return text;
    }

    /**
     * How a range with a default is edited: a slider with two knobs and a pin for the default, or a single text field
     * when the limits are too far apart for a slider or there's no room for it.
     */
    static ValueEditor<IntRangeWithDefault> createWithDefault(EditorContext<IntRangeWithDefault> context, IntRangeWithDefaultType type,
                                                              boolean cell){
        if(cell || !NumberLogic.sliderFits(type.getLowest(), type.getHighest(), 1))
            return new TextEditor<>(context);
        return new RangeWithDefaultEditor(context, type);
    }

    private final double lowest, highest, step;
    private final ToDoubleFunction<T> low, high;
    private final BiFunction<Double,Double,T> join;
    private final RangeSlider slider;
    private final PairEditor<T> text;
    private boolean dragging;

    private RangeEditor(EditorContext<T> editContext, PairEditor<T> text, double lowest, double highest, double step,
                        ToDoubleFunction<T> low, ToDoubleFunction<T> high, BiFunction<Double,Double,T> join){
        super(editContext, new TypingOverlay());
        this.lowest = lowest;
        this.highest = highest;
        this.step = step;
        this.low = low;
        this.high = high;
        this.join = join;
        T value = editContext.getValue();
        this.slider = this.add(new RangeSlider(lowest, highest, step, low.applyAsDouble(value), high.applyAsDouble(value),
            this::slid, this::label));
        this.slider.dragListener(this::dragged).editListener(this::startTyping);
        this.slider.setEnabled(editContext.isEditable());
        this.text = this.add(text);
        this.text.submitListener(this::finishTyping);
        this.text.setVisible(false);
    }

    private String label(double value){
        String rounded = NumberLogic.format(value, this.step);
        return Double.parseDouble(rounded) == value ? rounded : BigDecimal.valueOf(value).toPlainString();
    }

    private void dragged(boolean dragging){
        this.dragging = dragging;
        this.groupWhile(dragging);
    }

    private void slid(double newLow, double newHigh){
        T current = this.editContext.getValue();
        // An end that didn't move keeps the decimals it was typed with
        T value = this.join.apply(newLow == this.low.applyAsDouble(current) ? newLow : this.snap(newLow),
            newHigh == this.high.applyAsDouble(current) ? newHigh : this.snap(newHigh));
        this.editContext.setValue(value);
        this.text.showValue(value);
    }

    private double snap(double value){
        double rounded = Double.parseDouble(NumberLogic.format(value, this.step));
        return Math.max(this.lowest, Math.min(this.highest, rounded));
    }

    private void startTyping(){
        ScreenContext context = this.getContext();
        this.text.setVisible(true);
        if(context == null)
            return;
        context.setFocus(this.text.firstField());
        this.text.firstField().getModel().selectAll();
    }

    private void finishTyping(){
        ScreenContext context = this.getContext();
        if(context == null)
            return;
        this.slider.setVisible(true);
        context.setFocus(this.slider);
    }

    @Override
    public void showValue(T value){
        this.text.showValue(value);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY){
        T value = this.editContext.getValue();
        this.slider.setValues(this.low.applyAsDouble(value), this.high.applyAsDouble(value));
        // The slider stays while it's being used, also when the value it sets has a problem
        boolean typing = !this.dragging && !this.slider.isFocused() && this.text.needsShowing();
        this.text.setVisible(typing);
        this.slider.setVisible(!typing);
        super.render(context, mouseX, mouseY);
    }
}
