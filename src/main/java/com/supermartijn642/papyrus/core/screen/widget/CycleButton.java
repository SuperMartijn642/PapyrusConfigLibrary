package com.supermartijn642.papyrus.core.screen.widget;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.AnimatedValue;
import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.KeyInput;
import com.supermartijn642.papyrus.api.screen.Keys;
import com.supermartijn642.papyrus.api.screen.MouseInput;
import com.supermartijn642.papyrus.api.screen.Narration;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.api.screen.ScreenContext;
import com.supermartijn642.papyrus.api.screen.WidgetBase;
import com.supermartijn642.papyrus.api.screen.editor.Choice;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * A button that steps through choices: click or Enter for the next, the left arrow, right-click, Shift-click or
 * Shift+Enter for the previous, and Left and Right while focused. Shows the choice's icon when it has one. The text
 * slides over when the choice changes.
 */
public class CycleButton<T> extends WidgetBase {

    private static final int PADDING = 5;
    private static final int CHEVRON_WIDTH = 3;
    private static final int CHEVRON_HEIGHT = 5;
    private static final int CHEVRON_GAP = 5;
    /**
     * The space an arrow takes at each end.
     */
    private static final int ARROW_WIDTH = PADDING + CHEVRON_WIDTH + CHEVRON_GAP;
    private static final int ICON_SIZE = 16;
    private static final int ICON_GAP = 4;
    private static final int MINIMUM_WIDTH = 48;
    private static final int MAXIMUM_TEXT_WIDTH = 138;
    private static final int SLIDE_MILLIS = 130;

    private final List<Choice<T>> choices;
    private final Consumer<T> onChange;
    private final Interaction interaction = new Interaction();
    private final AnimatedValue slide = new AnimatedValue(1, SLIDE_MILLIS, false);
    private T value;
    private int index;
    private int previous = -1, direction = 1;

    public CycleButton(List<Choice<T>> choices, T value, Consumer<T> onChange){
        this.choices = List.copyOf(choices);
        this.onChange = Objects.requireNonNull(onChange);
        this.value = value;
        this.index = this.indexOf(value);
    }

    public T getValue(){
        return this.value;
    }

    /**
     * Sets the value without calling the listener.
     */
    public void setValue(T value){
        this.value = value;
        this.index = this.indexOf(value);
        this.previous = -1;
        this.slide.jump(1);
    }

    @Override
    public int getPreferredWidth(){
        int widest = 0;
        boolean icons = false;
        for(Choice<T> choice : this.choices){
            widest = Math.max(widest, Controls.textWidth(this, choice.name()));
            icons |= choice.icon() != null;
        }
        int text = widest + 2 * ARROW_WIDTH;
        return Math.max(MINIMUM_WIDTH, Math.min(MAXIMUM_TEXT_WIDTH, text)) + (icons ? ICON_SIZE + ICON_GAP : 0);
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
        boolean left = input.isLeft(), right = input.button() == Keys.MOUSE_RIGHT;
        if(!(left || right) || !this.isHovered(input.x(), input.y()))
            return false;
        if(this.isEnabled()){
            Controls.requestFocus(this);
            Controls.playClick(this);
            this.cycle(right || input.hasShift() || this.isOverPrevious(input.x()) ? -1 : 1);
        }
        return true;
    }

    private boolean isOverPrevious(double x){
        return x < this.getBounds().x() + ARROW_WIDTH;
    }

    @Override
    public boolean keyPressed(KeyInput input){
        if(!this.isFocused() || !this.isEnabled())
            return false;
        if(input.isActivate()){
            this.cycle(input.hasShift() ? -1 : 1);
            return true;
        }
        if(input.is(Keys.LEFT)){
            this.cycle(-1);
            return true;
        }
        if(input.is(Keys.RIGHT)){
            this.cycle(1);
            return true;
        }
        return false;
    }

