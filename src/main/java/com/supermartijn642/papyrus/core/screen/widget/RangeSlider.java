package com.supermartijn642.papyrus.core.screen.widget;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.AnimatedValue;
import com.supermartijn642.papyrus.api.screen.AnimationClock;
import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.KeyInput;
import com.supermartijn642.papyrus.api.screen.Keys;
import com.supermartijn642.papyrus.api.screen.MouseInput;
import com.supermartijn642.papyrus.api.screen.Narration;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.api.screen.ScreenContext;
import com.supermartijn642.papyrus.api.screen.TextMetrics;
import com.supermartijn642.papyrus.api.screen.WidgetBase;

import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.DoubleFunction;

/**
 * A slider with a knob for each end of a range, both values at its right and the lowest and highest possible value below
 * the track. A click moves the nearest knob, and a knob
 * can't be dragged past the other. With the keyboard, Space switches between the knobs, Left and Right move one step,
 * Page Up and Down ten, and Home and End as far as the knob goes.
 * <p>
 * It can have a marker for a third value inside the range, like its default: a pin above the track that is moved like a
 * knob and can't leave the range. An end that's moved past it takes it along.
 */
public class RangeSlider extends WidgetBase {

    /**
     * Receives both ends after the player moved one.
     */
    @FunctionalInterface
    public interface Listener {

        void changed(double low, double high);
    }

    /**
     * Receives both ends and the marker after the player moved one of them.
     */
    @FunctionalInterface
    public interface MarkedListener {

        void changed(double low, double high, double marker);
    }

    private static final int MARKER = 2;
    private static final float SMALL_SCALE = 0.75f;
    private static final int MARKER_COLOUR = Theme.AMBER;

    private static final int PREFERRED_WIDTH = 124;
    private static final int VALUE_WIDTH = 48;
    private static final int MINIMUM_TRACK_WIDTH = 56;
    private static final int KNOB_WIDTH = 8, KNOB_HEIGHT = 10;
    private static final int TRACK_HEIGHT = 4;
    private static final int KNOB_MILLIS = 70;
    private static final int PAGE_STEPS = 10;
    private static final double PERCENT = 0.01;

    private final double min, max, step;
    private final MarkedListener onChange;
    private final DoubleFunction<String> format;
    private final boolean marked;
    private final Message markerName;
    private final AnimatedValue[] positions = {new AnimatedValue(0, KNOB_MILLIS, false), new AnimatedValue(1, KNOB_MILLIS, false),
        new AnimatedValue(0, KNOB_MILLIS, false)};
    private final AnimatedValue hover = new AnimatedValue(0, Theme.HOVER_MILLIS, true);
    private final AnimatedValue held = new AnimatedValue(0, Theme.HOVER_MILLIS, true);
    private final double[] values = new double[3];
    private Consumer<Boolean> dragListener = dragging -> {
    };
    private Runnable editListener;
    /**
     * The knob the mouse or the keyboard moves: 0 for the low end, 1 for the high end, 2 for the marker.
     */
    private int knob;
    private boolean dragging, undecided, drawn;
    private int valueWidth = -1;
    /**
     * Where the marker was when a drag started, so an end that's dragged past it and back leaves it there.
     */
    private double grabbedMarker;

    /**
     * @param step   0 for none
     * @param format how a value is shown
     */
    public RangeSlider(double min, double max, double step, double low, double high, Listener onChange, DoubleFunction<String> format){
        this.min = min;
        this.max = Math.max(min, max);
        this.step = Math.max(0, step);
        Objects.requireNonNull(onChange);
        this.onChange = (from, to, marker) -> onChange.changed(from, to);
        this.format = Objects.requireNonNull(format);
        this.marked = false;
        this.markerName = null;
        this.setValues(low, high);
    }

