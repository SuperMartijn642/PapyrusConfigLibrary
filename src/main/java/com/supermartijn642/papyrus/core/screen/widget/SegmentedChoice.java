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
import com.supermartijn642.papyrus.api.screen.WidgetBase;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * A few options next to each other with an accent pill that slides to the chosen one. A click picks an option. It is one
 * focus stop: Left and Right move the choice, Enter steps on and Shift+Enter back. Drawn against the right of its bounds;
 * the options shrink when they don't fit.
 */
public class SegmentedChoice<T> extends WidgetBase {

    private static final int OPTION_PADDING = 6;
    private static final int MINIMUM_OPTION_WIDTH = 16;
    private static final int PILL_INSET = 1;
    private static final int SLIDE_MILLIS = 130;

    private final List<T> options;
    private final Function<T,Message> name;
    private final Consumer<T> onChange;
    private final Interaction interaction = new Interaction();
    private final AnimatedValue pillX = new AnimatedValue(0, SLIDE_MILLIS, false);
    private final AnimatedValue pillWidth = new AnimatedValue(0, SLIDE_MILLIS, false);
    private final AnimatedValue[] hovers, chosen;
    private T value;
    private int index;
    /**
     * The width the pill was last placed for, -1 to place it without sliding.
     */
    private int placedWidth = -1;

    public SegmentedChoice(List<T> options, Function<T,Message> name, T value, Consumer<T> onChange){
        this.options = List.copyOf(options);
        this.name = Objects.requireNonNull(name);
        this.onChange = Objects.requireNonNull(onChange);
        this.value = value;
        this.index = this.indexOf(value);
        this.hovers = new AnimatedValue[this.options.size()];
        this.chosen = new AnimatedValue[this.options.size()];
        for(int i = 0; i < this.options.size(); i++){
            this.hovers[i] = new AnimatedValue(0, Theme.HOVER_MILLIS, true);
            this.chosen[i] = new AnimatedValue(i == this.index ? 1 : 0, Theme.HOVER_MILLIS, true);
        }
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
        this.placedWidth = -1;
    }

    private int indexOf(T value){
        for(int i = 0; i < this.options.size(); i++){
            if(Objects.equals(this.options.get(i), value))
                return i;
        }
        return -1;
    }

    @Override
    public int getPreferredWidth(){
        int total = 0;
        for(T option : this.options)
            total += this.naturalWidth(option);
        return total;
    }

    @Override
    public int getMinimumWidth(){
        return Math.min(this.getPreferredWidth(), this.options.size() * MINIMUM_OPTION_WIDTH);
    }

    @Override
    public int getPreferredHeight(int width){
        return Theme.BUTTON_HEIGHT;
    }

    @Override
    public boolean isFocusable(){
        return this.isVisible() && this.isEnabled() && !this.options.isEmpty();
    }

    private int naturalWidth(T option){
        return Controls.textWidth(this, this.name.apply(option)) + OPTION_PADDING * 2;
    }

    /**
     * The left edge of every option and the right edge of the last one, relative to the bounds.
     */
    private int[] edges(){
        int count = this.options.size();
        int[] widths = new int[count];
        int total = 0;
        for(int i = 0; i < count; i++){
            widths[i] = this.naturalWidth(this.options.get(i));
            total += widths[i];
        }
        int available = this.getBounds().width();
        int shown = Math.max(0, Math.min(total, available));
        int start = available - shown;
        int[] edges = new int[count + 1];
        int sum = 0;
        for(int i = 0; i < count; i++){
            edges[i] = start + (total == 0 ? 0 : sum * shown / total);
            sum += widths[i];
        }
        edges[count] = start + shown;
        return edges;
    }

    private int optionAt(double mouseX, int[] edges){
        double x = mouseX - this.getBounds().x();
        for(int i = 0; i < this.options.size(); i++){
            if(x >= edges[i] && x < edges[i + 1])
                return i;
        }
        return -1;
    }

    // input

