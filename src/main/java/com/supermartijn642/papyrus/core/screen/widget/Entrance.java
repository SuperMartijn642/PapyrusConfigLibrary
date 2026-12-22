package com.supermartijn642.papyrus.core.screen.widget;

import com.supermartijn642.papyrus.api.screen.AnimationClock;
import com.supermartijn642.papyrus.api.screen.AnimationMode;
import com.supermartijn642.papyrus.api.screen.DrawContext;

/**
 * Lets the parts of a page fade and slide in one after another. Each part keeps one of these. Until it is started, the part
 * is simply there.
 */
public final class Entrance {

    private static final int DURATION_MILLIS = 240;
    private static final int STAGGER_MILLIS = 28;
    /**
     * Parts after this one all come in together, so long lists don't take longer.
     */
    private static final int MAX_STAGGER = 12;
    private static final int DISTANCE = 14;

    private boolean running;
    private long startMillis;

    /**
     * @param index the position of the part on the page, later parts come in later
     */
    public void start(AnimationClock clock, int index){
        this.running = true;
        this.startMillis = clock.getMillis() + (long)Math.max(0, Math.min(MAX_STAGGER, index)) * STAGGER_MILLIS;
    }

    /**
     * Shifts and fades everything drawn until {@link #pop(DrawContext)}.
     */
    public void push(DrawContext context){
        float progress = this.progress(context.getClock());
        context.pushAlpha(progress);
        context.pushTransform();
        if(progress < 1 && context.getClock().getMode() == AnimationMode.ON)
            context.translate((1 - progress) * DISTANCE, 0);
    }

    public void pop(DrawContext context){
        context.popTransform();
        context.popAlpha();
    }

    private float progress(AnimationClock clock){
        if(!this.running)
            return 1;
        float linear = (float)(clock.getMillis() - this.startMillis) / DURATION_MILLIS;
        if(linear >= 1 || clock.getMode() == AnimationMode.OFF){
            this.running = false;
            return 1;
        }
        float left = 1 - Math.max(0, linear);
        return 1 - left * left * left;
    }
}
