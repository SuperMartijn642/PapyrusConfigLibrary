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
import com.supermartijn642.papyrus.api.screen.Widget;
import com.supermartijn642.papyrus.api.screen.WidgetBase;
import com.supermartijn642.papyrus.api.screen.editor.Choice;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * A scrolling list of choices with icons, filtered by text, for pickers and the pause-menu list. Up and Down move the
 * highlight, Enter or a click picks; only the visible rows are drawn, so registries with thousands of entries stay
 * fast.
 * <p>
 * Key presses are handled whether or not the list has focus, so a picker can pass Up, Down and Enter on from its search
 * field.
 */
public class SelectionList<T> extends WidgetBase {

    private static final int ROW_HEIGHT = 20;
    private static final int ICON_SIZE = 16;
    private static final int ROW_PADDING = 4;
    /**
     * Space between the edge of the list and the rows.
     */
    private static final int ROW_INSET = 1;
    private static final int TEXT_INSET = 6;
    private static final int ACCENT_WIDTH = 2;
    private static final int ACCENT_MARGIN = 3;
    private static final int PREFERRED_WIDTH = 200;
    private static final int PREFERRED_MIN_ROWS = 3;
    private static final int PREFERRED_MAX_ROWS = 10;

    private final Consumer<T> onPick;
    private final ScrollState scroll = new ScrollState();
    private final ScrollBar bar = new ScrollBar();
    private final Interaction interaction = new Interaction();
    private final AnimatedValue hoverIn = new AnimatedValue(0, Theme.HOVER_MILLIS, true);
    private final AnimatedValue hoverOut = new AnimatedValue(0, Theme.HOVER_MILLIS, true);
    /**
     * The top of the selection, in content coordinates.
     */
    private final AnimatedValue selection = new AnimatedValue(0, Theme.SLIDE_MILLIS, false);
    private List<Choice<T>> all = List.of();
    private List<Choice<T>> shown = List.of();
    private List<String> searchKeys;
    private String filter = "";
    private int highlighted = -1;
    private int hoveredRow = -1, leftRow = -1;
    private boolean pendingReveal, selectionPlaced;
    /**
     * Whether the scrollbar is being dragged while another widget, like the search field, has the focus and keeps it.
     */
    private boolean focusElsewhere;

    public SelectionList(Collection<Choice<T>> choices, Consumer<T> onPick){
        this.onPick = Objects.requireNonNull(onPick);
        this.all = List.copyOf(choices);
        this.shown = this.all;
    }

    public void setChoices(Collection<Choice<T>> choices){
        T previous = this.getHighlightedValue();
        this.all = List.copyOf(choices);
        this.searchKeys = null;
        this.refilter(previous);
    }

    /**
     * Shows only the choices whose name or value text contains every word of the filter.
     */
    public void setFilter(String filter){
        String clean = filter == null ? "" : filter.strip();
        if(clean.equals(this.filter))
            return;
        T previous = this.getHighlightedValue();
        this.filter = clean;
        this.refilter(previous);
    }

    public List<Choice<T>> getShown(){
        return Collections.unmodifiableList(this.shown);
    }

    public void setHighlighted(T value){
        int index = this.indexOf(value);
        this.highlighted = index;
        if(index >= 0)
            this.reveal(index);
    }

    /**
     * The value of the highlighted row, or null when nothing is highlighted.
     */
    public T getHighlightedValue(){
        return this.highlighted >= 0 && this.highlighted < this.shown.size() ? this.shown.get(this.highlighted).value() : null;
    }

    private int indexOf(T value){
        if(value == null)
            return -1;
        for(int i = 0; i < this.shown.size(); i++){
            if(this.shown.get(i).value().equals(value))
                return i;
        }
        return -1;
    }

    // filtering

