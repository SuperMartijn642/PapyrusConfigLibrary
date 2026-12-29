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
 * A button for one of a few choices. The arrows at its ends, and Left and Right while focused, go to the previous and
 * next one, as do right-click and Shift-click for the previous one. A click in the middle or Enter opens a list of all
 * of them. A dot per choice shows how many there are and which one is picked. Shows the choice's icon when it has one.
 * The text slides over when the choice changes.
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
    private static final int DOT_SIZE = 2;
    private static final int DOT_GAP = 3;
    /**
     * The room below the text for the dots.
     */
    private static final int DOTS_HEIGHT = 3;

    private final List<Choice<T>> choices;
    private final Consumer<T> onChange;
    private final Interaction interaction = new Interaction();
    private final AnimatedValue slide = new AnimatedValue(1, SLIDE_MILLIS, false);
    private T value;
    private int index;
    private int previous = -1, direction = 1;
    private ChoiceList<T> list;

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
            if(right || input.hasShift() || this.isOverPrevious(input.x()))
                this.cycle(-1);
            else if(this.isOverNext(input.x()))
                this.cycle(1);
            else
                this.openList();
        }
        return true;
    }

    private boolean isOverPrevious(double x){
        return x < this.getBounds().x() + ARROW_WIDTH;
    }

    private boolean isOverNext(double x){
        return x >= this.getBounds().right() - ARROW_WIDTH;
    }

    private void openList(){
        ScreenContext context = this.getContext();
        if(context == null || this.choices.size() < 2 || this.list != null)
            return;
        this.list = new ChoiceList<>(this.choices, this.index, this, this::pick, this::closeList);
        context.openLayer(this.list);
        context.setFocus(this.list);
        context.narrate(this.list);
    }

    private void closeList(){
        if(this.list == null)
            return;
        ChoiceList<T> closing = this.list;
        this.list = null;
        if(closing.getContext() != null)
            closing.getContext().closeLayer(closing);
    }

    private void pick(int picked){
        if(picked != this.index)
            this.select(picked, picked > this.index ? 1 : -1);
    }

    @Override
    public void detach(){
        this.closeList();
        super.detach();
    }

    @Override
    public boolean keyPressed(KeyInput input){
        if(!this.isFocused() || !this.isEnabled())
            return false;
        if(input.isActivate()){
            this.openList();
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
        this.select(this.index < 0 ? (direction > 0 ? 0 : size - 1) : Math.floorMod(this.index + direction, size), direction);
    }

    private void select(int next, int direction){
        this.previous = this.index;
        this.direction = direction;
        this.index = next;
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
        int chevronY = bounds.y() + (bounds.height() - CHEVRON_HEIGHT) / 2;
        this.renderChevron(context, bounds.x() + PADDING, chevronY, true, enabled, hovered && this.isOverPrevious(mouseX));
        this.renderChevron(context, bounds.right() - PADDING - CHEVRON_WIDTH, chevronY, false, enabled, hovered && this.isOverNext(mouseX));

        if(this.index >= 0){
            boolean dots = this.choices.size() > 1;
            Rect area = new Rect(bounds.x() + ARROW_WIDTH, bounds.y(), Math.max(0, bounds.width() - 2 * ARROW_WIDTH),
                bounds.height() - (dots ? DOTS_HEIGHT : 0));
            int colour = enabled ? Theme.TEXT : Theme.TEXT_DISABLED;
            float progress = this.slide.get(context.getClock());
            int shift = Math.round((1 - progress) * area.width()) * this.direction;
            context.pushClip(area);
            this.renderChoice(context, this.choices.get(this.index), area, shift, colour);
            if(progress < 1 && this.previous >= 0)
                this.renderChoice(context, this.choices.get(this.previous), area, shift - this.direction * area.width(), colour);
            context.popClip();
            if(dots)
                this.renderDots(context, bounds, progress, enabled);
        }
        Controls.focusOutline(context, this, bounds);
        context.popTransform();
    }

    private void renderDots(DrawContext context, Rect bounds, float progress, boolean enabled){
        int size = this.choices.size();
        int width = size * DOT_SIZE + (size - 1) * DOT_GAP;
        if(width > bounds.width() - 2 * ARROW_WIDTH)
            return;
        int left = bounds.x() + (bounds.width() - width) / 2, top = bounds.bottom() - DOT_SIZE - 1;
        for(int i = 0; i < size; i++)
            context.fill(left + i * (DOT_SIZE + DOT_GAP), top, DOT_SIZE, DOT_SIZE, Theme.TEXT_DISABLED);
        // The lit dot slides along with the text
        float position = progress < 1 && this.previous >= 0 ? this.previous + (this.index - this.previous) * progress : this.index;
        context.fill(left + Math.round(position * (DOT_SIZE + DOT_GAP)), top, DOT_SIZE, DOT_SIZE, enabled ? Theme.TEXT : Theme.TEXT_MUTED);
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
