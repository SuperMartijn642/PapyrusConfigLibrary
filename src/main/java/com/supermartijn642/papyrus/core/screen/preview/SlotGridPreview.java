package com.supermartijn642.papyrus.core.screen.preview;

import com.supermartijn642.papyrus.api.screen.AnimatedValue;
import com.supermartijn642.papyrus.api.screen.AnimationClock;
import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.core.screen.widget.Shapes;
import com.supermartijn642.papyrus.core.screen.widget.Theme;
import net.minecraft.world.item.ItemStack;

import java.util.Objects;
import java.util.function.IntFunction;
import java.util.function.IntSupplier;

/**
 * Inventory slots, made smaller when they don't fit.
 */
public final class SlotGridPreview extends PreviewWidget {

    private static final int SLOT = 18;
    private static final int MARGIN = 6;
    private static final int RESIZE_MILLIS = 180;

    private final IntSupplier columns, rows;
    private final IntFunction<ItemStack> contents;
    private AnimatedValue shownColumns, shownRows;

    /**
     * @param contents the item per slot, or null for empty slots
     */
    public SlotGridPreview(IntSupplier columns, IntSupplier rows, IntFunction<ItemStack> contents){
        this.columns = Objects.requireNonNull(columns);
        this.rows = Objects.requireNonNull(rows);
        this.contents = contents;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY){
        AnimationClock clock = context.getClock();
        int columns = Math.max(0, this.columns.getAsInt()), rows = Math.max(0, this.rows.getAsInt());
        if(this.shownColumns == null){
            this.shownColumns = new AnimatedValue(columns, RESIZE_MILLIS, false);
            this.shownRows = new AnimatedValue(rows, RESIZE_MILLIS, false);
        }
        this.shownColumns.set(columns, clock);
        this.shownRows.set(rows, clock);
        float shownColumns = this.shownColumns.get(clock), shownRows = this.shownRows.get(clock);
        if(shownColumns <= 0 || shownRows <= 0)
            return;

        Rect bounds = this.getBounds();
        float width = shownColumns * SLOT, height = shownRows * SLOT;
        float scale = Math.min(1, Math.min(bounds.width() / width, Math.max(1, bounds.height() - MARGIN) / height));
        float left = Math.round(bounds.x() + (bounds.width() - width * scale) / 2);
        float top = Math.round(bounds.y() + (bounds.height() - height * scale) / 2);
        // The slot under the mouse lights up
        int hoveredColumn = (int)Math.floor((mouseX - left) / (SLOT * scale)), hoveredRow = (int)Math.floor((mouseY - top) / (SLOT * scale));

        context.pushTransform();
        context.translate(left, top);
        context.scale(scale, scale);
        for(int row = 0; row < shownRows; row++){
            for(int column = 0; column < shownColumns; column++){
                // Slots that are coming or going are partly transparent
                float alpha = Math.min(1, shownColumns - column) * Math.min(1, shownRows - row);
                int x = column * SLOT, y = row * SLOT;
                boolean hovered = column == hoveredColumn && row == hoveredRow;
                Shapes.round(context, x + 1, y + 1, SLOT - 2, SLOT - 2, 2, Shapes.withAlpha(hovered ? Theme.CARD_HOVER : Theme.CARD, alpha));
                if(this.contents == null || column >= columns || row >= rows)
                    continue;
                ItemStack stack = this.contents.apply(row * columns + column);
                if(stack != null && !stack.isEmpty()){
                    context.item(stack, x + 1, y + 1);
                    context.itemDecorations(stack, x + 1, y + 1);
                }
            }
        }
        context.popTransform();
    }
}
