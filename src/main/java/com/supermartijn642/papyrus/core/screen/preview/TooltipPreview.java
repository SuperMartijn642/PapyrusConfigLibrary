package com.supermartijn642.papyrus.core.screen.preview;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.Rect;

import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * An item tooltip in the game's own colours, made smaller when it doesn't fit.
 */
public final class TooltipPreview extends PreviewWidget {

    private static final int PADDING = 4;
    private static final int MARGIN = 6;
    private static final int LINE_HEIGHT = 10;
    /**
     * The first line is the item's name, which stands a little apart.
     */
    private static final int TITLE_GAP = 2;
    private static final int BACKGROUND = 0xF0100010, BORDER_TOP = 0x505000FF, BORDER_BOTTOM = 0x5028007F;

    private final Supplier<List<Message>> lines;

    public TooltipPreview(Supplier<List<Message>> lines){
        this.lines = Objects.requireNonNull(lines);
    }

    private static int boxHeight(int lines){
        return lines * LINE_HEIGHT - 2 + (lines > 1 ? TITLE_GAP : 0) + PADDING * 2;
    }

    @Override
    public int getPreferredHeight(int width){
        return boxHeight(Math.max(1, this.lines.get().size())) + MARGIN * 2;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY){
        List<Message> lines = this.lines.get();
        if(lines.isEmpty())
            return;
        int width = PADDING * 2, height = boxHeight(lines.size());
        for(Message line : lines)
            width = Math.max(width, context.getText().width(line) + PADDING * 2);
        Rect bounds = this.getBounds();
        float scale = Math.min(1, Math.min(bounds.width() / (float)width, bounds.height() / (float)height));

        context.pushTransform();
        context.translate(Math.round(bounds.x() + (bounds.width() - width * scale) / 2), Math.round(bounds.y() + (bounds.height() - height * scale) / 2));
        context.scale(scale, scale);
        context.fill(1, 0, width - 2, height, BACKGROUND);
        context.fill(0, 1, 1, height - 2, BACKGROUND);
        context.fill(width - 1, 1, 1, height - 2, BACKGROUND);
        context.fill(1, 1, width - 2, 1, BORDER_TOP);
        context.fill(1, height - 2, width - 2, 1, BORDER_BOTTOM);
        context.fillGradient(1, 2, 1, height - 4, BORDER_TOP, BORDER_BOTTOM);
        context.fillGradient(width - 2, 2, 1, height - 4, BORDER_TOP, BORDER_BOTTOM);
        int y = PADDING;
        for(int i = 0; i < lines.size(); i++){
            context.text(lines.get(i), PADDING, y, i == 0 ? 0xFFFFFFFF : 0xFFAAAAAA, true);
            y += LINE_HEIGHT + (i == 0 ? TITLE_GAP : 0);
        }
        context.popTransform();
    }
}
