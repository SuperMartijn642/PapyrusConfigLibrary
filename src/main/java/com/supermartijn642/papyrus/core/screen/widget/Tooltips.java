package com.supermartijn642.papyrus.core.screen.widget;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.api.screen.TextMetrics;

import java.util.ArrayList;
import java.util.List;

/**
 * Draws tooltips as a small dark bubble. The first line is bright, the others are muted.
 */
public final class Tooltips {

    private static final int MAX_WIDTH = 200;
    private static final int PADDING = 5;
    private static final int LINE_HEIGHT = 10;
    private static final int SCREEN_MARGIN = 4;

    /**
     * Where a tooltip goes.
     *
     * @param below the top of the tooltip when it fits below
     * @param above the bottom of the tooltip when it doesn't
     */
    public record Place(int left, int below, int above) {

        public static Place atMouse(int x, int y){
            return new Place(x + 8, y + 10, y - 4);
        }

        public static Place around(Rect area){
            return new Place(area.x(), area.bottom() + 3, area.y() - 3);
        }
    }

    private Tooltips(){
    }

    /**
     * The area to give {@link DrawContext#tooltip(List, Rect)} for a tooltip that doesn't cover the row: right of it, or
     * above it where that fits and else below it.
     *
     * @param left where a tooltip above or below the row starts
     */
    public static Rect clearOf(DrawContext context, List<Message> lines, Rect row, int left, boolean beside){
        if(beside)
            // Its top then is level with the row's
            return new Rect(row.right() + 3, row.y() - 3, 0, 0);
        boolean fitsAbove = row.y() - 3 - height(wrap(context, lines, new int[1]).size()) >= SCREEN_MARGIN;
        // An area that reaches past the screen's bottom has no room below it
        return new Rect(left, row.y(), 0, fitsAbove ? context.getScreenHeight() : row.height());
    }

    /**
     * @param firstCount set to the number of lines the first message takes
     */
    private static List<String> wrap(DrawContext context, List<Message> lines, int[] firstCount){
        TextMetrics text = context.getText();
        int maxWidth = Math.max(20, Math.min(MAX_WIDTH, context.getScreenWidth() - (SCREEN_MARGIN + PADDING) * 2));
        List<String> wrapped = new ArrayList<>();
        for(int i = 0; i < lines.size(); i++){
            wrapped.addAll(text.wrap(text.translate(lines.get(i)), maxWidth));
            if(i == 0)
                firstCount[0] = wrapped.size();
        }
        return wrapped;
    }

    private static int height(int lines){
        return lines * LINE_HEIGHT - 2 + PADDING * 2;
    }

    public static void draw(DrawContext context, List<Message> lines, Place place){
        TextMetrics text = context.getText();
        int[] firstCount = new int[1];
        List<String> wrapped = wrap(context, lines, firstCount);
        int width = 0;
        for(String line : wrapped)
            width = Math.max(width, text.width(line));
        width += PADDING * 2;
        int height = height(wrapped.size());

        int top = place.below();
        if(top + height > context.getScreenHeight() - SCREEN_MARGIN)
            top = place.above() - height;
        int left = Math.max(SCREEN_MARGIN, Math.min(place.left(), context.getScreenWidth() - SCREEN_MARGIN - width));
        top = Math.max(SCREEN_MARGIN, top);
        Rect area = new Rect(left, top, width, height);
        Shapes.shadow(context, area, Theme.RADIUS, 4, 0.1f);
        Shapes.round(context, area, Theme.RADIUS, Theme.BUBBLE);
        for(int i = 0; i < wrapped.size(); i++)
            context.text(wrapped.get(i), left + PADDING, top + PADDING + i * LINE_HEIGHT, i < firstCount[0] ? Theme.TEXT : Theme.TEXT_MUTED, false);
    }
}
