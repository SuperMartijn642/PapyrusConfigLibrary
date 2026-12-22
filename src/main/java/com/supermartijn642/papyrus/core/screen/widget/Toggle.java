package com.supermartijn642.papyrus.core.screen.widget;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.AnimatedValue;
import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.KeyInput;
import com.supermartijn642.papyrus.api.screen.MouseInput;
import com.supermartijn642.papyrus.api.screen.Narration;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.api.screen.ScreenContext;
import com.supermartijn642.papyrus.api.screen.WidgetBase;

import java.util.Objects;
import java.util.function.Consumer;

/**
 * An on/off switch for booleans: a pill with a knob that slides over and stretches while pressed. Drawn against the
 * right of its bounds.
 */
public class Toggle extends WidgetBase {

    private static final int WIDTH = 26;
    private static final int TRACK_HEIGHT = 14;
    private static final int TRACK_RADIUS = 7;
    private static final int KNOB_SIZE = 10;
    private static final int KNOB_RADIUS = 4;
    private static final int KNOB_MARGIN = 2;
    private static final int KNOB_STRETCH = 3;
    private static final int KNOB_SHADOW = 0x40000000;
    private static final int SLIDE_MILLIS = 130;

    private final Consumer<Boolean> onChange;
    private final Interaction interaction = new Interaction();
    private final AnimatedValue knob;
    private boolean value;

    public Toggle(boolean value, Consumer<Boolean> onChange){
        this.value = value;
        this.onChange = Objects.requireNonNull(onChange);
        this.knob = new AnimatedValue(value ? 1 : 0, SLIDE_MILLIS, false);
    }

    public boolean getValue(){
        return this.value;
    }

    /**
     * Sets the value without calling the listener; the knob jumps.
     */
    public void setValue(boolean value){
        this.value = value;
        this.knob.jump(value ? 1 : 0);
    }

    @Override
    public int getPreferredWidth(){
        return WIDTH;
    }

    @Override
    public int getPreferredHeight(int width){
        return Theme.BUTTON_HEIGHT;
    }

    @Override
    public boolean isFocusable(){
        return this.isVisible() && this.isEnabled();
    }

    @Override
    public boolean mouseClicked(MouseInput input, boolean doubleClick){
        if(!input.isLeft() || !this.isHovered(input.x(), input.y()))
            return false;
        if(this.isEnabled()){
            Controls.requestFocus(this);
            Controls.playClick(this);
            this.flip();
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input){
        if(!this.isFocused() || !this.isEnabled())
            return false;
        if(input.isActivate()){
            this.flip();
            return true;
        }
        return false;
    }

    private void flip(){
        this.value = !this.value;
        this.interaction.press(this);
        ScreenContext context = this.getContext();
        if(context != null)
            this.knob.set(this.value ? 1 : 0, context.getClock());
        else
            this.knob.jump(this.value ? 1 : 0);
        this.onChange.accept(this.value);
        if(context != null)
            context.narrate(this);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY){
        Rect bounds = this.getBounds();
        boolean enabled = this.isEnabled();
        this.interaction.update(context, enabled && (this.isHovered(mouseX, mouseY) || Controls.isKeyboardFocus(this)));
        float hover = this.interaction.hover(), position = this.knob.get(context.getClock());

        int x = bounds.right() - WIDTH, y = bounds.y() + (bounds.height() - TRACK_HEIGHT) / 2;
        int off = Shapes.mix(Theme.TRACK_OFF, Theme.TEXT_MUTED, hover * 0.35f);
        int on = Shapes.mix(Theme.TRACK_ON, 0xFFFFFFFF, hover * 0.15f);
        Shapes.round(context, x, y, WIDTH, TRACK_HEIGHT, TRACK_RADIUS, Shapes.mix(off, on, position));

        int knobWidth = KNOB_SIZE + Math.round(this.interaction.press() * KNOB_STRETCH);
        int from = x + KNOB_MARGIN, to = x + WIDTH - KNOB_MARGIN - knobWidth;
        int knobX = from + Math.round((to - from) * position);
        Shapes.round(context, knobX, y + KNOB_MARGIN + 1, knobWidth, KNOB_SIZE, KNOB_RADIUS, KNOB_SHADOW);
        Shapes.round(context, knobX, y + KNOB_MARGIN, knobWidth, KNOB_SIZE, KNOB_RADIUS, Theme.KNOB);
        if(Controls.isKeyboardFocus(this))
            Shapes.ring(context, x - 1, y - 1, WIDTH + 2, TRACK_HEIGHT + 2, TRACK_RADIUS, Theme.FOCUS_OUTLINE);
    }

    @Override
    public void narrate(Narration narration){
        Message state = this.value ? WidgetText.ON : WidgetText.OFF;
        narration.title(this.isEnabled() ? state : WidgetText.disabled(state));
        narration.usage(WidgetText.USAGE_TOGGLE);
    }
}
