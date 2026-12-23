package com.supermartijn642.papyrus.core.screen.page;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.AnimationClock;
import com.supermartijn642.papyrus.api.screen.AnimationMode;
import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.Narration;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.api.screen.ScreenContext;
import com.supermartijn642.papyrus.api.screen.TextMetrics;
import com.supermartijn642.papyrus.api.screen.WidgetBase;
import com.supermartijn642.papyrus.core.screen.widget.Icons;
import com.supermartijn642.papyrus.core.screen.widget.Shapes;
import com.supermartijn642.papyrus.core.screen.widget.Theme;

/**
 * "Saved", dropping in from the top of the window for a moment after a save that keeps the screen open.
 */
final class Toast extends WidgetBase {

    static final int HEIGHT = 20;
    private static final int WIDTH = 74;
    private static final int ICON = 9;
    private static final int TEXT_X = 27;
    private static final int DROP = 28;
    private static final int IN_MILLIS = 260;
    private static final int STAY_MILLIS = 1500;
    private static final int OUT_MILLIS = 220;

    private final Message message = PageDialogs.text("saved", "Saved");
    private long shownAt;

    Toast(){
        this.setVisible(false);
    }

    void show(){
        ScreenContext context = this.getContext();
        if(context == null)
            return;
        this.shownAt = context.getClock().getMillis();
        this.setVisible(true);
        context.narrate(this);
    }

    /**
     * Goes on where another page's toast was when this page takes its place.
     */
    void continueFrom(Toast other){
        this.shownAt = other.shownAt;
        this.setVisible(other.isVisible());
    }

    /**
     * Hides the toast once its time is over; called every frame before drawing.
     */
    void animate(AnimationClock clock){
        if(this.isVisible() && clock.getMillis() - this.shownAt >= STAY_MILLIS + OUT_MILLIS)
            this.setVisible(false);
    }

    int toastWidth(TextMetrics text){
        return Math.max(WIDTH, TEXT_X + text.width(this.message) + 10);
    }

    @Override
    public int getPreferredWidth(){
        ScreenContext context = this.getContext();
        return context == null ? WIDTH : this.toastWidth(context.getText());
    }

    @Override
    public int getPreferredHeight(int width){
        return HEIGHT;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY){
        AnimationClock clock = context.getClock();
        long age = clock.getMillis() - this.shownAt;
        // 0 above the window, 1 in place; drops in with a small overshoot
        float leaving = Math.max(0, Math.min(1, (age - STAY_MILLIS) / (float)OUT_MILLIS));
        float position = 1, alpha = 1 - leaving;
        if(clock.getMode() == AnimationMode.ON){
            float arriving = Math.max(0, Math.min(1, age / (float)IN_MILLIS)) - 1;
            position = 1 + 2.70158f * arriving * arriving * arriving + 1.70158f * arriving * arriving - leaving * leaving;
        }else if(clock.getMode() == AnimationMode.OFF)
            alpha = age < STAY_MILLIS ? 1 : 0;
        Rect bounds = this.getBounds();
        context.pushAlpha(alpha);
        context.pushTransform();
        context.translate(0, Math.round((position - 1) * DROP));
        Shapes.shadow(context, bounds, 5, 4, 0.12f);
        Shapes.round(context, bounds, 5, Theme.ACCENT);
        Icons.draw(context, Theme.ICON_CHECK, bounds.x() + 10, bounds.y() + (bounds.height() - ICON) / 2, ICON, Theme.TEXT_ON_ACCENT);
        context.text(context.getText().translate(this.message), bounds.x() + TEXT_X, bounds.y() + 7, Theme.TEXT_ON_ACCENT, false);
        context.popTransform();
        context.popAlpha();
    }

    @Override
    public void narrate(Narration narration){
        narration.title(this.message);
    }
}
