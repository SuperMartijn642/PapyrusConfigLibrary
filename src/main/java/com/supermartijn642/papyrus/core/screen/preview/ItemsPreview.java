package com.supermartijn642.papyrus.core.screen.preview;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.KeyInput;
import com.supermartijn642.papyrus.api.screen.Keys;
import com.supermartijn642.papyrus.api.screen.MouseInput;
import com.supermartijn642.papyrus.api.screen.Narration;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.api.screen.ScreenContext;
import com.supermartijn642.papyrus.api.screen.Widget;
import com.supermartijn642.papyrus.core.screen.widget.InfoMark;
import com.supermartijn642.papyrus.core.screen.widget.Shapes;
import com.supermartijn642.papyrus.core.screen.widget.Theme;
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
    private static final int MARK_GAP = 3;

    private final Supplier<List<ItemStack>> items;
    private final boolean cycling;
    private final IntFunction<Message> caption;
    private final InfoMark mark;
    private long pageMillis = -1;
    private int page, pages = 1;
    private ItemStack hovered;

    /**
     * @param cycling whether to show the items one after another instead of in a grid
     * @param caption the text below them for how many there are, or null
     */
    public ItemsPreview(Supplier<List<ItemStack>> items, boolean cycling, IntFunction<Message> caption){
        this(items, cycling, caption, null);
    }

    /**
     * @param notes what to say in the tooltip of an info icon after the caption, the icon being left out without any,
     *              or null for never one
     */
    ItemsPreview(Supplier<List<ItemStack>> items, boolean cycling, IntFunction<Message> caption, Supplier<List<Message>> notes){
        this.items = Objects.requireNonNull(items);
        this.cycling = cycling;
        this.caption = caption;
        this.mark = notes == null ? null : new InfoMark(notes);
    }

    @Override
    public List<? extends Widget> getChildren(){
        return this.mark == null ? List.of() : List.of(this.mark);
    }

    @Override
    public void attach(ScreenContext context){
        super.attach(context);
        if(this.mark != null)
            this.mark.attach(context);
    }

    @Override
    public void detach(){
        if(this.mark != null)
            this.mark.detach();
        super.detach();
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
            area = this.captionWithMark(context, area, this.caption.apply(items.size()), mouseX, mouseY);
        else if(items.isEmpty())
            area = caption(context, area, Message.translatable("papyrus.preview.no_items", "No items"));
        if(items.isEmpty()){
            this.pages = 1;
            emptySlot(context, area);
            return;
        }

        if(this.cycling || items.size() == 1){
            int index = this.advance(context, items.size(), CYCLE_MILLIS);
            int scale = largeScale(area);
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

    private Rect captionWithMark(DrawContext context, Rect area, Message message, int mouseX, int mouseY){
        boolean marked = this.mark != null && hasCaption(context, area) && !this.mark.getTooltip().isEmpty();
        if(this.mark != null)
            this.mark.setVisible(marked);
        if(!marked)
            return caption(context, area, message);
        int height = captionHeight(context);
        int width = context.getText().width(message);
        int left = area.x() + (area.width() - width - MARK_GAP - InfoMark.SIZE) / 2;
        int y = area.bottom() - height + 2;
        context.text(message, left, y, Theme.TEXT_MUTED, false);
        this.mark.setBounds(new Rect(left + width + MARK_GAP, y - 2, InfoMark.SIZE, InfoMark.SIZE));
        this.mark.render(context, mouseX, mouseY);
        return new Rect(area.x(), area.y(), area.width(), area.height() - height);
    }

    /**
     * An item slot with a dashed edge, as large as a single item is drawn: there is nothing to show.
     */
    private static void emptySlot(DrawContext context, Rect area){
        int side = ICON * largeScale(area);
        int x = area.x() + (area.width() - side) / 2, y = area.y() + (area.height() - side) / 2;
        Shapes.round(context, x, y, side, side, Theme.RADIUS, Shapes.withAlpha(Theme.TEXT_MUTED, 0.07f));
        int dash = side > ICON ? 4 : 2;
        int count = (side + dash) / (2 * dash);
        int start = (side - (2 * count - 1) * dash) / 2;
        int colour = Shapes.withAlpha(Theme.TEXT_MUTED, 0.6f);
        for(int i = 0; i < count; i++){
            int at = start + 2 * dash * i;
            context.fill(x + at, y, dash, 1, colour);
            context.fill(x + at, y + side - 1, dash, 1, colour);
            context.fill(x, y + at, 1, dash, colour);
            context.fill(x + side - 1, y + at, 1, dash, colour);
        }
    }

    private static int largeScale(Rect area){
        return Math.max(1, Math.min(LARGE_SCALE, Math.min(area.width(), area.height()) / ICON));
    }

    private static int fitting(Rect area, int scale){
        int cell = (ICON + GAP) * scale;
        return area.width() / cell * (area.height() / cell);
    }

    private void item(DrawContext context, ItemStack stack, int x, int y, int scale, int mouseX, int mouseY){
        context.item(stack, x, y, ICON * scale);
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
        this.pages = pages;
        return this.page;
    }

    private void turnPage(int by){
        this.page = Math.floorMod(this.page + by, this.pages);
        this.pageMillis = -1;
    }

    /**
     * Only when there is something to leaf through.
     */
    @Override
    public boolean isFocusable(){
        return this.isVisible() && this.pages > 1;
    }

    @Override
    public boolean keyPressed(KeyInput input){
        if(!this.isFocused() || this.pages <= 1)
            return false;
        if(input.is(Keys.LEFT))
            this.turnPage(-1);
        else if(input.is(Keys.RIGHT) || input.isActivate())
            this.turnPage(1);
        else
            return false;
        return true;
    }

    @Override
    public void narrate(Narration narration){
        if(this.pages > 1)
            narration.usage(Message.translatable("papyrus.widget.usage.pages", "Left and Right show other items"));
    }

    @Override
    public boolean mouseClicked(MouseInput input, boolean doubleClick){
        if(!input.isLeft() || !this.isHovered(input.x(), input.y()))
            return false;
        if(this.mark != null && this.mark.isVisible() && this.mark.mouseClicked(input, doubleClick))
            return true;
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
