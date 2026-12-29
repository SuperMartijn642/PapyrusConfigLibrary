package com.supermartijn642.papyrus.core.screen.widget;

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
import com.supermartijn642.papyrus.api.screen.editor.Choice;

import java.util.List;
import java.util.function.IntConsumer;

/**
 * The layer a cycle button opens: a small list next to the button with every option, the current one marked. Up and Down
 * move through it and Enter picks. Clicks outside it and Escape close it.
 */
final class ChoiceList<T> extends WidgetBase {

    private static final int PADDING = 3;
    private static final int ROW_HEIGHT = 14;
    private static final int ICON_ROW_HEIGHT = 18;
    private static final int ICON_SIZE = 16;
    private static final int ICON_GAP = 4;
    /**
     * The space left of the names for the mark of the current option.
     */
    private static final int MARK_WIDTH = 10;
    private static final int RIGHT_PADDING = 6;
    private static final int ANCHOR_GAP = 2;
    private static final int SCREEN_MARGIN = 4;
    private static final int OPEN_MILLIS = 110;
    private static final float START_SCALE = 0.9f;

    private final List<Choice<T>> choices;
    private final int current;
    private final WidgetBase anchor;
    private final IntConsumer pick;
    private final Runnable close;
    private final AnimatedValue grow = new AnimatedValue(0, OPEN_MILLIS, false);
    private final AnimatedValue fade = new AnimatedValue(0, OPEN_MILLIS, true);
    private Rect anchorBounds = Rect.EMPTY;
    private Rect panel = Rect.EMPTY;
    private boolean below = true;
    /**
     * The row the keyboard or the mouse is on.
     */
    private int highlighted;
    /**
     * The first row in view and how many fit.
     */
    private int first, visible;
    private int lastMouseX = Integer.MIN_VALUE, lastMouseY = Integer.MIN_VALUE;

    /**
     * @param pick  called with the index of a picked option, after the list is closed
     * @param close closes this list
     */
    ChoiceList(List<Choice<T>> choices, int current, WidgetBase anchor, IntConsumer pick, Runnable close){
        this.choices = choices;
        this.current = current;
        this.anchor = anchor;
        this.pick = pick;
        this.close = close;
        this.highlighted = Math.max(0, current);
    }

    private boolean hasIcons(){
        return this.choices.stream().anyMatch(choice -> choice.icon() != null);
    }

    private int rowHeight(){
        return this.hasIcons() ? ICON_ROW_HEIGHT : ROW_HEIGHT;
    }

    private void place(){
        Rect screen = this.getBounds();
        ScreenContext context = this.getContext();
        this.anchorBounds = context == null ? this.anchor.getBounds() : context.getBoundsOnScreen(this.anchor);
        int widest = 0;
        for(Choice<T> choice : this.choices)
            widest = Math.max(widest, Controls.textWidth(this, choice.name()));
        int content = MARK_WIDTH + (this.hasIcons() ? ICON_SIZE + ICON_GAP : 0) + widest + RIGHT_PADDING;
        int width = Math.min(screen.width() - 2 * SCREEN_MARGIN, Math.max(this.anchorBounds.width(), content + 2 * PADDING));
        // Lists that don't fit on the screen scroll
        this.visible = Math.max(1, Math.min(this.choices.size(), (screen.height() - 2 * SCREEN_MARGIN - 2 * PADDING) / this.rowHeight()));
        this.first = Math.max(0, Math.min(this.first, this.choices.size() - this.visible));
        int height = 2 * PADDING + this.visible * this.rowHeight();
        int x = Math.max(screen.x() + SCREEN_MARGIN, Math.min(screen.right() - width - SCREEN_MARGIN, this.anchorBounds.right() - width));
        // Below the button, else above it, else as low as the screen allows
        int y = this.anchorBounds.bottom() + ANCHOR_GAP;
        this.below = true;
        if(y + height > screen.bottom() - SCREEN_MARGIN){
            int above = this.anchorBounds.y() - ANCHOR_GAP - height;
            if(above >= screen.y() + SCREEN_MARGIN){
                y = above;
                this.below = false;
            }else
                y = Math.max(screen.y() + SCREEN_MARGIN, screen.bottom() - SCREEN_MARGIN - height);
        }
        this.panel = new Rect(x, y, width, height);
    }

    private Rect row(int index){
        int height = this.rowHeight();
        return new Rect(this.panel.x() + PADDING, this.panel.y() + PADDING + (index - this.first) * height, this.panel.width() - 2 * PADDING, height);
    }

    private int rowAt(double x, double y){
        for(int i = this.first; i < this.first + this.visible; i++){
            if(this.row(i).contains(x, y))
                return i;
        }
        return -1;
    }

