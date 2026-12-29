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
import com.supermartijn642.papyrus.api.screen.TextMetrics;
import com.supermartijn642.papyrus.api.screen.WidgetBase;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Tabs in a well, with a pill that slides to the selected one. They have the same width, unless a name only fits when its
 * tab gets more; when that isn't enough either, the names are smaller. Left and Right move between tabs while focused;
 * Ctrl+Tab and Ctrl+Shift+Tab are handled by the page. A tab can carry a badge (a count while searching), which becomes a
 * dot when it doesn't fit.
 */
public class TabBar<T> extends WidgetBase {

    private static final int TAB_PADDING = 8;
    private static final int HEIGHT = 18;
    private static final int PILL_INSET = 1;
    private static final int BADGE_GAP = 3;
    private static final int DOT_SIZE = 4;
    private static final int MINIMUM_TAB_WIDTH = 40;
    /**
     * The space a tab keeps free around its name.
     */
    private static final int NAME_MARGIN = PILL_INSET * 4;
    private static final float SMALL_SCALE = 2 / 3f;

    private final List<T> tabs;
    private final Function<T,Message> names;
    private final Consumer<T> onSelect;
    private final Map<T,Message> badges = new HashMap<>();
    private final Map<T,Integer> counts = new HashMap<>();
    private final Interaction interaction = new Interaction();
    private final AnimatedValue pillX = new AnimatedValue(0, Theme.SLIDE_MILLIS, false);
    private final AnimatedValue pillWidth = new AnimatedValue(0, Theme.SLIDE_MILLIS, false);
    private final AnimatedValue[] hovers;
    private int selected;
    /**
     * The width the pill was last placed for, -1 before it was placed.
     */
    private int placedWidth = -1;

    public TabBar(List<T> tabs, Function<T,Message> names, Consumer<T> onSelect){
        this.tabs = List.copyOf(tabs);
        this.names = Objects.requireNonNull(names);
        this.onSelect = Objects.requireNonNull(onSelect);
        this.hovers = new AnimatedValue[this.tabs.size()];
        for(int i = 0; i < this.hovers.length; i++)
            this.hovers[i] = new AnimatedValue(0, Theme.HOVER_MILLIS, true);
    }

    public T getSelected(){
        return this.tabs.isEmpty() ? null : this.tabs.get(this.selected);
    }

    /**
     * Selects the tab without calling the listener.
     */
    public void setSelected(T tab){
        int index = this.tabs.indexOf(tab);
        if(index >= 0)
            this.selected = index;
    }

    /**
     * Shows the text after the tab's name, or nothing with null.
     */
    public void setBadge(T tab, Message badge){
        if(badge == null)
            this.badges.remove(tab);
        else
            this.badges.put(tab, badge);
    }

    /**
     * Shows a quiet number of entries behind the tab's name, or nothing with null. The numbers only show when every
     * tab's name keeps its full size next to its number.
     */
    public void setCount(T tab, Integer count){
        if(count == null)
            this.counts.remove(tab);
        else
            this.counts.put(tab, count);
    }

    @Override
    public int getPreferredWidth(){
        int widest = 0;
        for(T tab : this.tabs){
            int width = Controls.textWidth(this, this.names.apply(tab));
            Integer count = this.counts.get(tab);
            if(count != null)
                width += BADGE_GAP + Controls.textWidth(this, Message.literal(count.toString()));
            Message badge = this.badges.get(tab);
            if(badge != null)
                width += BADGE_GAP + Controls.textWidth(this, badge);
            widest = Math.max(widest, width);
        }
        return (widest + TAB_PADDING * 2) * this.tabs.size() + PILL_INSET * 2;
    }

    @Override
    public int getMinimumWidth(){
        return Math.min(this.getPreferredWidth(), this.tabs.size() * MINIMUM_TAB_WIDTH);
    }

    @Override
    public int getPreferredHeight(int width){
        return HEIGHT;
    }

    @Override
    public boolean isFocusable(){
        return this.isVisible() && this.isEnabled() && !this.tabs.isEmpty();
    }

    // layout

    private int innerWidth(){
        return Math.max(0, this.getBounds().width() - PILL_INSET * 2);
    }

    private int nameWidth(int index){
        return Controls.textWidth(this, this.names.apply(this.tabs.get(index))) + NAME_MARGIN;
    }