    private void cycle(int direction){
        if(this.choices.isEmpty())
            return;
        int size = this.choices.size();
        this.previous = this.index;
        this.direction = direction;
        this.index = this.index < 0 ? (direction > 0 ? 0 : size - 1) : Math.floorMod(this.index + direction, size);
        this.value = this.choices.get(this.index).value();
        this.interaction.press(this);
        ScreenContext context = this.getContext();
        if(context != null){
            this.slide.jump(0);
            this.slide.set(1, context.getClock());
        }
        this.onChange.accept(this.value);
        if(context != null)
            context.narrate(this);
    }

    private int indexOf(T value){
        for(int i = 0; i < this.choices.size(); i++){
            if(this.choices.get(i).value().equals(value))
                return i;
        }
        return -1;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY){
        Rect bounds = this.getBounds();
        boolean enabled = this.isEnabled();
        boolean hovered = enabled && this.isHovered(mouseX, mouseY);
        this.interaction.update(context, hovered || (enabled && Controls.isKeyboardFocus(this)));

        Shapes.pushScale(context, bounds, this.interaction.scale());
        Shapes.round(context, bounds, Theme.RADIUS, Shapes.mix(Theme.WELL, Theme.WELL_HOVER, this.interaction.hover()));
        boolean overPrevious = hovered && this.isOverPrevious(mouseX);
        int chevronY = bounds.y() + (bounds.height() - CHEVRON_HEIGHT) / 2;
        this.renderChevron(context, bounds.x() + PADDING, chevronY, true, enabled, overPrevious);
        this.renderChevron(context, bounds.right() - PADDING - CHEVRON_WIDTH, chevronY, false, enabled, hovered && !overPrevious);

        if(this.index >= 0){
            Rect area = new Rect(bounds.x() + ARROW_WIDTH, bounds.y(), Math.max(0, bounds.width() - 2 * ARROW_WIDTH), bounds.height());
            int colour = enabled ? Theme.TEXT : Theme.TEXT_DISABLED;
            float progress = this.slide.get(context.getClock());
            int shift = Math.round((1 - progress) * area.width()) * this.direction;
            context.pushClip(area);
            this.renderChoice(context, this.choices.get(this.index), area, shift, colour);
            if(progress < 1 && this.previous >= 0)
                this.renderChoice(context, this.choices.get(this.previous), area, shift - this.direction * area.width(), colour);
            context.popClip();
        }
        Controls.focusOutline(context, this, bounds);
        context.popTransform();
    }

    private void renderChoice(DrawContext context, Choice<T> choice, Rect area, int shift, int colour){
        int left = area.x() + shift;
        int width = area.width();
        if(choice.icon() != null){
            context.item(choice.icon(), left, area.y() + (area.height() - ICON_SIZE) / 2);
            left += ICON_SIZE + ICON_GAP;
            width = Math.max(0, width - ICON_SIZE - ICON_GAP);
        }
        Controls.centeredLabel(context, choice.name(), new Rect(left, area.y(), width, area.height()), colour, false);
    }

    private void renderChevron(DrawContext context, int x, int y, boolean left, boolean enabled, boolean lit){
        int colour = enabled ? lit ? Theme.TEXT : Theme.TEXT_MUTED : Theme.TEXT_DISABLED;
        for(int row = 0; row < CHEVRON_HEIGHT; row++){
            int depth = Math.min(row, CHEVRON_HEIGHT - 1 - row);
            context.fill(left ? x + CHEVRON_WIDTH - 1 - depth : x + depth, y + row, 1, 1, colour);
        }
    }

    @Override
    public void narrate(Narration narration){
        Message name = this.index >= 0 ? this.choices.get(this.index).name() : Message.literal("");
        narration.title(this.isEnabled() ? name : WidgetText.disabled(name));
        if(this.choices.size() > 1)
            narration.position(WidgetText.listPosition(this.index + 1, this.choices.size()));
        narration.usage(WidgetText.USAGE_CYCLE);
    }
}
