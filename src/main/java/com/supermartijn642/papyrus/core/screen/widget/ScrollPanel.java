package com.supermartijn642.papyrus.core.screen.widget;

import com.supermartijn642.papyrus.api.screen.AnimationMode;
import com.supermartijn642.papyrus.api.screen.ContainerWidget;
import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.KeyInput;
import com.supermartijn642.papyrus.api.screen.Keys;
import com.supermartijn642.papyrus.api.screen.MouseInput;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.api.screen.ScreenContext;
import com.supermartijn642.papyrus.api.screen.Widget;
import com.supermartijn642.papyrus.api.screen.WidgetBase;

import java.util.List;
import java.util.Objects;
import java.util.function.ToIntFunction;

/**
 * Shows a taller widget in a clipped view with a scrollbar. The content gets the panel's width (less the scrollbar)
 * and its preferred height; it is drawn and hit-tested shifted by the scroll position. Keeps the focused descendant in
 * view.
 */
public class ScrollPanel extends WidgetBase {

    private static final int WHEEL_STEP = 36;
    private static final int BAR_GAP = 3;
    /**
     * The width the content loses when the scrollbar shows.
     */
    public static final int BAR_SPACE = Theme.SCROLLBAR_WIDTH + BAR_GAP;
    private static final int FOCUS_MARGIN = 2;
    /**
     * A mouse position no widget contains, for content that shouldn't see the mouse.
     */
    private static final int OUTSIDE = -100000;

    /**
     * The first visible y of the panel being drawn, in its content's coordinates. Only used on the render thread.
     */
    private static int viewTop;

    private final Widget content;
    private final ScrollState scroll = new ScrollState();
    private final ScrollBar bar = new ScrollBar();
    private boolean barVisible, contentCaptured;
    private int contentWidth, contentHeight = -1;
    private Widget lastFocus;
    private ToIntFunction<Widget> topCover = widget -> 0;

    public ScrollPanel(Widget content){
        this.content = Objects.requireNonNull(content);
    }

    /**
     * The first y that isn't cut off, for a widget that is being drawn; 0 outside a scroll panel.
     */
    public static int getViewTop(){
        return viewTop;
    }

    /**
     * For content that covers the top of the view: how much of it isn't free for the widget when that gets the focus.
     */
    public void setTopCover(ToIntFunction<Widget> topCover){
        this.topCover = Objects.requireNonNull(topCover);
    }

    public Widget getContent(){
        return this.content;
    }

    public ScrollState getScroll(){
        return this.scroll;
    }

    /**
     * Scrolls so the area, in content coordinates (relative to the content's top left), is visible.
     */
    public void scrollTo(Rect area){
        this.scroll.ensureVisible(area.y(), area.bottom(), this.getBounds().height(), Controls.millis(this), Controls.animationMode(this));
    }

    /**
     * Lays the content out again after its height changed.
     */
    public void relayout(){
        if(this.content instanceof ContainerWidget container)
            container.relayout();
        this.layout();
    }

    @Override
    public List<? extends Widget> getChildren(){
        return List.of(this.content);
    }

    @Override
    public int getPreferredWidth(){
        return this.content.getPreferredWidth();
    }

    @Override
    public int getMinimumWidth(){
        return this.content.getMinimumWidth();
    }

    @Override
    public int getPreferredHeight(int width){
        return this.content.getPreferredHeight(width);
    }

    @Override
    public void attach(ScreenContext context){
        super.attach(context);
        this.content.attach(context);
        this.layout();
    }

    @Override
    public void detach(){
        this.content.detach();
        this.lastFocus = null;
        super.detach();
    }

    @Override
    protected void onBoundsChanged(Rect oldBounds){
        this.layout();
    }

    @Override
    public void tick(){
        this.content.tick();
    }

    /**
     * Gives the content its width and height, and decides whether the scrollbar is needed.
     */
    private void layout(){
        Rect bounds = this.getBounds();
        int width = bounds.width();
        int height = this.content.getPreferredHeight(width);
        this.barVisible = height > bounds.height();
        if(this.barVisible){
            width = Math.max(0, width - BAR_SPACE);
            height = this.content.getPreferredHeight(width);
        }
        this.contentWidth = width;
        this.contentHeight = height;
        this.content.setBounds(new Rect(bounds.x(), bounds.y(), width, height));
        this.scroll.setMaximum(height - bounds.height());
    }

    private Rect track(){
        Rect bounds = this.getBounds();
        // Wider than the thumb, so it is easy to grab
        return new Rect(bounds.right() - BAR_SPACE, bounds.y(), BAR_SPACE, bounds.height());
    }