    /**
     * The scale of the names: smaller when they don't all fit next to each other.
     */
    private float textScale(){
        int total = 0;
        for(int i = 0; i < this.tabs.size(); i++)
            total += this.nameWidth(i);
        return total <= this.innerWidth() ? 1 : SMALL_SCALE;
    }

    /**
     * The width the tab's count takes behind its name, 0 without one.
     */
    private int countWidth(int index){
        Integer count = this.counts.get(this.tabs.get(index));
        return count == null ? 0 : BADGE_GAP + Controls.textWidth(this, Message.literal(count.toString()));
    }

    /**
     * Whether the counts fit: every name and its count next to each other at full size.
     */
    private boolean showsCounts(){
        int total = 0;
        for(int i = 0; i < this.tabs.size(); i++)
            total += this.nameWidth(i) + this.countWidth(i);
        return total <= this.innerWidth();
    }

    /**
     * The left edges of the tabs relative to the bounds, and the right edge of the last one.
     */
    private int[] edges(){
        int count = this.tabs.size(), inner = this.innerWidth();
        float scale = this.textScale();
        boolean counts = this.showsCounts();
        float[] widths = new float[count];
        float total = 0, widest = 0;
        for(int i = 0; i < count; i++){
            widths[i] = (this.nameWidth(i) - NAME_MARGIN) * scale + NAME_MARGIN + (counts ? this.countWidth(i) : 0);
            total += widths[i];
            widest = Math.max(widest, widths[i]);
        }
        boolean equal = widest * count <= inner || total > inner;
        int[] edges = new int[count + 1];
        float x = PILL_INSET;
        for(int i = 0; i < count; i++){
            edges[i] = Math.round(x);
            x += equal ? (float)inner / count : widths[i] + (inner - total) / count;
        }
        edges[count] = PILL_INSET + inner;
        return edges;
    }

    private int tabAt(double mouseX){
        double x = mouseX - this.getBounds().x();
        int[] edges = this.edges();
        for(int i = 0; i < this.tabs.size(); i++){
            if(x >= edges[i] && x < edges[i + 1])
                return i;
        }
        return -1;
    }

    // input

