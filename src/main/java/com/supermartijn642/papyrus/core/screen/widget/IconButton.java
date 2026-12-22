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
import net.minecraft.resources.ResourceLocation;

import java.util.Objects;

/**
 * A square button showing an icon, with the name as its tooltip and narration. 16 by 16 unless sized otherwise, and
 * transparent until hovered. Icons of {@link Theme} are drawn by {@link Icons}; other sprites come from the GUI atlas.
 */
public class IconButton extends WidgetBase {

    private static final int ICON_INSET = 2;
    private static final int SPIN_MILLIS = 260;
    private static final float QUARTER_TURN = (float)(Math.PI / 2), FULL_TURN = (float)(Math.PI * 2);

    private final Message name;
    private final Runnable action;
    private final Interaction interaction = new Interaction();
    private final AnimatedValue activity = new AnimatedValue(0, Theme.HOVER_MILLIS, true);
    private final AnimatedValue tilt = new AnimatedValue(0, Theme.HOVER_MILLIS, false);
    private final AnimatedValue spin = new AnimatedValue(0, SPIN_MILLIS, false);
    private ResourceLocation sprite;
    private int size = Theme.BUTTON_HEIGHT;
    private int tint = Theme.TEXT_MUTED;
    private boolean spinOnHover, spinOnPress;
    private boolean toggles, active, drawn;

    public IconButton(ResourceLocation sprite, Message name, Runnable action){
        this.sprite = Objects.requireNonNull(sprite);
        this.name = Objects.requireNonNull(name);
        this.action = Objects.requireNonNull(action);
        this.setTooltip(name);
    }

    public IconButton size(int size){
        this.size = size;
        return this;
    }

    /**
     * The icon's colour while the player has coloured icons on; without one it's grey.
     */
    public IconButton tint(int colour){
        this.tint = colour;
        return this;
    }

    /**
     * Turns the icon a quarter while hovered, for close buttons.
     */
    public IconButton spinOnHover(){
        this.spinOnHover = true;
        return this;
    }

    /**
     * Turns the icon once around, counterclockwise, when pressed, for reset buttons.
     */
    public IconButton spinOnPress(){
        this.spinOnPress = true;
        return this;
    }

    /**
     * Marks the button as switched on, for filter buttons. A button this was called on also narrates its state.
     */
    public void setActive(boolean active){
        this.toggles = true;
        this.active = active;
    }

    public boolean isActive(){
        return this.active;
    }

    public void setSprite(ResourceLocation sprite){
        this.sprite = Objects.requireNonNull(sprite);
    }

    public Message getName(){
        return this.name;
    }

    @Override
    public int getPreferredWidth(){
        return this.size;
    }

    @Override
    public int getPreferredHeight(int width){
        return this.size;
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

    private void activate(){
        this.interaction.press(this);
        ScreenContext context = this.getContext();
        if(this.spinOnPress && context != null){
            this.spin.jump(0);
            this.spin.set(1, context.getClock());
        }
        this.action.run();
        context = this.getContext();
        if(this.toggles && context != null)
            context.narrate(this);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY){
        Rect bounds = this.getBounds();
        AnimationClock clock = context.getClock();
        boolean enabled = this.isEnabled();
        boolean highlighted = enabled && (this.isHovered(mouseX, mouseY) || Controls.isKeyboardFocus(this));
        this.interaction.update(context, highlighted);
        float hover = this.interaction.hover();
        if(!this.drawn){
            this.activity.jump(this.active ? 1 : 0);
            this.drawn = true;
        }else
            this.activity.set(this.active ? 1 : 0, clock);
        float on = this.activity.get(clock);
        this.tilt.set(this.spinOnHover && highlighted ? 1 : 0, clock);

        Shapes.pushScale(context, bounds, this.interaction.scale());
        int accented = Shapes.mix(Theme.ROW_SELECTED, Shapes.withAlpha(Theme.ACCENT, 0.33f), hover);
        Shapes.round(context, bounds, Theme.RADIUS, Shapes.mix(Shapes.withAlpha(Theme.TRACK_OFF, hover), accented, on));
        int colour = enabled ? Shapes.mix(Shapes.mix(Theme.tint(this.tint), Theme.TEXT, hover), Theme.ACCENT, on) : Theme.TEXT_DISABLED;
        int icon = Math.min(bounds.width(), bounds.height()) - ICON_INSET * 2;
        Rect area = new Rect(bounds.x() + (bounds.width() - icon) / 2, bounds.y() + (bounds.height() - icon) / 2, icon, icon);
        Shapes.pushRotation(context, area, this.tilt.get(clock) * QUARTER_TURN - this.spin.get(clock) * FULL_TURN);
        Icons.draw(context, this.sprite, area.x(), area.y(), icon, colour);
        context.popTransform();
        Controls.focusOutline(context, this, bounds);
        context.popTransform();
    }

    @Override
    public void narrate(Narration narration){
        Message title = this.toggles ? WidgetText.value(this.name, this.active ? WidgetText.ON : WidgetText.OFF) : this.name;
        narration.title(this.isEnabled() ? title : WidgetText.disabled(title));
        narration.usage(WidgetText.USAGE_BUTTON);
    }
}
