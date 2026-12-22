package com.supermartijn642.papyrus.core.screen.editor;

import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.KeyInput;
import com.supermartijn642.papyrus.api.screen.Keys;
import com.supermartijn642.papyrus.api.screen.MouseInput;
import com.supermartijn642.papyrus.api.screen.Narration;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.api.screen.ScreenContext;
import com.supermartijn642.papyrus.api.screen.WidgetBase;
import com.supermartijn642.papyrus.api.screen.editor.Choice;
import com.supermartijn642.papyrus.core.screen.widget.Interaction;
import com.supermartijn642.papyrus.core.screen.widget.Shapes;
import com.supermartijn642.papyrus.core.screen.widget.Theme;
import com.supermartijn642.papyrus.core.screen.widget.WidgetText;

import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

/**
 * A button showing the chosen option with a chevron, that opens a list to pick from. Left and Right step through the
 * options while it's focused.
 */
final class PickerButton<T> extends WidgetBase {

    private static final int LEFT_PADDING = 6;
    private static final int RIGHT_PADDING = 5;
    private static final int CHEVRON_WIDTH = 5;
    private static final int CHEVRON_HEIGHT = 3;
    private static final int CHEVRON_GAP = 4;
    private static final int ICON_SIZE = 16;
    private static final int ICON_GAP = 4;
    private static final int MINIMUM_WIDTH = 40;
    private static final int MAXIMUM_WIDTH = 150;

    private final List<Choice<T>> choices;
    private final Supplier<Choice<T>> chosen;
    private final Runnable open;
    private final IntConsumer step;
    private final Interaction interaction = new Interaction();

    PickerButton(List<Choice<T>> choices, Supplier<Choice<T>> chosen, Runnable open, IntConsumer step){
        this.choices = choices;
        this.chosen = chosen;
        this.open = open;
        this.step = step;
    }

    @Override
    public int getPreferredWidth(){
        ScreenContext context = this.getContext();
        int widest = 0;
        boolean icons = false;
        for(Choice<T> choice : this.choices){
            int width = context == null ? choice.name().getText().length() * 6 : context.getText().width(choice.name());
            widest = Math.max(widest, width);
            icons |= choice.icon() != null;
        }
        int total = widest + LEFT_PADDING + CHEVRON_GAP + CHEVRON_WIDTH + RIGHT_PADDING + (icons ? ICON_SIZE + ICON_GAP : 0);
        return Math.max(MINIMUM_WIDTH, Math.min(MAXIMUM_WIDTH, total));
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
        ScreenContext context = this.getContext();
        if(this.isEnabled() && context != null){
            context.setFocus(this);
            context.playClickSound();
            this.activate();
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input){
        if(!this.isFocused() || !this.isEnabled())
            return false;
        if(input.isActivate()){
            this.activate();
            return true;
        }
        if(input.is(Keys.LEFT) || input.is(Keys.RIGHT)){
            this.step.accept(input.is(Keys.LEFT) ? -1 : 1);
            ScreenContext context = this.getContext();
            if(context != null)
                context.narrate(this);
            return true;
        }
        return false;
    }

    private void activate(){
        this.interaction.press(this);
        this.open.run();
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY){
        Rect bounds = this.getBounds();
        ScreenContext screen = this.getContext();
        boolean enabled = this.isEnabled();
        boolean keyboard = this.isFocused() && screen != null && screen.isKeyboardFocus();
        this.interaction.update(context, enabled && (this.isHovered(mouseX, mouseY) || keyboard));
        float hover = this.interaction.hover();

        Shapes.pushScale(context, bounds, this.interaction.scale());
        Shapes.round(context, bounds, Theme.RADIUS, Shapes.mix(Theme.WELL, Theme.WELL_HOVER, hover));
        int chevronX = bounds.right() - RIGHT_PADDING - CHEVRON_WIDTH;
        int chevronY = bounds.y() + (bounds.height() - CHEVRON_HEIGHT) / 2;
        int chevronColour = enabled ? Shapes.mix(Theme.TEXT_MUTED, Theme.TEXT, hover) : Theme.TEXT_DISABLED;
        for(int row = 0; row < CHEVRON_HEIGHT; row++){
            context.fill(chevronX + row, chevronY + row, 1, 1, chevronColour);
            if(row < CHEVRON_HEIGHT - 1)
                context.fill(chevronX + CHEVRON_WIDTH - 1 - row, chevronY + row, 1, 1, chevronColour);
        }
        Choice<T> choice = this.chosen.get();
        int left = bounds.x() + LEFT_PADDING;
        if(choice.icon() != null){
            context.item(choice.icon(), left - 2, bounds.y() + (bounds.height() - ICON_SIZE) / 2);
            left += ICON_SIZE + ICON_GAP;
        }
        String name = context.getText().shorten(context.getText().translate(choice.name()), Math.max(0, chevronX - CHEVRON_GAP - left));
        context.text(name, left, bounds.y() + (bounds.height() - (context.getText().lineHeight() - 1)) / 2,
            enabled ? Theme.TEXT : Theme.TEXT_DISABLED, false);
        if(keyboard)
            Shapes.ring(context, bounds, Theme.RADIUS, Theme.FOCUS_OUTLINE);
        context.popTransform();
    }

    @Override
    public void narrate(Narration narration){
        Choice<T> choice = this.chosen.get();
        narration.title(this.isEnabled() ? choice.name() : WidgetText.disabled(choice.name()));
        narration.usage(WidgetText.USAGE_BUTTON);
    }
}