    private void refilter(T previous){
        if(this.filter.isEmpty()){
            this.shown = this.all;
        }else{
            String[] words = this.filter.toLowerCase(Locale.ROOT).split("\\s+");
            List<String> keys = this.keys();
            List<Choice<T>> result = new ArrayList<>();
            for(int i = 0; i < this.all.size(); i++){
                if(matches(keys.get(i), words))
                    result.add(this.all.get(i));
            }
            this.shown = result;
        }
        int index = this.indexOf(previous);
        this.highlighted = index >= 0 ? index : this.shown.isEmpty() ? -1 : 0;
        // the rows are different ones now, so nothing should slide or fade from where it was
        this.selectionPlaced = false;
        this.hoveredRow = -1;
        this.leftRow = -1;
        this.updateScroll();
        this.scroll.jumpTo(0);
        if(index >= 0)
            this.reveal(index);
    }

    private static boolean matches(String key, String[] words){
        for(String word : words){
            if(!word.isEmpty() && !key.contains(word))
                return false;
        }
        return true;
    }

    private List<String> keys(){
        if(this.searchKeys == null){
            List<String> keys = new ArrayList<>(this.all.size());
            for(Choice<T> choice : this.all)
                keys.add((Controls.translate(this, choice.name()) + " " + choice.value()).toLowerCase(Locale.ROOT));
            this.searchKeys = keys;
        }
        return this.searchKeys;
    }

    @Override
    public void attach(ScreenContext context){
        super.attach(context);
        this.selectionPlaced = false;
        // names are translated now, so searching can use the player's language
        this.searchKeys = null;
        if(!this.filter.isEmpty()){
            T previous = this.getHighlightedValue();
            this.refilter(previous);
        }
    }

    // size and scrolling

    @Override
    public int getPreferredWidth(){
        return PREFERRED_WIDTH;
    }

    @Override
    public int getMinimumWidth(){
        return 80;
    }

    @Override
    public int getPreferredHeight(int width){
        return Math.max(PREFERRED_MIN_ROWS, Math.min(PREFERRED_MAX_ROWS, this.shown.size())) * ROW_HEIGHT;
    }

    @Override
    protected void onBoundsChanged(Rect oldBounds){
        this.updateScroll();
        if(this.pendingReveal && this.getBounds().height() > 0 && this.highlighted >= 0)
            this.reveal(this.highlighted);
    }

    private void updateScroll(){
        this.scroll.setMaximum((double)this.shown.size() * ROW_HEIGHT - this.getBounds().height());
    }

    private boolean hasBar(){
        return this.scroll.getMaximum() > 0;
    }

    private Rect track(){
        Rect bounds = this.getBounds();
        return new Rect(bounds.right() - ScrollPanel.BAR_SPACE, bounds.y(), ScrollPanel.BAR_SPACE, bounds.height());
    }

    private int offset(){
        return (int)Math.round(this.scroll.getPosition(Controls.millis(this)));
    }

    private void reveal(int index){
        if(this.getBounds().height() <= 0){
            this.pendingReveal = true;
            return;
        }
        this.pendingReveal = false;
        this.scroll.ensureVisible((double)index * ROW_HEIGHT, (double)(index + 1) * ROW_HEIGHT, this.getBounds().height(),
            Controls.millis(this), Controls.animationMode(this));
    }

    private int rowAt(double mouseX, double mouseY){
        Rect bounds = this.getBounds();
        if(!bounds.contains(mouseX, mouseY) || (this.hasBar() && mouseX >= bounds.right() - ScrollPanel.BAR_SPACE))
            return -1;
        int row = (int)Math.floor((mouseY - bounds.y() + this.offset()) / ROW_HEIGHT);
        return row >= 0 && row < this.shown.size() ? row : -1;
    }

    // input

    @Override
    public boolean isFocusable(){
        return this.isVisible() && this.isEnabled() && !this.focusElsewhere;
    }

    @Override
    public boolean mouseClicked(MouseInput input, boolean doubleClick){
        if(!input.isLeft() || !this.isHovered(input.x(), input.y()))
            return false;
        if(!this.isEnabled())
            return true;
        if(this.hasBar()){
            double position = this.scroll.getPosition(Controls.millis(this));
            if(this.bar.mouseClicked(this.track(), this.scroll, position, this.getBounds().height(), input.x(), input.y())){
                Widget focus = this.getContext() == null ? null : this.getContext().getFocus();
                this.focusElsewhere = focus != null && focus != this;
                return true;
            }
        }
        Controls.requestFocus(this);
        int row = this.rowAt(input.x(), input.y());
        if(row >= 0){
            Controls.playClick(this);
            this.highlighted = row;
            this.pick(row);
        }
        return true;
    }

