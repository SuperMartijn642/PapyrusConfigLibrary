package com.supermartijn642.papyrus.core.screen.widget;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.AnimationMode;
import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.api.screen.ScreenContext;
import com.supermartijn642.papyrus.api.screen.WidgetBase;

/**
 * Helpers the widgets share: button faces, wells, focus outlines, text sizes that work before a widget is attached.
 */
final class Controls {

    /**
     * The width of one character when no text metrics are available yet.
     */
    private static final int ESTIMATED_CHAR_WIDTH = 6;
    private static final int ESTIMATED_LINE_HEIGHT = 9;

    private Controls(){
    }

    static boolean isKeyboardFocus(WidgetBase widget){
        ScreenContext context = widget.getContext();
        return widget.isFocused() && context != null && context.isKeyboardFocus();
    }

    /**
     * Draws the one pixel focus outline inside the bounds, when the widget has keyboard focus.
     */
    static void focusOutline(DrawContext context, WidgetBase widget, Rect bounds){
        if(isKeyboardFocus(widget))
            Shapes.ring(context, bounds, Theme.RADIUS, Theme.FOCUS_OUTLINE);
    }

    static void requestFocus(WidgetBase widget){
        ScreenContext context = widget.getContext();
        if(context != null && widget.isFocusable())
            context.setFocus(widget);
    }

    static void playClick(WidgetBase widget){
        ScreenContext context = widget.getContext();
        if(context != null)
            context.playClickSound();
    }

    static int textWidth(WidgetBase widget, Message message){
        ScreenContext context = widget.getContext();
        return context == null ? message.getText().length() * ESTIMATED_CHAR_WIDTH : context.getText().width(message);
    }

    static int textWidth(WidgetBase widget, String text){
        ScreenContext context = widget.getContext();
        return context == null ? text.length() * ESTIMATED_CHAR_WIDTH : context.getText().width(text);
    }

    static int lineHeight(WidgetBase widget){
        ScreenContext context = widget.getContext();
        return context == null ? ESTIMATED_LINE_HEIGHT : context.getText().lineHeight();
    }

    static String translate(WidgetBase widget, Message message){
        ScreenContext context = widget.getContext();
        return context == null ? message.getText() : context.getText().translate(message);
    }

    static long millis(WidgetBase widget){
        ScreenContext context = widget.getContext();
        return context == null ? 0 : context.getClock().getMillis();
    }

    static AnimationMode animationMode(WidgetBase widget){
        ScreenContext context = widget.getContext();
        return context == null ? AnimationMode.OFF : context.getClock().getMode();
    }

    /**
     * The y position that centers a line of text in the height. Text is one pixel shorter than its line height.
     */
    static int centerTextY(DrawContext context, int y, int height){
        return y + (height - (context.getText().lineHeight() - 1)) / 2;
    }

    /**
     * Draws a rounded button face.
     * @param primary whether this is the main action, which gets the accent colour
     * @param hover   how far the hover effect is in, 0 to 1
     */
    static void buttonFace(DrawContext context, Rect bounds, boolean enabled, boolean primary, float hover){
        int colour = primary ? Shapes.mix(Theme.ACCENT, 0xFFFFFFFF, hover * 0.2f) : Shapes.mix(Theme.TRACK_OFF, Theme.TEXT_MUTED, hover * 0.35f);
        Shapes.round(context, bounds, Theme.RADIUS, enabled ? colour : Shapes.withAlpha(Theme.TRACK_OFF, 0.45f));
    }

    /**
     * Draws the recessed background of a text field, stepper or segmented choice.
     */
    static void well(DrawContext context, Rect bounds){
        Shapes.round(context, bounds, Theme.RADIUS, Theme.WELL);
    }

    /**
     * Draws the text centered in the area, shortened with an ellipsis when it doesn't fit.
     */
    static void centeredLabel(DrawContext context, Message message, Rect area, int colour, boolean shadow){
        String text = context.getText().translate(message);
        String shortened = context.getText().shorten(text, Math.max(0, area.width()));
        int x = area.x() + (area.width() - context.getText().width(shortened)) / 2;
        context.text(shortened, x, centerTextY(context, area.y(), area.height()), colour, shadow);
    }

    static int lerpColour(int from, int to, float t){
        t = Math.max(0, Math.min(1, t));
        int a = lerp(from >>> 24, to >>> 24, t);
        int r = lerp((from >> 16) & 0xFF, (to >> 16) & 0xFF, t);
        int g = lerp((from >> 8) & 0xFF, (to >> 8) & 0xFF, t);
        int b = lerp(from & 0xFF, to & 0xFF, t);
        return a << 24 | r << 16 | g << 8 | b;
    }

    private static int lerp(int from, int to, float t){
        return Math.round(from + (to - from) * t);
    }
}
