package com.supermartijn642.papyrus.api.screen;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * A widget holding other widgets, placed by a {@link Layout}. It draws its children in order and routes mouse input to
 * the topmost visible child under the mouse; drags and releases go to the child that took the click.
 */
public class ContainerWidget extends WidgetBase {

    private final List<Widget> children = new ArrayList<>();
    private Layout layout;
    private ArrowNavigation arrowNavigation = ArrowNavigation.NONE;
    private Widget pressed;
    private boolean arranged;

    public ContainerWidget(Layout layout){
        this.layout = Objects.requireNonNull(layout);
    }

    /**
     * Adds the child at the end and attaches it when this container is attached.
     */
    public <W extends Widget> W add(W child){
        Objects.requireNonNull(child);
        this.children.add(child);
        if(this.getContext() != null)
            child.attach(this.getContext());
        this.relayout();
        return child;
    }

    public void remove(Widget child){
        if(!this.children.remove(child))
            return;
        if(this.pressed == child)
            this.pressed = null;
        if(this.getContext() != null)
            child.detach();
        this.relayout();
    }

    public void clear(){
        if(this.children.isEmpty())
            return;
        List<Widget> removed = new ArrayList<>(this.children);
        this.children.clear();
        this.pressed = null;
        if(this.getContext() != null)
            removed.forEach(Widget::detach);
        this.relayout();
    }

    /**
     * Replaces the children. Those that were already there stay attached, so a focused field or a drag inside them goes on.
     *
     * @param children the new children, each at most once
     */
    public void setChildren(List<? extends Widget> children){
        Set<Widget> old = Collections.newSetFromMap(new IdentityHashMap<>());
        old.addAll(this.children);
        List<Widget> added = new ArrayList<>();
        for(Widget child : children){
            if(!old.remove(Objects.requireNonNull(child)))
                added.add(child);
        }
        this.children.clear();
        this.children.addAll(children);
        // What is left wasn't in the new list
        if(old.contains(this.pressed))
            this.pressed = null;
        if(this.getContext() != null){
            old.forEach(Widget::detach);
            for(Widget child : added)
                child.attach(this.getContext());
        }
        this.relayout();
    }

    @Override
    public List<? extends Widget> getChildren(){
        return Collections.unmodifiableList(this.children);
    }

    public Layout getLayout(){
        return this.layout;
    }

    /**
     * Changes the layout; the children are placed again.
     */
    public void setLayout(Layout layout){
        this.layout = Objects.requireNonNull(layout);
        this.relayout();
    }

    /**
     * Places the children again, after a child's size changed. Does nothing before this container has a place itself, so
     * the layout isn't asked while the first children are still being added.
     */
    public void relayout(){
        if(!this.arranged && this.getBounds().equals(Rect.EMPTY))
            return;
        this.arranged = true;
        this.layout.arrange(this.children, this.getBounds());
    }

    @Override
    public ArrowNavigation getArrowNavigation(){
        return this.arrowNavigation;
    }

    public void setArrowNavigation(ArrowNavigation arrowNavigation){
        this.arrowNavigation = Objects.requireNonNull(arrowNavigation);
    }

    @Override
    public void attach(ScreenContext context){
        super.attach(context);
        for(Widget child : new ArrayList<>(this.children))
            child.attach(context);
    }

    @Override
    public void detach(){
        this.pressed = null;
        for(Widget child : new ArrayList<>(this.children))
            child.detach();
        super.detach();
    }

    @Override
    public int getPreferredWidth(){
        return this.layout.getPreferredWidth(this.children);
    }

    @Override
    public int getMinimumWidth(){
        return this.layout.getMinimumWidth(this.children);
    }

    @Override
    public int getPreferredHeight(int width){
        return this.layout.getPreferredHeight(this.children, width);
    }

    @Override
    protected void onBoundsChanged(Rect oldBounds){
        this.relayout();
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY){
        for(Widget child : new ArrayList<>(this.children)){
            if(child.isVisible())
                child.render(context, mouseX, mouseY);
        }
    }

    @Override
    public void tick(){
        for(Widget child : new ArrayList<>(this.children))
            child.tick();
    }

    @Override
    public boolean mouseClicked(MouseInput input, boolean doubleClick){
        // A press whose release never came doesn't stay attached to its widget
        this.pressed = null;
        List<Widget> snapshot = new ArrayList<>(this.children);
        for(int i = snapshot.size() - 1; i >= 0; i--){
            Widget child = snapshot.get(i);
            if(!child.isVisible() || !child.getBounds().contains(input.x(), input.y()))
                continue;
            if(child.mouseClicked(input, doubleClick)){
                this.pressed = child;
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseReleased(MouseInput input){
        Widget child = this.pressed;
        this.pressed = null;
        return child != null && child.mouseReleased(input);
    }

    @Override
    public boolean mouseDragged(MouseInput input, double dragX, double dragY){
        return this.pressed != null && this.pressed.mouseDragged(input, dragX, dragY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY){
        List<Widget> snapshot = new ArrayList<>(this.children);
        for(int i = snapshot.size() - 1; i >= 0; i--){
            Widget child = snapshot.get(i);
            if(!child.isVisible() || !child.getBounds().contains(mouseX, mouseY))
                continue;
            if(child.mouseScrolled(mouseX, mouseY, scrollX, scrollY))
                return true;
        }
        return false;
    }
}
