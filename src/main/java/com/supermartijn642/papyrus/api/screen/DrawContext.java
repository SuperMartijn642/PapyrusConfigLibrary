package com.supermartijn642.papyrus.api.screen;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.core.ItemIcons;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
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
     * An item icon at any size, as sharp as at its own size. Use this rather than {@link #scale} around
     * {@link #item(ItemStack, int, int)}, which stretches the small picture. Follows {@link #pushAlpha} too.
     */
    default void item(ItemStack stack, int x, int y, int size){
        this.pushTransform();
        this.translate(x, y);
        this.scale(size / 16f, size / 16f);
        this.item(stack, 0, 0);
        this.popTransform();
    }

    /**
     * An item icon as large as fits in the area, in its middle, like {@link #item(ItemStack, int, int, int)}.
     */
    default void item(ItemStack stack, Rect area){
        int size = Math.min(area.width(), area.height());
        this.item(stack, area.x() + (area.width() - size) / 2, area.y() + (area.height() - size) / 2, size);
    }

    /**
     * The icon of the item at any size, also on the title screen without a world, where a mod can't make a stack of it
     * itself on every Minecraft version. For a block, give the block's item.
     */
    default void item(Item item, int x, int y, int size){
        this.item(ItemIcons.of(item), x, y, size);
    }

    /**
     * Like {@link #item(Item, int, int, int)} for the item with this id. Draws nothing when there is no such item, so
     * the icon of another mod's item can be asked for without depending on that mod.
     */
    default void item(ResourceLocation item, int x, int y, int size){
        this.item(ItemIcons.of(item), x, y, size);
    }

    /**
     * The stack count and durability bar over an item icon.
     */
    void itemDecorations(ItemStack stack, int x, int y);

    /**
     * A texture of a block, stretched to the rectangle, such as {@code minecraft:block/lava_still} or
     * {@code minecraft:block/nether_portal}. Animated textures move like in the world; with animations reduced or off
     * they stand still on their first frame.
     *
     * @param texture the texture's name in the block atlas
     */
    default void blockTexture(ResourceLocation texture, int x, int y, int width, int height){
        this.blockTexture(texture, x, y, width, height, 0xFFFFFFFF);
    }

    /**
     * Like {@link #blockTexture(ResourceLocation, int, int, int, int)}, multiplied by a colour: for tinted textures such as
     * water, or to fade or darken it.
     */
    default void blockTexture(ResourceLocation texture, int x, int y, int width, int height, int colour){
    }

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
     * Like {@link #texture(ResourceLocation, int, int, int, int, float, float, int, int, int, int)}, multiplied by a colour:
     * white leaves the texture as it is, a lower alpha fades it.
     */
    default void texture(ResourceLocation texture, int x, int y, int width, int height, float u, float v, int partWidth, int partHeight,
                         int textureWidth, int textureHeight, int colour){
        this.texture(texture, x, y, width, height, u, v, partWidth, partHeight, textureWidth, textureHeight);
    }

    /**
     * Limits drawing to the rectangle, within the current clip, until {@link #popClip()}.
     */
    void pushClip(Rect area);

    /**
     * Like {@link #pushClip(Rect)}, without making a rectangle first.
     */
    default void pushClip(int x, int y, int width, int height){
        this.pushClip(new Rect(x, y, width, height));
    }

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
