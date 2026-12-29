package com.supermartijn642.papyrus.core.screen.widget;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.MouseInput;
import com.supermartijn642.papyrus.api.screen.Narration;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.api.screen.WidgetBase;

import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * A small info icon which says more in its tooltip. The keyboard can go to it, and the narrator reads the text. Without
 * any text it can't be focused.
 */
public final class InfoMark extends WidgetBase {

    public static final int SIZE = 12;

    private final Supplier<List<Message>> lines;

    public InfoMark(Supplier<List<Message>> lines){
        this.lines = Objects.requireNonNull(lines);
    }

    @Override
    public int getPreferredWidth(){
        return SIZE;
    }

    @Override
    public int getPreferredHeight(int width){
        return SIZE;
    }

    @Override
    public boolean isFocusable(){
        return this.isVisible() && !this.lines.get().isEmpty();
    }

    @Override
    public boolean mouseClicked(MouseInput input, boolean doubleClick){
        return input.isLeft() && this.isHovered(input.x(), input.y());
    }

    @Override
    public List<Message> getTooltip(){
        return this.lines.get();
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY){
        Rect bounds = this.getBounds();
        boolean highlighted = this.isHovered(mouseX, mouseY) || Controls.isKeyboardFocus(this);
        if(highlighted)
            Shapes.round(context, bounds, SIZE / 2, Theme.TRACK_OFF);
        Icons.draw(context, Theme.ICON_INFO, bounds.x(), bounds.y(), SIZE, highlighted ? Theme.TEXT : Theme.tint(Theme.BLUE));
        Controls.focusOutline(context, this, bounds);
    }

    @Override
    public void narrate(Narration narration){
        Message text = null;
        for(Message line : this.lines.get())
            text = text == null ? line : Message.translatable("papyrus.narration.join", "%s %s", text, line);
        if(text != null)
            narration.title(text);
    }
}
