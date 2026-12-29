package com.supermartijn642.papyrus.core.screen.widget;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.AnimatedValue;
import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.KeyInput;
import com.supermartijn642.papyrus.api.screen.MouseInput;
import com.supermartijn642.papyrus.api.screen.Narration;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.api.screen.ScreenContext;
import com.supermartijn642.papyrus.api.screen.TextMetrics;
import com.supermartijn642.papyrus.api.screen.WidgetBase;

import java.util.Objects;
import java.util.function.Consumer;

/**
 * A small pill with a label that is switched on and off, like 'No limit' next to a number.
 */
public class ToggleChip extends WidgetBase {

    private static final int HEIGHT = 14;
    private static final int PADDING = 5;
    private static final int DOT = 6;
    private static final int DOT_GAP = 4;
    private static final int MAX_WIDTH = 130;
    private static final int SWITCH_MILLIS = 130;

    private final Message label;
    private final Consumer<Boolean> onChange;
    private final Interaction interaction = new Interaction();
    private final AnimatedValue fill;
    private boolean on;

    public ToggleChip(Message label, boolean on, Consumer<Boolean> onChange){
        this.label = Objects.requireNonNull(label);
        this.on = on;
        this.onChange = Objects.requireNonNull(onChange);
        this.fill = new AnimatedValue(on ? 1 : 0, SWITCH_MILLIS, false);
    }

    public boolean isOn(){
        return this.on;
    }

    /**
     * Sets the state without calling the listener.
     */
    public void setOn(boolean on){
        if(this.on == on)
            return;
        this.on = on;
        ScreenContext context = this.getContext();
        if(context != null)
            this.fill.set(on ? 1 : 0, context.getClock());
        else
            this.fill.jump(on ? 1 : 0);
    }

    @Override
    public int getPreferredWidth(){
        return Math.min(MAX_WIDTH, 2 * PADDING + DOT + DOT_GAP + Controls.textWidth(this, this.label));
    }

    @Override
    public int getMinimumWidth(){
        return Math.min(this.getPreferredWidth(), 40);
    }

    @Override
    public int getPreferredHeight(int width){
        return HEIGHT;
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
        if(!this.isFocused() || !this.isEnabled() || !input.isActivate())
            return false;
        this.flip();
        return true;
    }

    private void flip(){
        this.setOn(!this.on);
        this.interaction.press(this);
        this.onChange.accept(this.on);
        ScreenContext context = this.getContext();
        if(context != null)
            context.narrate(this);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY){
        Rect bounds = this.getBounds();
        boolean enabled = this.isEnabled();
        this.interaction.update(context, enabled && (this.isHovered(mouseX, mouseY) || Controls.isKeyboardFocus(this)));
        float hover = this.interaction.hover(), filled = this.fill.get(context.getClock());
        TextMetrics metrics = context.getText();

        int off = Shapes.mix(Theme.TRACK_OFF, Theme.TEXT_MUTED, hover * 0.3f);
        int lit = Shapes.mix(Theme.TRACK_ON, 0xFFFFFFFF, hover * 0.15f);
        int background = Shapes.mix(off, lit, filled);
        Shapes.round(context, bounds, HEIGHT / 2, enabled ? background : Shapes.withAlpha(background, 0.5f));
        int text = Shapes.mix(Shapes.mix(Theme.TEXT_MUTED, Theme.TEXT, 0.4f + 0.6f * hover), Theme.TEXT_ON_ACCENT, filled);
        if(!enabled)
            text = Shapes.mix(Theme.TEXT_DISABLED, text, filled);

        // A ring that fills up while switching on
        int dotY = bounds.y() + (bounds.height() - DOT) / 2;
        Shapes.round(context, bounds.x() + PADDING, dotY, DOT, DOT, DOT / 2, text);
        if(filled < 0.99f)
            Shapes.round(context, bounds.x() + PADDING + 1, dotY + 1, DOT - 2, DOT - 2, DOT / 2 - 1, Shapes.withAlpha(background, 1 - filled));

        int textX = bounds.x() + PADDING + DOT + DOT_GAP;
        String shown = metrics.shorten(metrics.translate(this.label), Math.max(0, bounds.right() - PADDING + 1 - textX));
        context.text(shown, textX, Controls.centerTextY(context, bounds.y(), bounds.height()), text, false);
        if(Controls.isKeyboardFocus(this))
            Shapes.ring(context, bounds.x() - 1, bounds.y() - 1, bounds.width() + 2, bounds.height() + 2, HEIGHT / 2, Theme.FOCUS_OUTLINE);
    }

    @Override
    public void narrate(Narration narration){
        Message state = WidgetText.value(this.label, this.on ? WidgetText.ON : WidgetText.OFF);
        narration.title(this.isEnabled() ? state : WidgetText.disabled(state));
        narration.usage(WidgetText.USAGE_TOGGLE);
    }
}
