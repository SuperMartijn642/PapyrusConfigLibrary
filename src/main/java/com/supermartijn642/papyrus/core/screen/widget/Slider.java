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

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;

/**
 * A slider over a range with an optional step: a thin track with a knob and the value at its right, and a bubble with the
 * value above the knob while dragging. Arrow keys move one step (or 1% without a step), Page Up and Down ten, Home and
 * End to the ends. Drags call the drag listener at start and end, for undo groups.
 */
public class Slider extends WidgetBase {

    private static final int PREFERRED_WIDTH = 112;
    /**
     * The room for the value at the right of the track, more for long values.
     */
    private static final int VALUE_WIDTH = 48;
    /**
     * Short tracks jump over many values with every pixel. Where there's no room for this one, a number gets a field.
     */
    private static final int MINIMUM_TRACK_WIDTH = 40;
    private static final int KNOB_WIDTH = 8, KNOB_HEIGHT = 10;
    private static final int TRACK_HEIGHT = 4;
    private static final int BUBBLE_HEIGHT = 14;
    private static final int KNOB_MILLIS = 70;
    private static final int PAGE_STEPS = 10;
    private static final double PERCENT = 0.01;
    /**
     * The height with the ends of the range below the track. The track stays in the middle, in line with the row's name.
     */
    static final int ENDS_HEIGHT = 22;
    private static final int ENDS_OFFSET = 6;
    static final float ENDS_SCALE = 0.75f;
    private static final String NO_VALUE = "\u2013";
    private static final float DIMMED = 0.35f;

    private final double min, max, step;
    private final DoubleConsumer onChange;
    private final DoubleFunction<Message> text;
    private final AnimatedValue position = new AnimatedValue(0, KNOB_MILLIS, false);
    private final AnimatedValue hover = new AnimatedValue(0, Theme.HOVER_MILLIS, true);
    private final AnimatedValue held = new AnimatedValue(0, Theme.HOVER_MILLIS, true);
    private double value;
    private Consumer<Boolean> dragListener = dragging -> {
    };
    private Runnable editListener;
    private boolean dragging, drawn;
    private int valueWidth = -1, leastValueWidth = VALUE_WIDTH;
    private boolean ends;
    private Message alternative;
    private boolean showAlternative;

    /**
     * @param step 0 for none
     */
    public Slider(double min, double max, double step, double value, DoubleConsumer onChange, DoubleFunction<Message> text){
        this.min = min;
        this.max = Math.max(min, max);
        this.step = Math.max(0, step);
        this.onChange = Objects.requireNonNull(onChange);
        this.text = Objects.requireNonNull(text);
        this.value = this.clamp(value);
    }

    public double getValue(){
        return this.value;
    }

    /**
     * Sets the value without calling the listener.
     */
    public void setValue(double value){
        this.value = this.clamp(value);
    }

    /**
     * Called with true when a drag starts and false when it ends.
     */
    public Slider dragListener(Consumer<Boolean> listener){
        this.dragListener = Objects.requireNonNull(listener);
        return this;
    }

    /**
     * Called when the value text is clicked or Enter is pressed, to let the player type a value.
     */
    public Slider editListener(Runnable listener){
        this.editListener = listener;
        return this;
    }

    /**
     * Shows the lowest and highest value below the ends of the track, which makes the slider a bit higher.
     */
    public Slider showEnds(){
        this.ends = true;
        return this;
    }

    /**
     * What the narrator says instead of the value while the slider doesn't apply, like the name of a special number.
     */
    public Slider alternative(Message text){
        this.alternative = Objects.requireNonNull(text);
        return this;
    }

    /**
     * Dims the track and shows a dash for the value: the control beside the slider says what applies instead.
     */
    public void showAlternative(boolean show){
        this.showAlternative = show && this.alternative != null;
    }

    private Message valueText(){
        return this.showAlternative ? this.alternative : this.text.apply(this.value);
    }

    /**
     * Where a field to type the value in goes: over the value text, wide enough to type in.
     */
    public Rect getEditArea(){
        Rect bounds = this.getBounds();
        int width = Math.min(bounds.width(), Math.max(this.valueWidth(), 60));
        int height = Math.min(bounds.height(), Theme.BUTTON_HEIGHT);
        return new Rect(bounds.right() - width, bounds.y() + (bounds.height() - height) / 2, width, height);
    }

    /**
     * The value at a position along the track from 0 to 1, snapped to the step and clamped to the range.
     */
    public static double toValue(double fraction, double min, double max, double step){
        if(max <= min)
            return min;
        double clamped = Double.isNaN(fraction) ? 0 : Math.max(0, Math.min(1, fraction));
        double result = min + clamped * (max - min);
        if(step > 0)
            result = min + Math.min(Math.round((result - min) / step), Math.floor((max - min) / step + 1e-9)) * step;
        result = Math.max(min, Math.min(max, result));
        if(Math.abs(result) < 1e9)
            result = Math.round(result * 1e9) / 1e9;
        return Math.max(min, Math.min(max, result));
    }