    private void pick(int row){
        this.interaction.press(this);
        this.onPick.accept(this.shown.get(row).value());
    }

    @Override
    public boolean mouseDragged(MouseInput input, double dragX, double dragY){
        return this.bar.mouseDragged(this.track(), this.scroll, this.getBounds().height(), input.y());
    }

    @Override
    public boolean mouseReleased(MouseInput input){
        this.focusElsewhere = false;
        return this.bar.mouseReleased();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY){
        if(!this.isHovered(mouseX, mouseY) || !this.hasBar() || scrollY == 0)
            return false;
        this.scroll.scrollBy(-scrollY * ROW_HEIGHT, Controls.millis(this), Controls.animationMode(this));
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input){
        if(!this.isEnabled() || input.hasControl() || input.hasAlt())
            return false;
        int count = this.shown.size();
        int page = Math.max(1, this.getBounds().height() / ROW_HEIGHT - 1);
        int target;
        if(input.is(Keys.UP))
            target = this.highlighted < 0 ? count - 1 : this.highlighted - 1;
        else if(input.is(Keys.DOWN))
            target = this.highlighted + 1;
        else if(input.is(Keys.PAGE_UP))
            target = this.highlighted - page;
        else if(input.is(Keys.PAGE_DOWN))
            target = this.highlighted + page;
        else if(input.is(Keys.HOME))
            target = 0;
        else if(input.is(Keys.END))
            target = count - 1;
        else if(input.isActivate()){
            if(this.highlighted < 0 || this.highlighted >= count)
                return false;
            this.pick(this.highlighted);
            return true;
        }else{
            return false;
        }
        if(count == 0)
            return true;
        target = Math.max(0, Math.min(count - 1, target));
        if(target != this.highlighted){
            this.highlighted = target;
            this.reveal(target);
            ScreenContext context = this.getContext();
            if(context != null)
                context.narrate(this);
        }
        return true;
    }

    // drawing

    @Override
    public void render(DrawContext context, int mouseX, int mouseY){
        Rect bounds = this.getBounds();
        TextMetrics metrics = context.getText();
        Controls.well(context, bounds);

        context.pushClip(bounds);
        if(this.shown.isEmpty()){
            String text = metrics.shorten(metrics.translate(WidgetText.NO_RESULTS), bounds.width() - ROW_PADDING * 2);
            context.text(text, bounds.x() + (bounds.width() - metrics.width(text)) / 2,
                Controls.centerTextY(context, bounds.y(), ROW_HEIGHT), Theme.TEXT_MUTED, false);
        }else{
            this.renderRows(context, metrics, mouseX, mouseY);
        }
        context.popClip();

        if(this.hasBar()){
            Rect track = this.track();
            boolean highlightedBar = this.bar.isDragging() || track.contains(mouseX, mouseY);
            this.bar.render(context, track, this.scroll.getPosition(context.getClock().getMillis()), this.scroll.getMaximum(),
                bounds.height(), highlightedBar);
        }
    }

    private void renderRows(DrawContext context, TextMetrics metrics, int mouseX, int mouseY){
        Rect bounds = this.getBounds();
        int offset = this.offset();
        int width = bounds.width() - (this.hasBar() ? ScrollPanel.BAR_SPACE : 0);
        int first = Math.max(0, offset / ROW_HEIGHT);
        int last = Math.min(this.shown.size() - 1, (offset + bounds.height()) / ROW_HEIGHT);
        int top = bounds.y() - offset;

        this.renderHover(context, this.isEnabled() ? this.rowAt(mouseX, mouseY) : -1, width, top);
        Rect selected = this.renderSelection(context, width, top);

        for(int i = first; i <= last; i++){
            Choice<T> choice = this.shown.get(i);
            int y = top + i * ROW_HEIGHT;
            int textX = bounds.x() + TEXT_INSET;
            if(choice.icon() != null){
                context.item(choice.icon(), textX, y + (ROW_HEIGHT - ICON_SIZE) / 2);
                textX += ICON_SIZE + ROW_PADDING;
            }
            String name = metrics.shorten(metrics.translate(choice.name()), Math.max(0, bounds.x() + width - ROW_PADDING - textX));
            int colour = this.isEnabled() ? Theme.TEXT : Theme.TEXT_DISABLED;
            context.text(name, textX, Controls.centerTextY(context, y, ROW_HEIGHT), colour, false);
        }

        if(selected != null)
            Controls.focusOutline(context, this, selected);
    }