    /**
     * A range with a marker inside it.
     *
     * @param step       0 for none
     * @param format     how a value is shown
     * @param markerName what the marker stands for, {@code null} for the default it starts at
     */
    public RangeSlider(double min, double max, double step, double low, double marker, double high, MarkedListener onChange,
                       DoubleFunction<String> format, Message markerName){
        this.min = min;
        this.max = Math.max(min, max);
        this.step = Math.max(0, step);
        this.onChange = Objects.requireNonNull(onChange);
        this.format = Objects.requireNonNull(format);
        this.marked = true;
        this.markerName = markerName;
        this.setValues(low, marker, high);
    }

    public double getLow(){
        return this.values[0];
    }

    public double getHigh(){
        return this.values[1];
    }

    /**
     * Sets both ends without calling the listener.
     */
    public void setValues(double low, double high){
        this.values[0] = this.clamp(low);
        this.values[1] = Math.max(this.values[0], this.clamp(high));
    }

    /**
     * Sets both ends and the marker without calling the listener.
     */
    public void setValues(double low, double marker, double high){
        this.setValues(low, high);
        this.values[MARKER] = this.inRange(marker);
    }

    private double inRange(double marker){
        return Math.max(this.values[0], Math.min(this.values[1], marker));
    }

    /**
     * Called with true when a drag starts and false when it ends.
     */
    public RangeSlider dragListener(Consumer<Boolean> listener){
        this.dragListener = Objects.requireNonNull(listener);
        return this;
    }

    /**
     * Called when the value text is clicked or Enter is pressed, to let the player type the values.
     */
    public RangeSlider editListener(Runnable listener){
        this.editListener = listener;
        return this;
    }

    private double clamp(double value){
        return Math.max(this.min, Math.min(this.max, value));
    }

    private Message text(double low, double high){
        return Message.translatable("papyrus.widget.range", "%s to %s", this.format.apply(low), this.format.apply(high));
    }

    private Message markerText(double marker){
        return this.markerName == null ? Message.translatable("papyrus.widget.range.starts_at", "starts at %s", this.format.apply(marker))
            : Message.translatable("papyrus.widget.range.named_default", "%s: %s", this.markerName, this.format.apply(marker));
    }

    /**
     * What the active knob is called, with its value.
     */
    private Message knobText(){
        String value = this.format.apply(this.values[this.knob]);
        if(this.knob == MARKER)
            return this.markerName == null ? Message.translatable("papyrus.widget.range.default", "Starts at: %s", value)
                : Message.translatable("papyrus.widget.range.named_default", "%s: %s", this.markerName, value);
        return this.knob == 0 ? Message.translatable("papyrus.widget.range.lowest", "Lowest: %s", value)
            : Message.translatable("papyrus.widget.range.highest", "Highest: %s", value);
    }

    private int valueWidth(){
        if(this.valueWidth >= 0)
            return this.valueWidth;
        int widest = Math.max(Controls.textWidth(this, this.text(this.min, this.min)), Controls.textWidth(this, this.text(this.max, this.max)));
        if(this.marked)
            widest = Math.max(widest, Math.round(SMALL_SCALE * Math.max(Controls.textWidth(this, this.markerText(this.min)),
                Controls.textWidth(this, this.markerText(this.max)))));
        int width = Math.max(VALUE_WIDTH, widest + 6);
        // Without text metrics it's only an estimate, which isn't kept
        if(this.getContext() != null)
            this.valueWidth = width;
        return width;
    }

    @Override
    public int getPreferredWidth(){
        return PREFERRED_WIDTH - VALUE_WIDTH + this.valueWidth();
    }

    @Override
    public int getMinimumWidth(){
        // Room to tell the knobs apart and to grab each of them
        return MINIMUM_TRACK_WIDTH + this.valueWidth();
    }

    @Override
    public int getPreferredHeight(int width){
        return Slider.ENDS_HEIGHT;
    }

    @Override
    public boolean isFocusable(){
        return this.isVisible() && this.isEnabled();
    }

    @Override
    public void detach(){
        if(this.dragging){
            this.dragging = false;
            this.dragListener.accept(false);
        }
        super.detach();
    }

    private int trackWidth(){
        return Math.max(KNOB_WIDTH + 1, this.getBounds().width() - this.valueWidth());
    }

