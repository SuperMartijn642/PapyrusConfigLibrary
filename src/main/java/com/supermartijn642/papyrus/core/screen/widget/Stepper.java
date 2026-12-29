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
import java.util.function.IntConsumer;

/**
 * A number between a minus and a plus button. Holding a button repeats it, and the number moves up or down when it
 * changes. With the keyboard, Left and Right step once and Page Up and Page Down ten times. The widget only shows the
 * number; its owner changes it.
 */
public class Stepper extends WidgetBase {

    private static final int PREFERRED_WIDTH = 84;
    private static final int MAX_WIDTH = 140;
    private static final int BUTTON_WIDTH = 16;
    private static final long REPEAT_DELAY_MILLIS = 350;
    private static final long REPEAT_MILLIS = 60;
    private static final int BUMP_PIXELS = 6;
    private static final int PAGE_STEPS = 10;

    private final IntConsumer onStep;
    private final AnimatedValue bump = new AnimatedValue(0, Theme.SLIDE_MILLIS, false);
    private final Interaction down = new Interaction();
    private final Interaction up = new Interaction();
    private Consumer<Boolean> holdListener = holding -> {
    };
    private Runnable editListener;
    private double value;
    private String text = "";
    /**
     * The direction of the button the mouse holds, or 0.
     */
    private int held;
    private long nextRepeat;
    private boolean drawn;
    private boolean dimmed;
    /**
     * The lowest and highest number, shown below the buttons; null where the number has no such end.
     */
    private Message lowest, highest;

    /**
     * @param onStep gets the number of steps, negative downwards
     */
    public Stepper(IntConsumer onStep){
        this.onStep = Objects.requireNonNull(onStep);
    }

    /**
     * Sets the number shown.
     *
     * @param value the number, to tell which way it changed
     */
    public void setValue(double value, String text){
        ScreenContext context = this.getContext();
        if(this.drawn && context != null && value != this.value && !text.equals(this.text)){
            this.bump.jump(value > this.value ? 1 : -1);
            this.bump.set(0, context.getClock());
        }
        this.value = value;
        this.text = Objects.requireNonNull(text);
    }

    public String getText(){
        return this.text;
    }

    /**
     * Shows the lowest and highest number in small text below, like the ends of a slider.
     *
     * @param lowest  null when there is no lowest number
     * @param highest null when there is no highest number
     */
    public Stepper showEnds(Message lowest, Message highest){
        this.lowest = lowest;
        this.highest = highest;
        return this;
    }

    private boolean hasEnds(){
        return this.lowest != null || this.highest != null;
    }

    /**
     * Draws the buttons faded, for a number that doesn't apply right now.
     */
    public void setDimmed(boolean dimmed){
        this.dimmed = dimmed;
    }

    /**
     * Called with true when the mouse starts holding a button and false when it lets go, for undo groups.
     */
    public Stepper holdListener(Consumer<Boolean> listener){
        this.holdListener = Objects.requireNonNull(listener);
        return this;
    }

    /**
     * Called when the number is clicked or Enter is pressed, to let the player type it.
     */
    public Stepper editListener(Runnable listener){
        this.editListener = listener;
        return this;
    }

    /**
     * Where a field to type the number in goes: between the buttons.
     */
    public Rect getEditArea(){
        Rect bounds = this.getBounds();
        Rect box = this.box();
        return new Rect(box.x() + BUTTON_WIDTH, box.y(), Math.max(0, box.width() - 2 * BUTTON_WIDTH), box.height());
    }

    /**
     * The buttons and the number between them, without the ends below.
     */
    private Rect box(){
        Rect bounds = this.getBounds();
        return this.hasEnds() ? new Rect(bounds.x(), bounds.y(), bounds.width(), Math.min(bounds.height(), Theme.BUTTON_HEIGHT)) : bounds;
    }

    @Override
    public int getPreferredWidth(){
        int needed = Controls.textWidth(this, this.text) + 2 * BUTTON_WIDTH + 8;
        if(this.hasEnds())
            needed = Math.max(needed, this.endsWidth());
        return Math.max(PREFERRED_WIDTH, Math.min(MAX_WIDTH, needed));
    }

    /**
     * How wide the control has to be for the two ends not to touch.
     */
    private int endsWidth(){
        ScreenContext context = this.getContext();
        if(context == null)
            return 0;
        TextMetrics metrics = context.getText();
        int width = 0;
        if(this.lowest != null)
            width += metrics.width(metrics.translate(this.lowest));
        if(this.highest != null)
            width += metrics.width(metrics.translate(this.highest));
        return (int)Math.ceil(width * Slider.ENDS_SCALE) + 8;
    }

    @Override
    public int getMinimumWidth(){
        return 2 * BUTTON_WIDTH + 18;
    }

    @Override
    public int getPreferredHeight(int width){
        return this.hasEnds() ? Slider.ENDS_HEIGHT : Theme.BUTTON_HEIGHT;
    }

    @Override
    public boolean isFocusable(){
        return this.isVisible() && this.isEnabled();
    }

    @Override
    public void detach(){
        this.release();
        super.detach();
    }

    private void release(){
        if(this.held != 0){
            this.held = 0;
            this.holdListener.accept(false);
        }
    }