    private void renderHover(DrawContext context, int hovered, int width, int top){
        AnimationClock clock = context.getClock();
        if(hovered != this.hoveredRow){
            float current = this.hoverIn.get(clock);
            float start = 0;
            if(hovered >= 0 && hovered == this.leftRow){
                // back onto the row that is still fading out
                start = this.hoverOut.get(clock);
                this.leftRow = -1;
            }
            if(this.hoveredRow >= 0){
                this.leftRow = this.hoveredRow;
                this.hoverOut.jump(current);
                this.hoverOut.set(0, clock);
            }
            this.hoveredRow = hovered;
            this.hoverIn.jump(start);
            if(hovered >= 0)
                this.hoverIn.set(1, clock);
        }
        if(this.leftRow >= 0)
            this.renderRowBackground(context, this.leftRow, width, top, this.hoverOut.get(clock));
        if(this.hoveredRow >= 0)
            this.renderRowBackground(context, this.hoveredRow, width, top, this.hoverIn.get(clock));
    }

    private void renderRowBackground(DrawContext context, int row, int width, int top, float alpha){
        if(alpha <= 0 || row >= this.shown.size())
            return;
        context.pushAlpha(alpha);
        Shapes.round(context, this.getBounds().x() + ROW_INSET, top + row * ROW_HEIGHT + ROW_INSET, width - ROW_INSET * 2,
            ROW_HEIGHT - ROW_INSET * 2, Theme.RADIUS, Theme.ROW_HOVER);
        context.popAlpha();
    }

    /**
     * Draws the background and accent bar of the highlighted row, sliding from where it was.
     *
     * @return the area of the selection, or null when nothing is highlighted
     */
    private Rect renderSelection(DrawContext context, int width, int top){
        if(this.highlighted < 0 || this.highlighted >= this.shown.size()){
            this.selectionPlaced = false;
            return null;
        }
        AnimationClock clock = context.getClock();
        float target = this.highlighted * ROW_HEIGHT;
        // Rows far apart aren't worth sliding between
        if(this.selectionPlaced && Math.abs(target - this.selection.get(clock)) <= this.getBounds().height())
            this.selection.set(target, clock);
        else
            this.selection.jump(target);
        this.selectionPlaced = true;

        Rect area = new Rect(this.getBounds().x() + ROW_INSET, top + Math.round(this.selection.get(clock)) + ROW_INSET,
            width - ROW_INSET * 2, ROW_HEIGHT - ROW_INSET * 2);
        this.interaction.update(context, false);
        Shapes.pushScale(context, area, 1 - 0.04f * this.interaction.press());
        Shapes.round(context, area, Theme.RADIUS, Theme.ROW_SELECTED);
        context.fill(area.x(), area.y() + ACCENT_MARGIN, ACCENT_WIDTH, area.height() - ACCENT_MARGIN * 2, Theme.ACCENT);
        context.popTransform();
        return area;
    }

    @Override
    public void narrate(Narration narration){
        if(this.shown.isEmpty()){
            narration.title(WidgetText.NO_RESULTS);
        }else{
            int index = Math.max(0, this.highlighted);
            Message name = this.shown.get(index).name();
            narration.title(name);
            narration.position(WidgetText.listPosition(index + 1, this.shown.size()));
        }
        narration.usage(WidgetText.USAGE_LIST);
    }
}
