package com.supermartijn642.papyrus.core.screen.widget;

import com.supermartijn642.papyrus.api.screen.AnimatedValue;
import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.WidgetBase;

/**
 * How a control reacts to the mouse: a hover amount that fades in and out, and a press that springs back. A control keeps
 * one of these, calls {@link #update(DrawContext, boolean)} when it renders and {@link #press(WidgetBase)} when it is used.
 */
public final class Interaction {

    private final AnimatedValue hover = new AnimatedValue(0, Theme.HOVER_MILLIS, true);
    private final AnimatedValue press = new AnimatedValue(0, Theme.PRESS_MILLIS, false);
    private float hoverAmount, pressAmount;

    /**
     * @param highlighted whether the control is hovered or has keyboard focus, and can be used
     */
    public void update(DrawContext context, boolean highlighted){
        this.hover.set(highlighted ? 1 : 0, context.getClock());
        this.hoverAmount = this.hover.get(context.getClock());
        this.pressAmount = this.press.get(context.getClock());
    }

    /**
     * Pushes the control in and lets it spring back.
     */
    public void press(WidgetBase widget){
        if(widget.getContext() == null)
            return;
        this.press.jump(1);
        this.press.set(0, widget.getContext().getClock());
    }

    /**
     * 0 when the mouse is elsewhere, 1 when it's on the control.
     */
    public float hover(){
        return this.hoverAmount;
    }

    /**
     * 1 right after a press, 0 once it sprang back.
     */
    public float press(){
        return this.pressAmount;
    }

    /**
     * The size a button is drawn at: slightly larger under the mouse, smaller while pressed.
     */
    public float scale(){
        return 1 + 0.03f * this.hoverAmount - 0.08f * this.pressAmount;
    }
}
