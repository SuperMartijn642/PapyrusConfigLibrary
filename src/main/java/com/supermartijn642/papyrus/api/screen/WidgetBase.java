package com.supermartijn642.papyrus.api.screen;

import com.supermartijn642.papyrus.api.Message;

import java.util.List;

/**
 * A widget with the usual state: its screen, bounds, visibility, enabled state, focus and tooltip. Subclasses draw in
 * {@link #render(DrawContext, int, int)} and say how big they want to be.
 */
public abstract class WidgetBase implements Widget {

    private ScreenContext context;
    private Rect bounds = Rect.EMPTY;
    private boolean visible = true, enabled = true, focused;
    private List<Message> tooltip = List.of();

    @Override
    public void attach(ScreenContext context){
        this.context = context;
    }

    @Override
    public void detach(){
        this.context = null;
    }

    /**
     * The screen this widget is attached to, or null before it's attached.
     */
    public ScreenContext getContext(){
        return this.context;
    }

    public boolean isAttached(){
        return this.context != null;
    }

    @Override
    public int getMinimumWidth(){
        return this.getPreferredWidth();
    }

    @Override
    public void setBounds(Rect bounds){
        Rect old = this.bounds;
        this.bounds = bounds;
        if(!old.equals(bounds))
            this.onBoundsChanged(old);
    }

    /**
     * Called after the bounds changed, to place children or recompute wrapped text.
     */
    protected void onBoundsChanged(Rect oldBounds){
    }

    @Override
    public Rect getBounds(){
        return this.bounds;
    }

    @Override
    public boolean isVisible(){
        return this.visible;
    }

    public void setVisible(boolean visible){
        this.visible = visible;
    }

    /**
     * Disabled widgets are drawn greyed out and ignore input.
     */
    public boolean isEnabled(){
        return this.enabled;
    }

    public void setEnabled(boolean enabled){
        this.enabled = enabled;
    }

    @Override
    public boolean isFocused(){
        return this.focused;
    }

    @Override
    public void setFocused(boolean focused){
        this.focused = focused;
    }

    public boolean isHovered(double mouseX, double mouseY){
        return this.visible && this.bounds.contains(mouseX, mouseY);
    }

    @Override
    public List<Message> getTooltip(){
        return this.tooltip;
    }

    public void setTooltip(Message... lines){
        this.tooltip = List.of(lines);
    }

    public void setTooltip(List<Message> lines){
        this.tooltip = List.copyOf(lines);
    }
}
