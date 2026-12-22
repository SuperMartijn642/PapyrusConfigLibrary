package com.supermartijn642.papyrus.core.screen.widget;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.AnimatedValue;
import com.supermartijn642.papyrus.api.screen.AnimationClock;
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
 * A checkbox with a label, for options inside dialogs and pickers (the "Changed only" and "Advanced" filters). The box
 * fills with the accent colour and the check mark pops in.
 */
public class Checkbox extends WidgetBase {

    private static final int BOX_SIZE = 12;
    private static final int BOX_RADIUS = 3;
    /**
     * Room around the box for the focus outline.
     */
    private static final int OUTLINE = 1;
    private static final int GAP = 4;
    private static final float DISABLED_ALPHA = 0.4f;

    private final Message label;
    private final Consumer<Boolean> onChange;
    private final Interaction interaction = new Interaction();
    private final AnimatedValue fill, pop;
    private boolean value;

    public Checkbox(Message label, boolean value, Consumer<Boolean> onChange){
        this.label = Objects.requireNonNull(label);
        this.value = value;
        this.onChange = Objects.requireNonNull(onChange);
        this.fill = new AnimatedValue(value ? 1 : 0, Theme.HOVER_MILLIS, true);
        this.pop = new AnimatedValue(value ? 1 : 0, Theme.PRESS_MILLIS, false);
    }

    public boolean getValue(){
        return this.value;
    }

    /**
     * Sets the value without calling the listener.
     */
    public void setValue(boolean value){
        this.value = value;
        this.fill.jump(value ? 1 : 0);
        this.pop.jump(value ? 1 : 0);
    }

    @Override
    public int getPreferredWidth(){
        return BOX_SIZE + OUTLINE * 2 + GAP + Controls.textWidth(this, this.label);
    }

    @Override
    public int getMinimumWidth(){
        return BOX_SIZE + OUTLINE * 2 + GAP + 16;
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
        if(this.isFocused() && this.isEnabled() && input.isActivate()){
            this.flip();
            return true;
        }
        return false;
    }

    private void flip(){
        this.value = !this.value;
        this.interaction.press(this);
        ScreenContext context = this.getContext();
        if(context != null){
            this.fill.set(this.value ? 1 : 0, context.getClock());
            this.pop.set(this.value ? 1 : 0, context.getClock());
        }else{
            this.fill.jump(this.value ? 1 : 0);
            this.pop.jump(this.value ? 1 : 0);
        }
        this.onChange.accept(this.value);
        if(context != null)
            context.narrate(this);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY){
        Rect bounds = this.getBounds();
        AnimationClock clock = context.getClock();
        boolean enabled = this.isEnabled();
        this.interaction.update(context, enabled && (this.isHovered(mouseX, mouseY) || Controls.isKeyboardFocus(this)));
        float hover = this.interaction.hover(), filled = this.fill.get(clock), popped = this.pop.get(clock);
        Rect box = new Rect(bounds.x() + OUTLINE, bounds.y() + (bounds.height() - BOX_SIZE) / 2, BOX_SIZE, BOX_SIZE);

        if(!enabled)
            context.pushAlpha(DISABLED_ALPHA);
        Shapes.pushScale(context, box, this.interaction.scale());
        int empty = Shapes.mix(Theme.WELL, Theme.WELL_HOVER, hover);
        Shapes.round(context, box, BOX_RADIUS, Shapes.mix(empty, Shapes.mix(Theme.ACCENT, 0xFFFFFFFF, hover * 0.15f), filled));
        int edge = Shapes.mix(Theme.TRACK_OFF, Theme.TEXT_MUTED, hover);
        Shapes.ring(context, box, BOX_RADIUS, Shapes.withAlpha(edge, 1 - filled));
        if(filled > 0){
            // Overshoots a little on the way in
            Shapes.pushScale(context, box, 0.4f + 0.6f * popped + 0.2f * (float)Math.sin(popped * Math.PI));
            Icons.draw(context, Theme.ICON_CHECK, box.x(), box.y(), BOX_SIZE, Shapes.withAlpha(Theme.TEXT_ON_ACCENT, filled));
            context.popTransform();
        }
        context.popTransform();
        if(!enabled)
            context.popAlpha();

        int textX = box.right() + OUTLINE + GAP;
        String shown = context.getText().shorten(context.getText().translate(this.label), Math.max(0, bounds.right() - textX));
        context.text(shown, textX, Controls.centerTextY(context, bounds.y(), bounds.height()),
            enabled ? Theme.TEXT : Theme.TEXT_DISABLED, false);
        Controls.focusOutline(context, this, new Rect(box.x() - OUTLINE, box.y() - OUTLINE, BOX_SIZE + OUTLINE * 2, BOX_SIZE + OUTLINE * 2));
    }

    @Override
    public void narrate(Narration narration){
        narration.title(WidgetText.checked(this.label, this.value));
        narration.usage(WidgetText.USAGE_CHECKBOX);
    }
}
