package com.supermartijn642.papyrus.api.screen;

/**
 * The screen a widget is part of. Widgets get it when they are attached ({@link Widget#attach(ScreenContext)}).
 */
public interface ScreenContext {

    AnimationClock getClock();

    TextMetrics getText();

    /**
     * The whole screen's size.
     */
    Rect getScreenBounds();

    String getClipboard();

    void setClipboard(String text);

    /**
     * Opens a layer over the screen, such as a picker, a dialog or an overlay. The layer gets the whole screen's
     * bounds and all input until it closes; Escape closes the top layer when its focused widget doesn't use it.
     */
    void openLayer(Widget layer);

    void closeLayer(Widget layer);

    /**
     * Moves keyboard focus to the widget, or clears it with null.
     */
    void setFocus(Widget widget);

    Widget getFocus();

    /**
     * Whether focus was last moved with the keyboard, so focus outlines and keyboard tooltips should show.
     */
    boolean isKeyboardFocus();

    void playClickSound();

    /**
     * Asks the narrator to read the widget now, after a change it should announce.
     */
    void narrate(Widget widget);
}
