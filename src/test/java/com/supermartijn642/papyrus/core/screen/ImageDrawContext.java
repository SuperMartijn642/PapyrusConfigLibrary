package com.supermartijn642.papyrus.core.screen;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.AnimationClock;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.core.screen.widget.Icons;
import com.supermartijn642.papyrus.core.screen.widget.Tooltips;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Draws a screen into an image with the game's font, to look at the screens without starting the game. Items are drawn
 * as their flat texture, and sprites other than Papyrus's icons as plain boxes.
 */
public class ImageDrawContext extends FakeDrawContext {

    private static final Map<ResourceLocation,BufferedImage> ITEM_TEXTURES = new ConcurrentHashMap<>();

    private final BufferedImage image;
    private final Graphics2D graphics;
    private final ImageTextMetrics text;
    private final Deque<Shape> clipStack = new ArrayDeque<>();
    private final Deque<AffineTransform> transformStack = new ArrayDeque<>();
    private final Deque<Float> alphaStack = new ArrayDeque<>();
    private float alpha = 1;
    private List<Message> tooltip = List.of();
    private Tooltips.Place tooltipPlace;

    public ImageDrawContext(ImageTextMetrics text, AnimationClock clock, int width, int height, int scale){
        super(text, clock, width, height);
        this.text = text;
        this.image = new BufferedImage(width * scale, height * scale, BufferedImage.TYPE_INT_RGB);
        this.graphics = this.image.createGraphics();
        // Roughly the blurred world behind the screen
        this.graphics.setPaint(new GradientPaint(0, 0, new Color(0x5B7A9A), 0, height * scale, new Color(0x3F5A35)));
        this.graphics.fillRect(0, 0, width * scale, height * scale);
        this.graphics.setClip(0, 0, width * scale, height * scale);
        this.graphics.scale(scale, scale);
    }

    /**
     * Draws the frame's tooltip and returns the finished image.
     */
    public BufferedImage finish(){
        if(!this.tooltip.isEmpty())
            Tooltips.draw(this, this.tooltip, this.tooltipPlace);
        this.assertClosed();
        this.graphics.dispose();
        return this.image;
    }

    private Color colour(int colour){
        return new Color(colour >> 16 & 255, colour >> 8 & 255, colour & 255, Math.round((colour >>> 24) * this.alpha));
    }

    @Override
    public void fill(int x, int y, int width, int height, int colour){
        if(width <= 0 || height <= 0)
            return;
        this.graphics.setColor(this.colour(colour));
        this.graphics.fill(new Rectangle2D.Float(x, y, width, height));
    }

    @Override
    public void fillGradient(int x, int y, int width, int height, int topColour, int bottomColour){
        if(width <= 0 || height <= 0)
            return;
        this.graphics.setPaint(new GradientPaint(0, y, this.colour(topColour), 0, y + height, this.colour(bottomColour)));
        this.graphics.fill(new Rectangle2D.Float(x, y, width, height));
    }

    @Override
    public void outline(int x, int y, int width, int height, int colour){
        this.fill(x, y, width, 1, colour);
        this.fill(x, y + height - 1, width, 1, colour);
        this.fill(x, y + 1, 1, height - 2, colour);
        this.fill(x + width - 1, y + 1, 1, height - 2, colour);
    }

    @Override
    public void line(float x1, float y1, float x2, float y2, float thickness, int colour){
        float dx = x2 - x1, dy = y2 - y1;
        AffineTransform transform = this.graphics.getTransform();
        this.graphics.translate(x1, y1);
        this.graphics.rotate(Math.atan2(dy, dx));
        this.graphics.setColor(this.colour(colour));
        this.graphics.fill(new Rectangle2D.Double(0, -thickness / 2, Math.sqrt(dx * dx + dy * dy), thickness));
        this.graphics.setTransform(transform);
    }

    @Override
    public void text(String text, int x, int y, int colour, boolean shadow){
        super.text(text, x, y, colour, shadow);
        if(shadow)
            this.glyphs(text, x + 1, y + 1, (colour & 0xFF000000) | (colour >> 2 & 0x3F3F3F));
        this.glyphs(text, x, y, colour);
    }

    private void glyphs(String text, int x, int y, int colour){
        for(int i = 0; i < text.length(); i++){
            char character = text.charAt(i);
            for(int row = 0; row < 8; row++){
                for(int column = 0; column < 8; column++){
                    if(this.text.isSet(character, column, row))
                        this.fill(x + column, y + row, 1, 1, colour);
                }
            }
            x += this.text.width(character);
        }
    }

    @Override
    public void text(Message message, int x, int y, int colour, boolean shadow){
        this.text(this.text.translate(message), x, y, colour, shadow);
    }

