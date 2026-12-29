package com.supermartijn642.papyrus.core.screen.root;

import com.supermartijn642.papyrus.api.screen.ArrowNavigation;
import com.supermartijn642.papyrus.api.screen.KeyInput;
import com.supermartijn642.papyrus.api.screen.Keys;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.api.screen.Widget;

import java.util.ArrayList;
import java.util.List;

/**
 * Keyboard focus within one layer: Tab and Shift+Tab walk the focusable visible widgets in tree order, arrow keys move
 * within the nearest container whose {@link Widget#getArrowNavigation()} isn't NONE (GRID by widget positions). A
 * widget that is a {@link FocusOrder} chooses another order. Pure logic over the widget tree, tested without the game.
 */
public final class FocusManager {

    /**
     * How much further off the line a candidate in a grid may be, per pixel, than one straight ahead.
     */
    private static final int CROSS_AXIS_WEIGHT = 3;

    private final Widget layer;
    private Widget focus;
    private boolean keyboard;

    public FocusManager(Widget layer){
        this.layer = layer;
    }

    public Widget getLayer(){
        return this.layer;
    }

    public Widget getFocus(){
        return this.focus;
    }

    public boolean isKeyboard(){
        return this.keyboard;
    }

    /**
     * Moves focus, calling {@link Widget#setFocused(boolean)} on the old and new widget.
     *
     * @param keyboard whether the keyboard moved it, which shows focus outlines
     */
    public void setFocus(Widget widget, boolean keyboard){
        Widget old = this.focus;
        this.focus = widget;
        this.keyboard = widget != null && keyboard;
        if(old == widget)
            return;
        if(old != null)
            old.setFocused(false);
        if(widget != null)
            widget.setFocused(true);
    }

    /**
     * Marks the focused widget as focused again, after the layer was detached and attached (detaching clears the
     * widgets' own flags but not the choice made here). {@link #validate()} drops a widget that is no longer there.
     */
    public void restore(){
        if(this.focus != null)
            this.focus.setFocused(true);
    }

    /**
     * The focusable visible widgets of the layer in the order Tab goes through them.
     */
    public List<Widget> getFocusOrder(){
        List<Widget> order = new ArrayList<>();
        collectFocusable(this.layer, order);
        if(this.layer instanceof FocusOrder ordered)
            ordered.arrangeFocus(order);
        return order;
    }

    /**
     * Handles Tab, Shift+Tab and the arrow keys.
     *
     * @return whether the key moved focus
     */
    public boolean handleNavigation(KeyInput input){
        if(input.hasControl() || input.hasAlt())
            return false;
        if(input.is(Keys.TAB))
            return this.moveInOrder(input.hasShift());
        if(input.hasShift())
            return false;
        if(input.is(Keys.UP) || input.is(Keys.DOWN) || input.is(Keys.LEFT) || input.is(Keys.RIGHT))
            return this.moveWithArrow(input.key());
        return false;
    }

    private boolean moveInOrder(boolean backwards){
        List<Widget> order = this.getFocusOrder();
        if(order.isEmpty())
            return false;
        int index = this.focus == null ? -1 : indexOf(order, this.focus);
        int next;
        if(backwards)
            next = index <= 0 ? order.size() - 1 : index - 1;
        else
            next = index < 0 ? 0 : (index + 1) % order.size();
        Widget old = this.focus;
        this.setFocus(order.get(next), true);
        return old != this.focus;
    }

    private boolean moveWithArrow(int key){
        if(this.focus == null)
            return false;
        List<Widget> path = this.getFocusPath();
        boolean vertical = key == Keys.UP || key == Keys.DOWN;
        for(int i = path.size() - 2; i >= 0; i--){
            Widget container = path.get(i);
            ArrowNavigation navigation = container.getArrowNavigation();
            Widget target = null;
            if(navigation == ArrowNavigation.GRID)
                target = this.findInGrid(container, key);
            else if(navigation == ArrowNavigation.VERTICAL && vertical || navigation == ArrowNavigation.HORIZONTAL && !vertical)
                target = this.findInLine(container, path.get(i + 1), key);
            if(target != null){
                this.setFocus(target, true);
                return true;
            }
        }
        return false;
    }

