package com.supermartijn642.papyrus.core.screen.widget;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.Narration;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.api.screen.ScreenContext;
import com.supermartijn642.papyrus.api.screen.TextMetrics;
import com.supermartijn642.papyrus.api.screen.WidgetBase;

import java.util.List;
import java.util.Objects;

/**
 * Text, on one line shortened with an ellipsis (the full text as tooltip) or wrapped over several.
 */
public class Label extends WidgetBase {

    private static final int MINIMUM_WIDTH = 24;
    private static final int MINIMUM_WRAPPED_WIDTH = 48;

    private Message text;
    private int colour = Theme.TEXT;
    private boolean wrap, centered, shadow;
    private List<String> cachedLines;
    private int cachedWidth = -1;

    public Label(Message text){
        this.text = Objects.requireNonNull(text);
    }

    public void setText(Message text){
        this.text = Objects.requireNonNull(text);
        this.cachedLines = null;
    }

    public Message getText(){
        return this.text;
    }

    public Label colour(int colour){
        this.colour = colour;
        return this;
    }

    public Label wrap(){
        this.wrap = true;
        this.cachedLines = null;
        return this;
    }

    public Label centered(){
        this.centered = true;
        return this;
    }

    public Label shadow(){
        this.shadow = true;
        return this;
    }

    @Override
    public void attach(ScreenContext context){
        super.attach(context);
        this.cachedLines = null;
    }

    @Override
    public int getPreferredWidth(){
        return Controls.textWidth(this, this.text);
    }

    @Override
    public int getMinimumWidth(){
        return Math.min(this.getPreferredWidth(), this.wrap ? MINIMUM_WRAPPED_WIDTH : MINIMUM_WIDTH);
    }

    @Override
    public int getPreferredHeight(int width){
        if(!this.wrap || !this.isAttached())
            return Controls.lineHeight(this);
        return Math.max(1, this.lines(this.getContext().getText(), width).size()) * Controls.lineHeight(this);
    }

    @Override
    protected void onBoundsChanged(Rect oldBounds){
        this.cachedLines = null;
    }

    @Override
    public List<Message> getTooltip(){
        List<Message> tooltip = super.getTooltip();
        if(!tooltip.isEmpty() || this.wrap || !this.isAttached())
            return tooltip;
        return Controls.textWidth(this, this.text) > this.getBounds().width() ? List.of(this.text) : List.of();
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY){
        Rect bounds = this.getBounds();
        String full = context.getText().translate(this.text);
        if(!this.wrap){
            String shown = context.getText().shorten(full, bounds.width());
            int x = this.centered ? bounds.x() + (bounds.width() - context.getText().width(shown)) / 2 : bounds.x();
            // Rows make their labels as tall as the controls beside them
            int y = bounds.height() > context.getText().lineHeight() ? Controls.centerTextY(context, bounds.y(), bounds.height()) : bounds.y();
            context.text(shown, x, y, this.colour, this.shadow);
            return;
        }
        int y = bounds.y();
        int lineHeight = context.getText().lineHeight();
        for(String line : this.lines(context.getText(), bounds.width())){
            int x = this.centered ? bounds.x() + (bounds.width() - context.getText().width(line)) / 2 : bounds.x();
            context.text(line, x, y, this.colour, this.shadow);
            y += lineHeight;
        }
    }

    @Override
    public void narrate(Narration narration){
        narration.title(this.text);
    }

    private List<String> lines(TextMetrics metrics, int width){
        if(this.cachedLines == null || this.cachedWidth != width){
            this.cachedLines = metrics.wrap(metrics.translate(this.text), width);
            this.cachedWidth = width;
        }
        return this.cachedLines;
    }
}