    private double valueAt(double mouseX){
        double fraction = (mouseX - this.getBounds().x() - KNOB_WIDTH / 2.0) / (this.trackWidth() - KNOB_WIDTH);
        return Slider.toValue(fraction, this.min, this.max, this.step);
    }

    @Override
    public boolean mouseClicked(MouseInput input, boolean doubleClick){
        if(!input.isLeft() || !this.isHovered(input.x(), input.y()))
            return false;
        if(this.isEnabled()){
            if(this.editListener != null && input.x() >= this.getBounds().right() - this.valueWidth()){
                this.editListener.run();
                return true;
            }
            Controls.requestFocus(this);
            double value = this.valueAt(input.x());
            this.knob = this.nearestKnob(input.x(), input.y(), value);
            // With both knobs in one spot, the direction of the drag says which one is meant
            this.undecided = this.knob != MARKER && this.values[0] == this.values[1] && value == this.values[0];
            this.grabbedMarker = this.values[MARKER];
            this.dragging = true;
            this.dragListener.accept(true);
            this.move(value);
        }
        return true;
    }

    /**
     * What a click takes hold of: the marker on its pin above the track or where it's closest, else the nearest end.
     */
    private int nearestKnob(double mouseX, double mouseY, double value){
        int end = Math.abs(value - this.values[0]) < Math.abs(value - this.values[1]) || value < this.values[0] ? 0 : 1;
        if(!this.marked)
            return end;
        boolean above = mouseY < this.getBounds().y() + this.getBounds().height() / 2 - 2;
        if(above && Math.abs(mouseX - this.knobX(this.values[MARKER])) <= KNOB_WIDTH / 2 + 1)
            return MARKER;
        if(!above && Math.abs(mouseX - this.knobX(this.values[end])) <= KNOB_WIDTH / 2)
            return end;
        return Math.abs(value - this.values[MARKER]) < Math.abs(value - this.values[end]) ? MARKER : end;
    }

    private int knobX(double value){
        double fraction = Slider.toFraction(value, this.min, this.max);
        return this.getBounds().x() + KNOB_WIDTH / 2 + (int)Math.round((this.trackWidth() - KNOB_WIDTH) * fraction);
    }

    @Override
    public boolean mouseDragged(MouseInput input, double dragX, double dragY){
        if(!this.dragging)
            return false;
        double value = this.valueAt(input.x());
        if(this.undecided && value != this.values[0]){
            this.knob = value < this.values[0] ? 0 : 1;
            this.undecided = false;
        }
        this.move(value);
        return true;
    }

    @Override
    public boolean mouseReleased(MouseInput input){
        if(!this.dragging)
            return false;
        this.dragging = false;
        this.dragListener.accept(false);
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input){
        if(!this.isFocused() || !this.isEnabled())
            return false;
        double unit = this.step > 0 ? this.step : (this.max - this.min) * PERCENT;
        if(input.is(Keys.LEFT))
            this.nudge(-unit);
        else if(input.is(Keys.RIGHT))
            this.nudge(unit);
        else if(input.is(Keys.PAGE_UP))
            this.nudge(unit * PAGE_STEPS);
        else if(input.is(Keys.PAGE_DOWN))
            this.nudge(-unit * PAGE_STEPS);
        else if(input.is(Keys.HOME))
            this.move(this.min);
        else if(input.is(Keys.END))
            this.move(this.max);
        else if(input.is(Keys.SPACE)){
            // From low to high, with the marker in between
            if(this.marked)
                this.knob = this.knob == 0 ? MARKER : this.knob == MARKER ? 1 : 0;
            else
                this.knob = 1 - this.knob;
            this.narrateValues();
        }else if((input.is(Keys.ENTER) || input.is(Keys.KEYPAD_ENTER)) && this.editListener != null)
            this.editListener.run();
        else
            return false;
        return true;
    }

    private void nudge(double amount){
        double fraction = Slider.toFraction(this.values[this.knob] + amount, this.min, this.max);
        this.move(Slider.toValue(fraction, this.min, this.max, this.step));
    }

