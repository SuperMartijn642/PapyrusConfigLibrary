package com.supermartijn642.papyrus.core.screen.preview;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.MouseInput;
import com.supermartijn642.papyrus.api.screen.Rect;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Objects;
import java.util.function.IntFunction;
import java.util.function.Supplier;

/**
 * One item drawn large, or several in a grid that shows the next ones every few seconds, or on a click, when they don't all
 * fit.
 */
public final class ItemsPreview extends PreviewWidget {

    private static final int ICON = 16;
    private static final int GAP = 4;
    private static final int LARGE_SCALE = 3;
    private static final int CYCLE_MILLIS = 1000, PAGE_MILLIS = 3000;

    private final Supplier<List<ItemStack>> items;
    private final boolean cycling;
    private final IntFunction<Message> caption;
    private long pageMillis = -1;
    private int page;
    private ItemStack hovered;

    /**
     * @param cycling whether to show the items one after another instead of in a grid
     * @param caption the text below them for how many there are, or null
     */
    public ItemsPreview(Supplier<List<ItemStack>> items, boolean cycling, IntFunction<Message> caption){
        this.items = Objects.requireNonNull(items);
        this.cycling = cycling;
        this.caption = caption;
    }

    @Override
    public int getPreferredHeight(int width){
        List<ItemStack> items = this.items.get();
        return this.cycling || items.size() <= 1 ? 72 : DEFAULT_HEIGHT;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY){
        if(this.hovered != null)
            this.pageMillis = -1;
        this.hovered = null;
        List<ItemStack> items = this.items.get();
        Rect area = this.getBounds();
        if(this.caption != null)
            area = caption(context, area, this.caption.apply(items.size()));
        if(items.isEmpty()){
            if(this.caption == null)
                centered(context, area, Message.translatable("papyrus.preview.no_items", "No items"));
            return;
        }

        if(this.cycling || items.size() == 1){
            int index = this.advance(context, items.size(), CYCLE_MILLIS);
            int scale = Math.max(1, Math.min(LARGE_SCALE, Math.min(area.width(), area.height()) / ICON));
            this.item(context, items.get(index), area.x() + (area.width() - ICON * scale) / 2, area.y() + (area.height() - ICON * scale) / 2, scale, mouseX, mouseY);
            return;
        }

        // Twice the size when they all fit that way
        int scale = fitting(area, 2) >= items.size() ? 2 : 1;
        int cell = (ICON + GAP) * scale;
        int columns = Math.max(1, area.width() / cell);
        int perPage = Math.max(1, fitting(area, scale));
        int start = this.advance(context, (items.size() + perPage - 1) / perPage, PAGE_MILLIS) * perPage;
        int shown = Math.min(perPage, items.size() - start);
        // Every page starts at the same place
        int gridColumns = Math.min(columns, items.size()), gridRows = (Math.min(perPage, items.size()) + columns - 1) / columns;
        int left = area.x() + (area.width() - gridColumns * cell) / 2 + GAP * scale / 2;
        int top = area.y() + (area.height() - gridRows * cell) / 2 + GAP * scale / 2;
        for(int i = 0; i < shown; i++)
            this.item(context, items.get(start + i), left + i % columns * cell, top + i / columns * cell, scale, mouseX, mouseY);
    }

    private static int fitting(Rect area, int scale){
        int cell = (ICON + GAP) * scale;
        return area.width() / cell * (area.height() / cell);
    }

    private void item(DrawContext context, ItemStack stack, int x, int y, int scale, int mouseX, int mouseY){
        context.pushTransform();
        context.translate(x, y);
        context.scale(scale, scale);
        context.item(stack, 0, 0);
        context.popTransform();
        if(new Rect(x, y, ICON * scale, ICON * scale).contains(mouseX, mouseY))
            this.hovered = stack;
    }

    /**
     * The page to show, which moves on by itself unless the mouse is on an item.
     */
    private int advance(DrawContext context, int pages, int duration){
        long millis = context.getClock().getMillis();
        if(this.pageMillis < 0)
            this.pageMillis = millis;
        if(millis - this.pageMillis >= duration){
            this.page++;
            this.pageMillis = millis;
        }
        this.page %= pages;
        return this.page;
    }

    @Override
    public boolean mouseClicked(MouseInput input, boolean doubleClick){
        if(!input.isLeft() || !this.isHovered(input.x(), input.y()))
            return false;
        this.page++;
        this.pageMillis = -1;
        return true;
    }

    /**
     * The name of the item under the mouse.
     */
    @Override
    public List<Message> getTooltip(){
        if(this.hovered == null)
            return List.of();
        String id = BuiltInRegistries.ITEM.getKey(this.hovered.getItem()).toString();
        return List.of(Message.translatable(this.hovered.getItem().getDescriptionId(), id));
    }
}