    /**
     * The position along the track from 0 to 1 of a value, clamped.
     */
    public static double toFraction(double value, double min, double max){
        if(max <= min)
            return 0;
        return Math.max(0, Math.min(1, (value - min) / (max - min)));
    }

    private double clamp(double value){
        return Math.max(this.min, Math.min(this.max, value));
    }

    /**
     * Gives sliders below each other the same room for their values, so their tracks are equally long.
     */
    public static void alignValues(List<Slider> sliders){
        int widest = VALUE_WIDTH;
        for(Slider slider : sliders)
            widest = Math.max(widest, slider.textWidth());
        for(Slider slider : sliders)
            slider.leastValueWidth = widest;
    }

    private int valueWidth(){
        return Math.max(this.leastValueWidth, this.textWidth());
    }

    /**
     * Wide enough for the values at both ends of the range.
     */
    private int textWidth(){
        if(this.valueWidth >= 0)
            return this.valueWidth;
        int widest = Math.max(Controls.textWidth(this, this.text.apply(this.min)), Controls.textWidth(this, this.text.apply(this.max)));
        int width = widest + 6;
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
        return MINIMUM_TRACK_WIDTH + this.valueWidth();
    }

    @Override
    public int getPreferredHeight(int width){
        return this.ends ? ENDS_HEIGHT : Theme.BUTTON_HEIGHT;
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
            this.dragging = true;
            this.dragListener.accept(true);
            this.setFromMouse(input.x());
        }
        return true;
    }

    @Override
    public boolean mouseDragged(MouseInput input, double dragX, double dragY){
        if(!this.dragging)
            return false;
        this.setFromMouse(input.x());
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

    private int trackWidth(){
        return Math.max(KNOB_WIDTH + 1, this.getBounds().width() - this.valueWidth());
    }

    private void setFromMouse(double mouseX){
        // The knob stays within the track, so its center has half a knob of room at both ends
        double fraction = (mouseX - this.getBounds().x() - KNOB_WIDTH / 2.0) / (this.trackWidth() - KNOB_WIDTH);
        this.change(toValue(fraction, this.min, this.max, this.step));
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
            this.change(this.min);
        else if(input.is(Keys.END))
            this.change(toValue(1, this.min, this.max, this.step));
        else if((input.is(Keys.ENTER) || input.is(Keys.KEYPAD_ENTER)) && this.editListener != null)
            this.editListener.run();
        else
            return false;
        return true;
    }

    private void nudge(double amount){
        double fraction = toFraction(this.value + amount, this.min, this.max);
        this.change(toValue(fraction, this.min, this.max, this.step));
    }

    private void change(double value){
        value = this.clamp(value);
        if(value == this.value)
            return;
        this.value = value;
        this.onChange.accept(value);
        ScreenContext context = this.getContext();
        if(context != null && !this.dragging)
            context.narrate(this);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY){
        Rect bounds = this.getBounds();
        AnimationClock clock = context.getClock();
        TextMetrics metrics = context.getText();
        boolean enabled = this.isEnabled();
        boolean highlighted = enabled && (this.dragging || this.isHovered(mouseX, mouseY) || Controls.isKeyboardFocus(this));

        float fraction = (float)toFraction(this.value, this.min, this.max);
        if(!this.drawn){
            this.drawn = true;
            this.position.jump(fraction);
            this.hover.jump(highlighted ? 1 : 0);
        }
        this.position.set(fraction, clock);
        this.hover.set(highlighted ? 1 : 0, clock);
        this.held.set(this.dragging ? 1 : 0, clock);
        float hovered = this.hover.get(clock), pressed = this.held.get(clock);

        int trackWidth = this.trackWidth();
        int knobX = bounds.x() + KNOB_WIDTH / 2 + Math.round((trackWidth - KNOB_WIDTH) * this.position.get(clock));
        int trackY = bounds.y() + (bounds.height() - TRACK_HEIGHT) / 2;
        float strength = this.showAlternative ? DIMMED : 1;
        Shapes.round(context, bounds.x(), trackY, knobX - bounds.x(), TRACK_HEIGHT, 2, Shapes.withAlpha(Theme.ACCENT, strength), Shapes.LEFT);
        Shapes.round(context, knobX, trackY, bounds.x() + trackWidth - knobX, TRACK_HEIGHT, 2, Shapes.withAlpha(Theme.TRACK_OFF, strength), Shapes.RIGHT);

        if(this.ends && !this.showAlternative)
            drawEnds(context, bounds, trackWidth, metrics.translate(this.text.apply(this.min)), metrics.translate(this.text.apply(this.max)), hovered);

        int knobY = bounds.y() + (bounds.height() - KNOB_HEIGHT) / 2;
        Rect knob = new Rect(knobX - KNOB_WIDTH / 2, knobY, KNOB_WIDTH, KNOB_HEIGHT);
        Shapes.pushScale(context, knob, 1 + 0.25f * (hovered * 0.5f + pressed * 0.5f));
        Shapes.round(context, knob.x(), knob.y() + 1, KNOB_WIDTH, KNOB_HEIGHT, 3, Shapes.withAlpha(0x4C000000, strength));
        Shapes.round(context, knob, 3, Shapes.withAlpha(Theme.KNOB, strength));
        context.popTransform();

        String value = this.showAlternative ? NO_VALUE : metrics.translate(this.valueText());
        String shown = metrics.shorten(value, this.valueWidth() - 2);
        int colour = this.showAlternative ? Theme.TEXT_MUTED : Shapes.mix(Theme.TEXT_MUTED, Theme.TEXT, 0.4f + 0.6f * hovered);
        context.text(shown, bounds.right() - metrics.width(shown), Controls.centerTextY(context, bounds.y(), bounds.height()), colour, false);
        Controls.focusOutline(context, this, bounds);

        if(pressed > 0.05f)
            drawBubble(context, value, knobX, bounds.y() + bounds.height() / 2, pressed);
    }

    /**
     * Draws the ends of the range in small text below the track. Leaves them out when they'd touch each other.
     *
     * @param hovered how far the hover effect is in, 0 to 1
     */
    static void drawEnds(DrawContext context, Rect bounds, int trackWidth, String low, String high, float hovered){
        drawEnds(context, bounds.x(), bounds.y() + bounds.height() / 2 + ENDS_OFFSET, trackWidth, low, high, hovered);
    }

    static void drawEnds(DrawContext context, int x, int y, int trackWidth, String low, String high, float hovered){
        TextMetrics metrics = context.getText();
        low = withoutTrailingZeros(low);
        high = withoutTrailingZeros(high);
        float lowWidth = metrics.width(low) * ENDS_SCALE, highWidth = metrics.width(high) * ENDS_SCALE;
        if(lowWidth + highWidth + 4 > trackWidth)
            return;
        int colour = Shapes.mix(Theme.TEXT_DISABLED, Theme.TEXT_MUTED, hovered);
        drawEnd(context, low, x + 1, y, colour);
        drawEnd(context, high, x + trackWidth - highWidth, y, colour);
    }

    /**
     * Shortens a plain decimal number, so '2.00' becomes '2' and '0.10' becomes '0.1'. Other text stays as it is.
     */
    static String withoutTrailingZeros(String text){
        if(!text.matches("-?\\d+\\.\\d+"))
            return text;
        int end = text.length();
        while(text.charAt(end - 1) == '0')
            end--;
        return text.substring(0, text.charAt(end - 1) == '.' ? end - 1 : end);
    }

    private static void drawEnd(DrawContext context, String text, float x, float y, int colour){
        context.pushTransform();
        context.translate(x, y);
        context.scale(ENDS_SCALE, ENDS_SCALE);
        context.text(text, 0, 0, colour, false);
        context.popTransform();
    }

    /**
     * Draws the bubble with the value above a knob, or below it in the top row of a scrolled view.
     *
     * @param centerY the middle of the knob
     * @param shown   how far the bubble is in, 0 to 1
     */
    static void drawBubble(DrawContext context, String text, int knobX, int centerY, float shown){
        int textWidth = context.getText().width(text);
        int width = textWidth + 10;
        int x = Math.max(2, Math.min(context.getScreenWidth() - width - 2, knobX - width / 2));
        int y = centerY - BUBBLE_HEIGHT - 10 - Math.round(3 * shown);
        if(y < ScrollPanel.getViewTop())
            y = centerY + 10 + Math.round(3 * shown);
        Shapes.round(context, x, y, width, BUBBLE_HEIGHT, 3, Shapes.withAlpha(Theme.BUBBLE, shown));
        context.text(text, x + 5, Controls.centerTextY(context, y, BUBBLE_HEIGHT), Shapes.withAlpha(Theme.TEXT, shown), false);
    }

    @Override
    public void narrate(Narration narration){
        Message state = this.valueText();
        narration.title(this.isEnabled() ? state : WidgetText.disabled(state));
        narration.usage(WidgetText.USAGE_SLIDER);
    }
}