    /**
     * How far the content is shifted up, in whole pixels.
     */
    private int offset(){
        return (int)Math.round(this.scroll.getPosition(Controls.millis(this)));
    }

    @Override
    public double toChildY(double y){
        return y + this.offset();
    }

    private MouseInput shifted(MouseInput input){
        return new MouseInput(input.x(), input.y() + this.offset(), input.button(), input.modifiers());
    }

    // input

    @Override
    public boolean mouseClicked(MouseInput input, boolean doubleClick){
        this.contentCaptured = false;
        if(!this.isHovered(input.x(), input.y()))
            return false;
        if(this.barVisible && input.isLeft()){
            double position = this.scroll.getPosition(Controls.millis(this));
            if(this.bar.mouseClicked(this.track(), this.scroll, position, this.getBounds().height(), input.x(), input.y()))
                return true;
        }
        if(this.content.mouseClicked(this.shifted(input), doubleClick)){
            this.contentCaptured = true;
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(MouseInput input, double dragX, double dragY){
        if(this.bar.isDragging())
            return this.bar.mouseDragged(this.track(), this.scroll, this.getBounds().height(), input.y());
        return this.contentCaptured && this.content.mouseDragged(this.shifted(input), dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseInput input){
        if(this.bar.mouseReleased())
            return true;
        boolean captured = this.contentCaptured;
        this.contentCaptured = false;
        return captured && this.content.mouseReleased(this.shifted(input));
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY){
        if(!this.isHovered(mouseX, mouseY))
            return false;
        if(this.content.mouseScrolled(mouseX, mouseY + this.offset(), scrollX, scrollY))
            return true;
        if(this.scroll.getMaximum() <= 0 || scrollY == 0)
            return false;
        this.scroll.scrollBy(-scrollY * WHEEL_STEP, Controls.millis(this), Controls.animationMode(this));
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input){
        if(this.scroll.getMaximum() <= 0 || input.hasControl() || input.hasAlt())
            return false;
        long millis = Controls.millis(this);
        AnimationMode mode = Controls.animationMode(this);
        double page = Math.max(WHEEL_STEP, this.getBounds().height() - WHEEL_STEP);
        if(input.is(Keys.PAGE_UP))
            this.scroll.scrollBy(-page, millis, mode);
        else if(input.is(Keys.PAGE_DOWN))
            this.scroll.scrollBy(page, millis, mode);
        else if(input.is(Keys.HOME))
            this.scroll.scrollBy(-this.scroll.getMaximum(), millis, mode);
        else if(input.is(Keys.END))
            this.scroll.scrollBy(this.scroll.getMaximum(), millis, mode);
        else
            return false;
        return true;
    }

    // drawing

    @Override
    public void render(DrawContext context, int mouseX, int mouseY){
        Rect bounds = this.getBounds();
        if(this.content.getPreferredHeight(this.contentWidth) != this.contentHeight)
            this.layout();
        this.followFocus();

        int offset = this.offset();
        boolean inside = bounds.contains(mouseX, mouseY);
        context.pushClip(bounds);
        context.pushTransform();
        context.translate(0, -offset);
        int outerViewTop = viewTop;
        viewTop = bounds.y() + offset;
        try{
            this.content.render(context, inside ? mouseX : OUTSIDE, inside ? mouseY + offset : OUTSIDE);
        }finally{
            viewTop = outerViewTop;
        }
        context.popTransform();
        context.popClip();

        if(this.barVisible){
            Rect track = this.track();
            boolean highlighted = this.bar.isDragging() || track.contains(mouseX, mouseY);
            this.bar.render(context, track, this.scroll.getPosition(context.getClock().getMillis()), this.scroll.getMaximum(),
                bounds.height(), highlighted);
        }
    }

    /**
     * Scrolls to a descendant that just got focus, so tabbing through a long page keeps the focused row in view.
     */
    private void followFocus(){
        ScreenContext context = this.getContext();
        if(context == null)
            return;
        Widget focus = context.getFocus();
        if(focus == this.lastFocus)
            return;
        this.lastFocus = focus;
        if(focus == null || focus == this.content || !contains(this.content, focus))
            return;
        Rect area = focus.getBounds();
        int top = area.y() - this.content.getBounds().y();
        int margin = FOCUS_MARGIN + this.topCover.applyAsInt(focus);
        this.scrollTo(new Rect(0, top - margin, area.width(), margin + area.height() + FOCUS_MARGIN));
    }

    private static boolean contains(Widget parent, Widget target){
        for(Widget child : parent.getChildren()){
            if(child == target || contains(child, target))
                return true;
        }
        return false;
    }
}