    /**
     * Moves the active knob, no further than the other end. The marker stays between the ends.
     */
    private void move(double value){
        value = this.clamp(value);
        double low = this.values[0], high = this.values[1], marker = this.values[MARKER];
        if(this.knob == 0)
            low = Math.min(value, high);
        else if(this.knob == 1)
            high = Math.max(value, low);
        else
            marker = value;
        if(this.marked)
            marker = Math.max(low, Math.min(high, this.knob != MARKER && this.dragging ? this.grabbedMarker : marker));
        if(low == this.values[0] && high == this.values[1] && marker == this.values[MARKER])
            return;
        this.values[0] = low;
        this.values[1] = high;
        this.values[MARKER] = marker;
        this.onChange.changed(low, high, marker);
        if(!this.dragging)
            this.narrateValues();
    }

    private void narrateValues(){
        ScreenContext context = this.getContext();
        if(context != null)
            context.narrate(this);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY){
        Rect bounds = this.getBounds();
        AnimationClock clock = context.getClock();
        TextMetrics metrics = context.getText();
        boolean keyboard = Controls.isKeyboardFocus(this);
        boolean highlighted = this.isEnabled() && (this.dragging || this.isHovered(mouseX, mouseY) || keyboard);

        boolean first = !this.drawn;
        this.drawn = true;
        if(first)
            this.hover.jump(highlighted ? 1 : 0);
        this.hover.set(highlighted ? 1 : 0, clock);
        this.held.set(this.dragging ? 1 : 0, clock);
        float hovered = this.hover.get(clock), pressed = this.held.get(clock);

        int trackWidth = this.trackWidth();
        int lowX = 0, highX = 0;
        for(int i = 0; i < 2; i++){
            float fraction = (float)Slider.toFraction(this.values[i], this.min, this.max);
            if(first)
                this.positions[i].jump(fraction);
            this.positions[i].set(fraction, clock);
            int x = bounds.x() + KNOB_WIDTH / 2 + Math.round((trackWidth - KNOB_WIDTH) * this.positions[i].get(clock));
            if(i == 0)
                lowX = x;
            else
                highX = x;
        }

        int trackY = bounds.y() + (bounds.height() - TRACK_HEIGHT) / 2;
        Shapes.round(context, bounds.x(), trackY, lowX - bounds.x(), TRACK_HEIGHT, 2, Theme.TRACK_OFF, Shapes.LEFT);
        Shapes.round(context, lowX, trackY, highX - lowX, TRACK_HEIGHT, 0, Theme.ACCENT);
        Shapes.round(context, highX, trackY, bounds.x() + trackWidth - highX, TRACK_HEIGHT, 2, Theme.TRACK_OFF, Shapes.RIGHT);

        Slider.drawEnds(context, bounds, trackWidth, this.format.apply(this.min), this.format.apply(this.max), hovered);

        int markerX = 0;
        if(this.marked){
            float fraction = (float)Slider.toFraction(this.values[MARKER], this.min, this.max);
            if(first)
                this.positions[MARKER].jump(fraction);
            this.positions[MARKER].set(fraction, clock);
            markerX = bounds.x() + KNOB_WIDTH / 2 + Math.round((trackWidth - KNOB_WIDTH) * this.positions[MARKER].get(clock));
            boolean active = this.knob == MARKER;
            this.drawMarker(context, markerX, active ? hovered * 0.4f + pressed * 0.6f : hovered * 0.3f, active && keyboard);
        }

        // The active knob last, so it stays on top where the two meet
        boolean overlapping = highX > lowX && highX - lowX < KNOB_WIDTH + 2;
        if(this.knob == MARKER){
            this.drawKnob(context, lowX, hovered * 0.4f, false, false);
            this.drawKnob(context, highX, hovered * 0.4f, false, overlapping);
        }else{
            this.drawKnob(context, this.knob == 1 ? lowX : highX, hovered * 0.4f, false, false);
            this.drawKnob(context, this.knob == 0 ? lowX : highX, hovered * 0.4f + pressed * 0.6f, keyboard, overlapping);
        }

        String value = metrics.translate(this.text(this.values[0], this.values[1]));
        String shown = metrics.shorten(value, this.valueWidth() - 2);
        int colour = Shapes.mix(Theme.TEXT_MUTED, Theme.TEXT, 0.4f + 0.6f * hovered);
        if(!this.marked)
            context.text(shown, bounds.right() - metrics.width(shown), Controls.centerTextY(context, bounds.y(), bounds.height()), colour, false);
        else{
            context.text(shown, bounds.right() - metrics.width(shown), bounds.y() + 2, colour, false);
            // The second line has the colour of the pin it's about
            String marker = metrics.shorten(metrics.translate(this.markerText(this.values[MARKER])), Math.round((this.valueWidth() - 2) / SMALL_SCALE));
            context.pushTransform();
            context.translate(bounds.right() - metrics.width(marker) * SMALL_SCALE, bounds.y() + 13);
            context.scale(SMALL_SCALE, SMALL_SCALE);
            context.text(marker, 0, 0, Shapes.mix(Theme.TEXT_MUTED, MARKER_COLOUR, 0.6f + 0.4f * hovered), false);
            context.popTransform();
        }
        Controls.focusOutline(context, this, bounds);

        if(pressed > 0.05f){
            int knobX = this.knob == 0 ? lowX : this.knob == 1 ? highX : markerX;
            Slider.drawBubble(context, this.format.apply(this.values[this.knob]), knobX, bounds.y() + bounds.height() / 2, pressed);
        }
    }