    @Override
    public boolean mouseClicked(MouseInput input, boolean doubleClick){
        ScreenContext context = this.getContext();
        if(!input.isLeft() || context == null || !this.isHovered(input.x(), input.y()))
            return false;
        if(!this.isEnabled())
            return true;
        int index = this.tabAt(input.x());
        Controls.requestFocus(this);
        if(index >= 0 && index != this.selected){
            Controls.playClick(this);
            this.select(index);
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input){
        if(!this.isFocused() || !this.isEnabled() || input.hasControl() || input.hasAlt())
            return false;
        if(input.is(Keys.LEFT)){
            this.select(Math.max(0, this.selected - 1));
            return true;
        }
        if(input.is(Keys.RIGHT)){
            this.select(Math.min(this.tabs.size() - 1, this.selected + 1));
            return true;
        }
        return false;
    }

    private void select(int index){
        if(index < 0 || index >= this.tabs.size() || index == this.selected)
            return;
        this.selected = index;
        this.interaction.press(this);
        this.onSelect.accept(this.tabs.get(index));
        ScreenContext context = this.getContext();
        if(context != null)
            context.narrate(this);
    }

    // drawing

    @Override
    public void render(DrawContext context, int mouseX, int mouseY){
        if(this.tabs.isEmpty())
            return;
        Rect bounds = this.getBounds();
        AnimationClock clock = context.getClock();
        boolean enabled = this.isEnabled();
        this.interaction.update(context, false);
        int height = Math.min(bounds.height(), HEIGHT);
        int y = bounds.y() + (bounds.height() - height) / 2;
        Rect well = new Rect(bounds.x(), y, bounds.width(), height);
        Controls.well(context, well);

        int[] edges = this.edges();
        float scale = this.textScale();
        int target = edges[this.selected], targetWidth = edges[this.selected + 1] - target;
        if(this.placedWidth != bounds.width()){
            this.pillX.jump(target);
            this.pillWidth.jump(targetWidth);
            this.placedWidth = bounds.width();
        }else{
            this.pillX.set(target, clock);
            this.pillWidth.set(targetWidth, clock);
        }
        Rect pill = new Rect(bounds.x() + Math.round(this.pillX.get(clock)), y + PILL_INSET,
            Math.round(this.pillWidth.get(clock)), height - PILL_INSET * 2);
        Shapes.pushScale(context, pill, 1 - 0.08f * this.interaction.press());
        Shapes.round(context, pill, Theme.RADIUS, Theme.CARD);
        Controls.focusOutline(context, this, pill);
        context.popTransform();

        int hovered = enabled && well.contains(mouseX, mouseY) ? this.tabAt(mouseX) : -1;
        for(int i = 0; i < this.tabs.size(); i++){
            this.hovers[i].set(i == hovered ? 1 : 0, clock);
            int colour = !enabled ? Theme.TEXT_DISABLED
                : i == this.selected ? Theme.TEXT : Shapes.mix(Theme.TEXT_MUTED, Theme.TEXT, this.hovers[i].get(clock));
            int left = edges[i], right = edges[i + 1];
            Rect area = new Rect(bounds.x() + left + PILL_INSET * 2, y, Math.max(0, right - left - PILL_INSET * 4), height);
            this.renderTabText(context, this.tabs.get(i), area, scale, colour);
        }
    }

    private void renderTabText(DrawContext context, T tab, Rect area, float scale, int colour){
        TextMetrics metrics = context.getText();
        String name = metrics.translate(this.names.apply(tab));
        Message badge = this.badges.get(tab);
        String badgeText = badge == null ? null : metrics.translate(badge);
        int badgeWidth = badgeText == null ? 0 : BADGE_GAP + metrics.width(badgeText);
        Integer count = this.showsCounts() ? this.counts.get(tab) : null;
        int countWidth = count == null ? 0 : BADGE_GAP + metrics.width(count.toString());
        int nameWidth = Math.round(metrics.width(name) * scale) + countWidth;
        boolean dot = badgeText != null && (scale < 1 || nameWidth + badgeWidth > area.width());
        if(dot)
            badgeWidth = BADGE_GAP + DOT_SIZE;
        // Without room next to the name the dot goes in the tab's corner
        boolean corner = dot && nameWidth + badgeWidth > area.width();
        if(corner)
            badgeWidth = 0;
        String shown = metrics.shorten(name, (int)Math.ceil(area.width() / scale));
        int shownWidth = Math.round(metrics.width(shown) * scale);
        int textX = area.x() + Math.max(0, (area.width() - shownWidth - countWidth - badgeWidth) / 2);
        int textY = Controls.centerTextY(context, area.y(), area.height());
        if(scale < 1){
            context.pushTransform();
            context.translate(textX, area.y() + (area.height() - metrics.lineHeight() * scale) / 2);
            context.scale(scale, scale);
            context.text(shown, 0, 0, colour, false);
            context.popTransform();
        }else
            context.text(shown, textX, textY, colour, false);
        if(count != null)
            context.text(count.toString(), textX + shownWidth + BADGE_GAP, textY, Theme.TEXT_DISABLED, false);
        if(badgeText == null)
            return;
        int badgeX = textX + shownWidth + countWidth + BADGE_GAP;
        if(corner)
            Shapes.round(context, area.right() - DOT_SIZE, area.y() + PILL_INSET, DOT_SIZE, DOT_SIZE, 1, Theme.TEXT_CHANGED);
        else if(dot)
            Shapes.round(context, badgeX, area.y() + (area.height() - DOT_SIZE) / 2, DOT_SIZE, DOT_SIZE, 1, Theme.TEXT_CHANGED);
        else
            context.text(badgeText, badgeX, textY, Theme.TEXT_CHANGED, false);
    }

    @Override
    public void narrate(Narration narration){
        T tab = this.getSelected();
        if(tab == null)
            return;
        Message name = this.names.apply(tab);
        Integer count = this.counts.get(tab);
        if(count != null)
            name = count == 1
                ? Message.translatable("papyrus.widget.tab_count_one", "%s, 1 setting", name)
                : Message.translatable("papyrus.widget.tab_count", "%s, %s settings", name, count);
        Message badge = this.badges.get(tab);
        narration.title(badge == null ? name : WidgetText.value(name, badge));
        narration.position(WidgetText.tabPosition(this.selected + 1, this.tabs.size()));
        narration.usage(WidgetText.USAGE_TABS);
    }
}
