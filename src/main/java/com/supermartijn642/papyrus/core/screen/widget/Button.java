package com.supermartijn642.papyrus.core.screen.widget;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.KeyInput;
import com.supermartijn642.papyrus.api.screen.MouseInput;
import com.supermartijn642.papyrus.api.screen.Narration;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.api.screen.WidgetBase;

import java.util.Objects;

/**
 * A text button with a rounded face, as wide as its label plus padding and 16 pixels high. It grows a little under the
 * mouse and gives way when pressed. Activates on click, Enter and Space.
 */
public class Button extends WidgetBase {

    private static final int PADDING = 8;
    private static final int LABEL_INSET = 2;
    private static final int MINIMUM_WIDTH = 24;

    private final Runnable action;
    private final Interaction interaction = new Interaction();
    private Message label;
    private int fixedWidth = -1;
    private boolean primary;

    public Button(Message label, Runnable action){
        this.label = Objects.requireNonNull(label);
        this.action = Objects.requireNonNull(action);
    }

    public void setLabel(Message label){
        this.label = Objects.requireNonNull(label);
    }

    public Message getLabel(){
        return this.label;
    }

    /**
     * A fixed width instead of the label's width plus padding.
     */
    public Button width(int width){
        this.fixedWidth = width;
        return this;
    }

    /**
     * Makes this the main action, which gets the accent colour.
     */
    public Button primary(){
        this.primary = true;
        return this;
    }

    public boolean isPrimary(){
        return this.primary;
    }

    /**
     * Runs the button's action as a click would, if the button is enabled.
     */
    public void press(){
        if(this.isEnabled() && this.isVisible())
            this.activate();
    }

    protected void activate(){
        this.interaction.press(this);
        this.action.run();
    }

    @Override
    public int getPreferredWidth(){
        return this.fixedWidth > 0 ? this.fixedWidth : Controls.textWidth(this, this.label) + PADDING * 2;
    }

    @Override
    public int getMinimumWidth(){
        return Math.min(this.getPreferredWidth(), MINIMUM_WIDTH);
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
            this.activate();
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input){
        if(this.isFocused() && this.isEnabled() && input.isActivate()){
            this.activate();
            return true;
        }
        return false;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY){
        Rect bounds = this.getBounds();
        boolean enabled = this.isEnabled();
        this.interaction.update(context, enabled && (this.isHovered(mouseX, mouseY) || Controls.isKeyboardFocus(this)));

        Shapes.pushScale(context, bounds, this.interaction.scale());
        Controls.buttonFace(context, bounds, enabled, this.primary, this.interaction.hover());
        int colour = !enabled ? Theme.TEXT_DISABLED : this.primary ? Theme.TEXT_ON_ACCENT : Theme.TEXT;
        Controls.centeredLabel(context, this.label, bounds.inset(LABEL_INSET, 0, LABEL_INSET, 0), colour, false);
        Controls.focusOutline(context, this, bounds);
        context.popTransform();
    }

    @Override
    public void narrate(Narration narration){
        narration.title(this.isEnabled() ? this.label : WidgetText.disabled(this.label));
        narration.usage(WidgetText.USAGE_BUTTON);
    }
}