    /**
     * The direction of the button under the mouse, or 0.
     */
    private int buttonAt(double mouseX, double mouseY){
        if(!this.isHovered(mouseX, mouseY))
            return 0;
        Rect bounds = this.box();
        if(mouseY >= bounds.bottom())
            return 0;
        if(mouseX < bounds.x() + BUTTON_WIDTH)
            return -1;
        return mouseX >= bounds.right() - BUTTON_WIDTH ? 1 : 0;
    }

    @Override
    public boolean mouseClicked(MouseInput input, boolean doubleClick){
        if(!input.isLeft() || !this.isHovered(input.x(), input.y()))
            return false;
        if(!this.isEnabled())
            return true;
        int direction = this.buttonAt(input.x(), input.y());
        if(direction == 0){
            if(this.editListener != null)
                this.editListener.run();
            return true;
        }
        Controls.requestFocus(this);
        Controls.playClick(this);
        (direction < 0 ? this.down : this.up).press(this);
        this.release();
        this.held = direction;
        this.nextRepeat = Controls.millis(this) + REPEAT_DELAY_MILLIS;
        this.holdListener.accept(true);
        this.onStep.accept(direction);
        return true;
    }

    @Override
    public boolean mouseReleased(MouseInput input){
        boolean was = this.held != 0;
        this.release();
        return was;
    }

    @Override
    public boolean keyPressed(KeyInput input){
        if(!this.isFocused() || !this.isEnabled())
            return false;
        if(input.is(Keys.LEFT))
            this.stepByKey(-1);
        else if(input.is(Keys.RIGHT))
            this.stepByKey(1);
        else if(input.is(Keys.PAGE_UP))
            this.stepByKey(PAGE_STEPS);
        else if(input.is(Keys.PAGE_DOWN))
            this.stepByKey(-PAGE_STEPS);
        else if((input.is(Keys.ENTER) || input.is(Keys.KEYPAD_ENTER)) && this.editListener != null)
            this.editListener.run();
        else
            return false;
        return true;
    }

    private void stepByKey(int steps){
        this.onStep.accept(steps);
        ScreenContext context = this.getContext();
        if(context != null)
            context.narrate(this);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY){
        Rect bounds = this.box();
        AnimationClock clock = context.getClock();
        TextMetrics metrics = context.getText();
        this.drawn = true;

        int over = this.isEnabled() ? this.buttonAt(mouseX, mouseY) : 0;
        if(this.held != 0 && over == this.held && clock.getMillis() >= this.nextRepeat){
            this.nextRepeat = Math.max(this.nextRepeat + REPEAT_MILLIS, clock.getMillis() + 1);
            this.onStep.accept(this.held);
        }

        Controls.well(context, bounds);
        this.drawButton(context, bounds.x(), this.down, over < 0, false);
        this.drawButton(context, bounds.right() - BUTTON_WIDTH, this.up, over > 0, true);

        Rect middle = this.getEditArea();
        String shown = metrics.shorten(this.text, Math.max(0, middle.width() - 2));
        int y = Controls.centerTextY(context, bounds.y(), bounds.height()) - Math.round(this.bump.get(clock) * BUMP_PIXELS);
        context.pushClip(middle);
        context.text(shown, middle.x() + (middle.width() - metrics.width(shown)) / 2, y, Theme.TEXT, false);
        context.popClip();
        Controls.focusOutline(context, this, bounds);
        // Like the ends of a slider, hidden while the number doesn't apply
        if(this.hasEnds() && !this.dimmed)
            Slider.drawEnds(context, this.getBounds().x(), bounds.bottom() + 1, bounds.width(),
                this.lowest == null ? "" : metrics.translate(this.lowest), this.highest == null ? "" : metrics.translate(this.highest),
                this.isHovered(mouseX, mouseY) ? 1 : 0);
    }

    private void drawButton(DrawContext context, int x, Interaction interaction, boolean hovered, boolean plus){
        interaction.update(context, hovered);
        float hover = interaction.hover();
        int pushed = Math.round(interaction.press());
        int y = this.box().y() + (this.box().height() - BUTTON_WIDTH) / 2 + pushed;
        float strength = this.dimmed ? 0.35f : 1;
        Shapes.round(context, x + 1, y + 1, BUTTON_WIDTH - 2, BUTTON_WIDTH - 2 - pushed, Theme.RADIUS,
            Shapes.withAlpha(Shapes.mix(Theme.TRACK_OFF, Theme.ACCENT, hover), strength));
        int colour = Shapes.withAlpha(Shapes.mix(Theme.TEXT, Theme.TEXT_ON_ACCENT, hover), strength);
        // The sign is an odd number of pixels wide in a circle that is even, so its center needs half a pixel
        context.pushTransform();
        context.translate(0.5f, 0.5f);
        context.fill(x + 4, y + 7, 7, 1, colour);
        if(plus){
            context.fill(x + 7, y + 4, 1, 3, colour);
            context.fill(x + 7, y + 8, 1, 3, colour);
        }
        context.popTransform();
    }

    @Override
    public void narrate(Narration narration){
        Message state = Message.literal(this.text);
        narration.title(this.isEnabled() ? state : WidgetText.disabled(state));
        narration.usage(WidgetText.USAGE_SLIDER);
    }
}