    /**
     * A diamond on a thin stem above the track.
     */
    private void drawMarker(DrawContext context, int centerX, float grow, boolean focused){
        Rect bounds = this.getBounds();
        int x = centerX - 3, y = bounds.y();
        Rect pin = new Rect(x, y, 7, 7);
        context.fill(centerX, y + 6, 1, bounds.height() / 2 - 4, MARKER_COLOUR);
        Shapes.pushScale(context, pin, 1 + 0.3f * grow);
        for(int row = 0; row < 7; row++){
            int half = 3 - Math.abs(row - 3);
            context.fill(centerX - half, y + row, 2 * half + 1, 1, MARKER_COLOUR);
        }
        context.popTransform();
        if(focused)
            Shapes.ring(context, x - 1, y - 1, 9, 9, 3, Theme.FOCUS_OUTLINE);
    }

    /**
     * @param separated whether to draw a dark edge around it, so two knobs that overlap don't look like one
     */
    private void drawKnob(DrawContext context, int centerX, float grow, boolean focused, boolean separated){
        Rect bounds = this.getBounds();
        Rect knob = new Rect(centerX - KNOB_WIDTH / 2, bounds.y() + (bounds.height() - KNOB_HEIGHT) / 2, KNOB_WIDTH, KNOB_HEIGHT);
        Shapes.pushScale(context, knob, 1 + 0.25f * grow);
        if(separated)
            Shapes.round(context, knob.x() - 1, knob.y() - 1, KNOB_WIDTH + 2, KNOB_HEIGHT + 2, 4, Theme.CARD);
        Shapes.round(context, knob.x(), knob.y() + 1, KNOB_WIDTH, KNOB_HEIGHT, 3, 0x4C000000);
        Shapes.round(context, knob, 3, Theme.KNOB);
        if(focused)
            Shapes.ring(context, knob, 3, Theme.ACCENT);
        context.popTransform();
    }

    @Override
    public void narrate(Narration narration){
        Message state = this.marked ? this.knobText() : this.text(this.values[0], this.values[1]);
        narration.title(this.isEnabled() ? state : WidgetText.disabled(state));
        narration.usage(this.marked ? Message.translatable("papyrus.widget.usage.range_default",
            "Use Left and Right to change the value, Space to switch between lowest, default and highest")
            : Message.translatable("papyrus.widget.usage.range", "Use Left and Right to change the value, Space to switch between the low and high end"));
    }
}