    private void scrollTo(int index){
        this.place();
        if(index < this.first)
            this.first = index;
        else if(index >= this.first + this.visible)
            this.first = index - this.visible + 1;
    }

    @Override
    public int getPreferredWidth(){
        return 0;
    }

    @Override
    public int getPreferredHeight(int width){
        return 0;
    }

    @Override
    public void setBounds(Rect bounds){
        super.setBounds(bounds);
        this.scrollTo(this.highlighted);
    }

    @Override
    public void attach(ScreenContext context){
        super.attach(context);
        this.grow.set(1, context.getClock());
        this.fade.set(1, context.getClock());
    }

    @Override
    public void detach(){
        super.detach();
        // Also when the screen drops the layer itself, so the button forgets the list
        this.close.run();
    }

    @Override
    public boolean isFocusable(){
        return true;
    }

    @Override
    public boolean mouseClicked(MouseInput input, boolean doubleClick){
        this.place();
        if(!this.panel.contains(input.x(), input.y())){
            this.close.run();
            return true;
        }
        int index = this.rowAt(input.x(), input.y());
        if(index >= 0 && input.isLeft()){
            Controls.playClick(this);
            this.choose(index);
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY){
        this.first -= (int)Math.signum(scrollY);
        this.place();
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input){
        if(input.is(Keys.ESCAPE))
            this.close.run();
        else if(input.is(Keys.UP))
            this.highlight(Math.floorMod(this.highlighted - 1, this.choices.size()));
        else if(input.is(Keys.DOWN))
            this.highlight(Math.floorMod(this.highlighted + 1, this.choices.size()));
        else if(input.isActivate())
            this.choose(this.highlighted);
        else
            return false;
        return true;
    }

    private void highlight(int index){
        this.highlighted = index;
        this.scrollTo(index);
        ScreenContext context = this.getContext();
        if(context != null)
            context.narrate(this);
    }

    private void choose(int index){
        this.close.run();
        this.pick.accept(index);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY){
        this.place();
        // The mouse only takes the highlight when it moves, so it doesn't fight the arrow keys
        if(mouseX != this.lastMouseX || mouseY != this.lastMouseY){
            // The list can open under a mouse that lies still
            boolean moved = this.lastMouseX != Integer.MIN_VALUE;
            this.lastMouseX = mouseX;
            this.lastMouseY = mouseY;
            int over = moved ? this.rowAt(mouseX, mouseY) : -1;
            if(over >= 0)
                this.highlighted = over;
        }
        AnimationClock clock = context.getClock();
        float scale = START_SCALE + (1 - START_SCALE) * this.grow.get(clock);
        // Grows out of the side the button is on
        float originX = this.panel.right() - this.panel.width() / 2f, originY = this.below ? this.panel.y() : this.panel.bottom();
        context.pushAlpha(this.fade.get(clock));
        context.pushTransform();
        context.translate(originX, originY);
        context.scale(scale, scale);
        context.translate(-originX, -originY);
        Shapes.shadow(context, this.panel, Theme.WINDOW_RADIUS, 6, 0.12f);
        Shapes.round(context, this.panel, Theme.WINDOW_RADIUS, Theme.WINDOW);
        Shapes.ring(context, this.panel, Theme.WINDOW_RADIUS, Theme.SEPARATOR);
        for(int i = this.first; i < this.first + this.visible; i++)
            this.renderRow(context, i);
        context.popTransform();
        context.popAlpha();
    }

    private void renderRow(DrawContext context, int index){
        Choice<T> choice = this.choices.get(index);
        Rect row = this.row(index);
        if(index == this.highlighted)
            Shapes.round(context, row, Theme.RADIUS, Theme.WELL_HOVER);
        if(index == this.current)
            Shapes.round(context, row.x() + 3, row.y() + row.height() / 2 - 2, 4, 4, 2, Theme.ACCENT);
        int left = row.x() + MARK_WIDTH;
        if(choice.icon() != null)
            context.item(choice.icon(), left, row.y() + (row.height() - ICON_SIZE) / 2);
        if(this.hasIcons())
            left += ICON_SIZE + ICON_GAP;
        TextMetrics metrics = context.getText();
        String name = metrics.shorten(metrics.translate(choice.name()), Math.max(0, row.right() - left - 2));
        context.text(name, left, Controls.centerTextY(context, row.y(), row.height()),
            index == this.current || index == this.highlighted ? Theme.TEXT : Theme.TEXT_MUTED, false);
    }

    @Override
    public void narrate(Narration narration){
        narration.title(this.choices.get(this.highlighted).name());
        narration.position(WidgetText.listPosition(this.highlighted + 1, this.choices.size()));
        narration.usage(WidgetText.USAGE_LIST);
    }
}
