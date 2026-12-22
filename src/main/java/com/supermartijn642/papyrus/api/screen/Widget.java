package com.supermartijn642.papyrus.api.screen;

import com.supermartijn642.papyrus.api.Message;

import java.util.List;

/**
 * An element of a Papyrus screen. Widgets form a tree: containers lay out their children, the screen routes mouse
 * input to the widget under the mouse and key input to the focused widget, passing unused keys to its parents.
 * <p>
 * Most widgets extend {@link WidgetBase} or {@link ContainerWidget} rather than implementing this directly.
 */
public interface Widget {

    /**
     * Called when the widget becomes part of a screen. Containers attach their children.
     */
    void attach(ScreenContext context);

    void detach();

    /**
     * The width the widget would like.
     */
    int getPreferredWidth();

    /**
     * The narrowest width the widget still works at; labels shorten and wrap below their preferred width.
     */
    int getMinimumWidth();

    /**
     * The height the widget needs at the given width.
     */
    int getPreferredHeight(int width);

    /**
     * Gives the widget its place. Containers lay out their children here.
     */
    void setBounds(Rect bounds);

    Rect getBounds();

    boolean isVisible();

    /**
     * Draws the widget. Partial ticks and time come from {@link DrawContext#getClock()}.
     */
    void render(DrawContext context, int mouseX, int mouseY);

    /**
     * Called once per client tick while the screen is open.
     */
    default void tick(){
    }

    /**
     * @return whether the widget used the click
     */
    default boolean mouseClicked(MouseInput input, boolean doubleClick){
        return false;
    }

    default boolean mouseReleased(MouseInput input){
        return false;
    }

    /**
     * Sent to the widget that used the click, while the button is held.
     */
    default boolean mouseDragged(MouseInput input, double dragX, double dragY){
        return false;
    }

    default boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY){
        return false;
    }

    /**
     * Sent to the focused widget, then to its parents until one uses it.
     */
    default boolean keyPressed(KeyInput input){
        return false;
    }

    default boolean charTyped(CharInput input){
        return false;
    }

    /**
     * Whether this widget currently reads typed characters. Newer Minecraft versions only allow input methods while a
     * focused widget returns true here.
     */
    default boolean takesText(){
        return false;
    }

    default boolean isFocusable(){
        return false;
    }

    default void setFocused(boolean focused){
    }

    default boolean isFocused(){
        return false;
    }

    /**
     * How arrow keys move focus between this container's children.
     */
    default ArrowNavigation getArrowNavigation(){
        return ArrowNavigation.NONE;
    }

    default List<? extends Widget> getChildren(){
        return List.of();
    }

    /**
     * Maps a vertical position in this widget's space to the space its children's bounds are in. Widgets that shift
     * their children when drawing, such as scrolling panels, return the position moved by that shift, so the screen
     * finds the child that is drawn under the mouse.
     */
    default double toChildY(double y){
        return y;
    }

    /**
     * Shown when the mouse rests on the widget and when it has keyboard focus. Empty for none.
     */
    default List<Message> getTooltip(){
        return List.of();
    }

    /**
     * Tells the narrator about the widget while it's focused or hovered.
     */
    default void narrate(Narration narration){
    }
}