    private Widget findInLine(Widget container, Widget currentItem, int key){
        List<Widget> items = new ArrayList<>();
        for(Widget child : focusChildren(container)){
            if(child.isVisible() && hasFocusable(child))
                items.add(child);
        }
        int index = indexOf(items, currentItem);
        if(index < 0)
            return null;
        int next = index + (key == Keys.UP || key == Keys.LEFT ? -1 : 1);
        if(next < 0 || next >= items.size())
            return null;
        List<Widget> candidates = new ArrayList<>();
        collectFocusable(items.get(next), candidates);
        boolean vertical = key == Keys.UP || key == Keys.DOWN;
        Rect current = this.focus.getBounds();
        double currentCenter = vertical ? center(current.x(), current.width()) : center(current.y(), current.height());
        Widget best = null;
        double bestDistance = Double.MAX_VALUE;
        for(Widget candidate : candidates){
            Rect bounds = candidate.getBounds();
            double distance = Math.abs(
                (vertical ? center(bounds.x(), bounds.width()) : center(bounds.y(), bounds.height())) - currentCenter
            );
            if(distance < bestDistance){
                best = candidate;
                bestDistance = distance;
            }
        }
        return best;
    }

    private Widget findInGrid(Widget container, int key){
        List<Widget> candidates = new ArrayList<>();
        collectFocusable(container, candidates);
        Rect current = this.focus.getBounds();
        double currentX = center(current.x(), current.width()), currentY = center(current.y(), current.height());
        Widget best = null;
        double bestScore = Double.MAX_VALUE;
        for(Widget candidate : candidates){
            if(candidate == this.focus)
                continue;
            Rect bounds = candidate.getBounds();
            double x = center(bounds.x(), bounds.width()), y = center(bounds.y(), bounds.height());
            double primary, cross;
            if(key == Keys.DOWN){
                if(y < current.bottom())
                    continue;
                primary = y - currentY;
                cross = Math.abs(x - currentX);
            }else if(key == Keys.UP){
                if(y > current.y())
                    continue;
                primary = currentY - y;
                cross = Math.abs(x - currentX);
            }else if(key == Keys.RIGHT){
                if(x < current.right())
                    continue;
                primary = x - currentX;
                cross = Math.abs(y - currentY);
            }else{
                if(x > current.x())
                    continue;
                primary = currentX - x;
                cross = Math.abs(y - currentY);
            }
            double score = primary + CROSS_AXIS_WEIGHT * cross;
            if(score < bestScore){
                best = candidate;
                bestScore = score;
            }
        }
        return best;
    }

    /**
     * The widgets from the layer's root down to the widget, or an empty list when it isn't in this layer.
     */
    List<Widget> getPath(Widget widget){
        List<Widget> path = new ArrayList<>();
        if(!findPath(this.layer, widget, path))
            path.clear();
        return path;
    }

    /**
     * The chain from the layer down to the focused widget, for passing unused keys to the parents.
     */
    public List<Widget> getFocusPath(){
        return getPath(this.layer, this.focus);
    }

    /**
     * The chain from one widget down to another inside it, both included; empty when it isn't inside.
     *
     * @param target the widget to find, or null
     */
    public static List<Widget> getPath(Widget from, Widget target){
        List<Widget> path = new ArrayList<>();
        if(target != null && !findPath(from, target, path))
            path.clear();
        return path;
    }

    /**
     * Clears focus when the focused widget left the tree or became hidden.
     */
    public void validate(){
        if(this.focus == null)
            return;
        List<Widget> path = this.getFocusPath();
        boolean valid = !path.isEmpty() && this.focus.isFocusable();
        for(Widget widget : path){
            if(!widget.isVisible()){
                valid = false;
                break;
            }
        }
        if(!valid)
            this.setFocus(null, false);
    }

    private static double center(int start, int size){
        return start + size / 2.0;
    }

    private static int indexOf(List<Widget> widgets, Widget widget){
        for(int i = 0; i < widgets.size(); i++){
            if(widgets.get(i) == widget)
                return i;
        }
        return -1;
    }

    private static void collectFocusable(Widget widget, List<Widget> result){
        if(!widget.isVisible())
            return;
        if(widget.isFocusable())
            result.add(widget);
        for(Widget child : focusChildren(widget))
            collectFocusable(child, result);
    }

    private static List<? extends Widget> focusChildren(Widget widget){
        return widget instanceof FocusOrder ordered ? ordered.getFocusChildren() : widget.getChildren();
    }

    private static boolean hasFocusable(Widget widget){
        List<Widget> found = new ArrayList<>();
        collectFocusable(widget, found);
        return !found.isEmpty();
    }

    private static boolean findPath(Widget current, Widget target, List<Widget> path){
        path.add(current);
        if(current == target)
            return true;
        for(Widget child : current.getChildren()){
            if(findPath(child, target, path))
                return true;
        }
        path.remove(path.size() - 1);
        return false;
    }
}
