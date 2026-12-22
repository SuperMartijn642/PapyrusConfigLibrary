package com.supermartijn642.papyrus.core.screen.preview;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.api.screen.WidgetBase;
import com.supermartijn642.papyrus.core.screen.widget.Theme;

/**
 * What the built-in previews share: they take the whole width and ask for a height they can also do without.
 */
abstract class PreviewWidget extends WidgetBase {

    static final int DEFAULT_HEIGHT = 104;

    @Override
    public int getPreferredWidth(){
        return 150;
    }

    @Override
    public int getPreferredHeight(int width){
        return DEFAULT_HEIGHT;
    }

    /**
     * A line of small print at the bottom of the preview.
     *
     * @return the area above it
     */
    static Rect caption(DrawContext context, Rect area, Message message){
        int height = context.getText().lineHeight() + 1;
        // Too low for both: the picture matters more
        if(area.height() < height * 4)
            return area;
        context.centeredText(message, area.x() + area.width() / 2, area.bottom() - height + 2, Theme.TEXT_MUTED, false);
        return new Rect(area.x(), area.y(), area.width(), area.height() - height);
    }

    static void centered(DrawContext context, Rect area, Message message){
        context.centeredText(message, area.x() + area.width() / 2, area.y() + (area.height() - context.getText().lineHeight() + 1) / 2,
            Theme.TEXT_MUTED, false);
    }
}
