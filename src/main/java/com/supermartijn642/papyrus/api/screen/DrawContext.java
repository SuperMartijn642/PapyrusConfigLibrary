package com.supermartijn642.papyrus.api.screen;

import com.supermartijn642.papyrus.api.Message;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Draws a frame of a Papyrus screen, the same on every Minecraft version. Positions and sizes are GUI pixels; colours
 * are ARGB. Code drawing through this interface survives ports; {@link #unwrap(Class)} gives the game's own drawing
 * object for anything else, which then must be ported by hand.
 */
public interface DrawContext {

    TextMetrics getText();

    AnimationClock getClock();

    /**
     * The width of the whole screen.
     */
    int getScreenWidth();

    int getScreenHeight();

    void fill(int x, int y, int width, int height, int colour);

    void fillGradient(int x, int y, int width, int height, int topColour, int bottomColour);

    /**
     * A one pixel border inside the rectangle.
     */
    void outline(int x, int y, int width, int height, int colour);

    /**
     * A straight line at any angle.
     */
    void line(float x1, float y1, float x2, float y2, float thickness, int colour);

    void text(String text, int x, int y, int colour, boolean shadow);

    void text(Message message, int x, int y, int colour, boolean shadow);

    void centeredText(Message message, int centerX, int y, int colour, boolean shadow);

    /**
     * Text wrapped to the width.
     *
     * @return the height the text took
     */
    int wrappedText(Message message, int x, int y, int width, int colour);

    /**
     * An item icon, 16 by 16 pixels.
     */
    void item(ItemStack stack, int x, int y);

    /**
     * The stack count and durability bar over an item icon.
     */
    void itemDecorations(ItemStack stack, int x, int y);

    /**
     * A model of the entity, scaled to fit the area. Follows moves and scaling, but not rotation and alpha.
     *
     * @param turn how far the entity is turned, in degrees; at 0 it faces the player
     * @return false when nothing was drawn: without a world, or when the entity can't be made or drawn
     */
    boolean entity(EntityType<?> type, Rect area, float turn);

    /**
     * A sprite from the GUI atlas ({@code textures/gui/sprites}), stretched, tiled or nine-sliced as its metadata says.
     */
    void sprite(ResourceLocation sprite, int x, int y, int width, int height);

    void sprite(ResourceLocation sprite, int x, int y, int width, int height, int colour);

    /**
     * A part of a texture.
     *
     * @param u             the left of the part in the texture, in texture pixels
     * @param v             the top of the part in the texture, in texture pixels
     * @param partWidth     the part's width in texture pixels
     * @param partHeight    the part's height in texture pixels
     * @param textureWidth  the texture's width in pixels
     * @param textureHeight the texture's height in pixels
     */
    void texture(ResourceLocation texture, int x, int y, int width, int height, float u, float v, int partWidth, int partHeight, int textureWidth, int textureHeight);

    /**
     * Limits drawing to the rectangle, within the current clip, until {@link #popClip()}.
     */
    void pushClip(Rect area);

    void popClip();

    /**
     * Saves the transform, until {@link #popTransform()}.
     */
    void pushTransform();

    void translate(float x, float y);

    void scale(float x, float y);

    void rotate(float radians);

    void popTransform();

    /**
     * Multiplies the opacity of everything drawn until {@link #popAlpha()}, for fades.
     */
    void pushAlpha(float alpha);

    void popAlpha();

    /**
     * A tooltip at the mouse position, drawn above everything after the frame.
     */
    void tooltip(List<Message> lines, int x, int y);

    /**
     * A tooltip below the area, or above it when there is no room, drawn above everything after the frame.
     */
    void tooltip(List<Message> lines, Rect area);

    /**
     * The game's own drawing object, such as {@code GuiGraphics}, or null when it isn't of that type.
     */
    <T> T unwrap(Class<T> type);
}