    @Override
    public void centeredText(Message message, int centerX, int y, int colour, boolean shadow){
        this.text(message, centerX - this.text.width(message) / 2, y, colour, shadow);
    }

    @Override
    public int wrappedText(Message message, int x, int y, int width, int colour){
        List<String> lines = this.text.wrap(this.text.translate(message), width);
        for(int i = 0; i < lines.size(); i++)
            this.text(lines.get(i), x, y + i * this.text.lineHeight(), colour, false);
        return lines.size() * this.text.lineHeight();
    }

    @Override
    public void item(ItemStack stack, int x, int y){
        BufferedImage texture = ITEM_TEXTURES.computeIfAbsent(BuiltInRegistries.ITEM.getKey(stack.getItem()), ImageDrawContext::loadItem);
        // Items ignore the alpha of what's around them, as in the game
        float alpha = this.alpha;
        this.alpha = 1;
        for(int row = 0; row < 16; row++){
            for(int column = 0; column < 16; column++)
                this.fill(x + column, y + row, 1, 1, texture.getRGB(column, row));
        }
        this.alpha = alpha;
    }

    /**
     * The item's flat texture or else one side of its block, or a plain box without either.
     */
    private static BufferedImage loadItem(ResourceLocation item){
        for(String path : new String[]{"item/%s", "block/%s", "block/%s_front", "block/%s_top", "block/%s_side"}){
            String file = "assets/" + item.getNamespace() + "/textures/" + path.formatted(item.getPath()) + ".png";
            try(InputStream stream = ImageTextMetrics.open(file)){
                BufferedImage image = ImageIO.read(stream);
                if(image.getWidth() == 16 && image.getHeight() >= 16)
                    return image;
            }catch(IOException ignored){
                // Try the next one
            }
        }
        BufferedImage box = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for(int row = 1; row < 15; row++){
            for(int column = 1; column < 15; column++)
                box.setRGB(column, row, 0xFFB08050);
        }
        return box;
    }

    @Override
    public void sprite(ResourceLocation sprite, int x, int y, int width, int height){
        this.sprite(sprite, x, y, width, height, 0xFFFFFFFF);
    }

    @Override
    public void sprite(ResourceLocation sprite, int x, int y, int width, int height, int colour){
        if(!Icons.drawBitmap(this::fill, sprite, x, y, Math.min(width, height), colour))
            this.fill(x, y, width, height, 0xFFFF00FF);
    }

    @Override
    public void texture(ResourceLocation texture, int x, int y, int width, int height, float u, float v, int partWidth, int partHeight,
                        int textureWidth, int textureHeight){
        this.fill(x, y, width, height, 0xFFFF00FF);
    }

    /**
     * Clips are kept in pixels of the image, as the transform can change between opening and closing one.
     */
    @Override
    public void pushClip(Rect area){
        super.pushClip(area);
        AffineTransform transform = this.graphics.getTransform();
        this.graphics.setTransform(new AffineTransform());
        this.clipStack.push(this.graphics.getClip());
        this.graphics.setTransform(transform);
        this.graphics.clip(new Rectangle2D.Float(area.x(), area.y(), Math.max(0, area.width()), Math.max(0, area.height())));
    }

    @Override
    public void popClip(){
        super.popClip();
        AffineTransform transform = this.graphics.getTransform();
        this.graphics.setTransform(new AffineTransform());
        this.graphics.setClip(this.clipStack.pop());
        this.graphics.setTransform(transform);
    }

    @Override
    public void pushTransform(){
        super.pushTransform();
        this.transformStack.push(this.graphics.getTransform());
    }

    @Override
    public void translate(float x, float y){
        this.graphics.translate(x, y);
    }

    @Override
    public void scale(float x, float y){
        this.graphics.scale(x, y);
    }

    @Override
    public void rotate(float radians){
        this.graphics.rotate(radians);
    }

    @Override
    public void popTransform(){
        super.popTransform();
        this.graphics.setTransform(this.transformStack.pop());
    }

    @Override
    public void pushAlpha(float alpha){
        super.pushAlpha(alpha);
        this.alphaStack.push(this.alpha);
        this.alpha *= Math.max(0, Math.min(1, alpha));
    }

    @Override
    public void popAlpha(){
        super.popAlpha();
        this.alpha = this.alphaStack.pop();
    }

    @Override
    public void tooltip(List<Message> lines, int x, int y){
        this.tooltip = List.copyOf(lines);
        this.tooltipPlace = Tooltips.Place.atMouse(x, y);
    }

    @Override
    public void tooltip(List<Message> lines, Rect area){
        this.tooltip = List.copyOf(lines);
        this.tooltipPlace = Tooltips.Place.around(area);
    }
}