    @Override
    public boolean mouseClicked(MouseInput input, boolean doubleClick){
        if(!input.isLeft() || !this.isHovered(input.x(), input.y()))
            return false;
        int option = this.optionAt(input.x(), this.edges());
        if(option < 0)
            return false;
        if(this.isEnabled()){
            Controls.requestFocus(this);
            if(option != this.index){
                Controls.playClick(this);
                this.select(option);
            }
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input){
        int count = this.options.size();
        if(!this.isFocused() || !this.isEnabled() || count == 0 || input.hasControl() || input.hasAlt())
            return false;
        if(input.is(Keys.LEFT))
            this.select(Math.max(0, this.index - 1));
        else if(input.is(Keys.RIGHT))
            this.select(Math.min(count - 1, this.index + 1));
        else if(input.isActivate()){
            int direction = input.hasShift() ? -1 : 1;
            this.select(this.index < 0 ? (direction > 0 ? 0 : count - 1) : Math.floorMod(this.index + direction, count));
        }else
            return false;
        return true;
    }

    private void select(int option){
        if(option == this.index)
            return;
        this.index = option;
        this.value = this.options.get(option);
        this.interaction.press(this);
        this.onChange.accept(this.value);
        ScreenContext context = this.getContext();
        if(context != null)
            context.narrate(this);
    }

    // drawing

    @Override
    public void render(DrawContext context, int mouseX, int mouseY){
        if(this.options.isEmpty())
            return;
        Rect bounds = this.getBounds();
        AnimationClock clock = context.getClock();
        boolean enabled = this.isEnabled();
        this.interaction.update(context, false);
        int[] edges = this.edges();
        int height = Math.min(bounds.height(), Theme.BUTTON_HEIGHT);
        int y = bounds.y() + (bounds.height() - height) / 2;
        Rect well = new Rect(bounds.x() + edges[0], y, edges[this.options.size()] - edges[0], height);
        int hovered = enabled && well.contains(mouseX, mouseY) ? this.optionAt(mouseX, edges) : -1;
        boolean place = this.placedWidth != bounds.width();

        Controls.well(context, well);
        for(int i = 0; i < this.options.size(); i++){
            this.hovers[i].set(i == hovered ? 1 : 0, clock);
            if(place)
                this.chosen[i].jump(i == this.index ? 1 : 0);
            else
                this.chosen[i].set(i == this.index ? 1 : 0, clock);
        }
        if(this.index >= 0){
            int targetX = edges[this.index], targetWidth = edges[this.index + 1] - edges[this.index];
            if(place){
                this.pillX.jump(targetX);
                this.pillWidth.jump(targetWidth);
            }else{
                this.pillX.set(targetX, clock);
                this.pillWidth.set(targetWidth, clock);
            }
            Rect pill = new Rect(bounds.x() + Math.round(this.pillX.get(clock)) + PILL_INSET, y + PILL_INSET,
                Math.round(this.pillWidth.get(clock)) - PILL_INSET * 2, height - PILL_INSET * 2);
            Shapes.pushScale(context, pill, 1 - 0.08f * this.interaction.press());
            Shapes.round(context, pill, Theme.RADIUS, Shapes.mix(Theme.ACCENT, 0xFFFFFFFF, this.hovers[this.index].get(clock) * 0.15f));
            context.popTransform();
        }
        this.placedWidth = this.index >= 0 ? bounds.width() : -1;

        for(int i = 0; i < this.options.size(); i++){
            int text = Shapes.mix(Theme.TEXT_MUTED, Theme.TEXT, this.hovers[i].get(clock));
            int colour = Shapes.mix(text, Theme.TEXT_ON_ACCENT, this.chosen[i].get(clock));
            Rect area = new Rect(bounds.x() + edges[i] + PILL_INSET, y, edges[i + 1] - edges[i] - PILL_INSET * 2, height);
            Controls.centeredLabel(context, this.name.apply(this.options.get(i)), area, colour, false);
        }
        Controls.focusOutline(context, this, well);
    }

    @Override
    public void narrate(Narration narration){
        Message option = this.index >= 0 ? this.name.apply(this.options.get(this.index)) : Message.literal("");
        narration.title(this.isEnabled() ? option : WidgetText.disabled(option));
        if(this.index >= 0)
            narration.position(WidgetText.listPosition(this.index + 1, this.options.size()));
        narration.usage(WidgetText.USAGE_SEGMENTED);
    }
}
