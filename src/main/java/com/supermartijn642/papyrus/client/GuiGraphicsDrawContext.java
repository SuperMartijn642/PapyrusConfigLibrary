package com.supermartijn642.papyrus.client;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.AnimationClock;
import com.supermartijn642.papyrus.api.screen.AnimationMode;
import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.api.screen.TextMetrics;
import com.supermartijn642.papyrus.core.Messages;
import com.supermartijn642.papyrus.core.screen.widget.Icons;
import com.supermartijn642.papyrus.core.screen.widget.Tooltips;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.data.AtlasIds;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/**
 * Draws through the game's {@link GuiGraphics}: the 1.21.6+ GUI with its 2D pose stack, render pipelines and
 * deferred tooltips. Alpha is applied by multiplying colours; clips nest through the graphics' scissor stack.
 * <p>
 * The game draws items without a colour and at one size, so larger and faded items are drawn into textures of their
 * own by {@link ItemPictureRenderer}.
 */
public final class GuiGraphicsDrawContext implements DrawContext {

    private static final int ITEM_SIZE = 16;

    private final GuiGraphics graphics;
    private final FontTextMetrics text;
    private final AnimationClock clock;
    private final Deque<Float> alphaStack = new ArrayDeque<>();
    private float alpha = 1;
    private List<Message> tooltip = List.of();
    private Tooltips.Place tooltipPlace;
    /**
     * How many items this frame drew into textures of their own.
     */
    private int itemPictures;

    public GuiGraphicsDrawContext(GuiGraphics graphics, FontTextMetrics text, AnimationClock clock){
        this.graphics = graphics;
        this.text = text;
        this.clock = clock;
    }

    @Override
    public TextMetrics getText(){
        return this.text;
    }

    @Override
    public AnimationClock getClock(){
        return this.clock;
    }

    @Override
    public int getScreenWidth(){
        return this.graphics.guiWidth();
    }

    @Override
    public int getScreenHeight(){
        return this.graphics.guiHeight();
    }

    /**
     * The colour with its opacity multiplied by the current alpha.
     */
    private int withAlpha(int colour){
        if(this.alpha >= 1)
            return colour;
        int newAlpha = Math.round((colour >>> 24) * this.alpha);
        return (newAlpha << 24) | (colour & 0xFFFFFF);
    }

    @Override
    public void fill(int x, int y, int width, int height, int colour){
        if(width <= 0 || height <= 0)
            return;
        this.graphics.fill(x, y, x + width, y + height, this.withAlpha(colour));
    }

    @Override
    public void fillGradient(int x, int y, int width, int height, int topColour, int bottomColour){
        if(width <= 0 || height <= 0)
            return;
        this.graphics.fillGradient(x, y, x + width, y + height, this.withAlpha(topColour), this.withAlpha(bottomColour));
    }

    @Override
    public void outline(int x, int y, int width, int height, int colour){
        if(width <= 0 || height <= 0)
            return;
        // The game's own outline is drawn on top of the whole screen, so its four sides are filled here
        int withAlpha = this.withAlpha(colour);
        this.graphics.fill(x, y, x + width, y + 1, withAlpha);
        this.graphics.fill(x, y + height - 1, x + width, y + height, withAlpha);
        this.graphics.fill(x, y + 1, x + 1, y + height - 1, withAlpha);
        this.graphics.fill(x + width - 1, y + 1, x + width, y + height - 1, withAlpha);
    }

    /**
     * Draws a rectangle one unit high and as long as the line, turned and moved into place by the pose, so the line
     * can have any angle. The edges are not smoothed.
     */
    @Override
    public void line(float x1, float y1, float x2, float y2, float thickness, int colour){
        float dx = x2 - x1, dy = y2 - y1;
        float length = (float)Math.sqrt(dx * dx + dy * dy);
        if(length <= 0 || thickness <= 0)
            return;
        this.graphics.pose().pushMatrix();
        this.graphics.pose().translate(x1, y1);
        this.graphics.pose().rotate((float)Math.atan2(dy, dx));
        this.graphics.pose().translate(0, -thickness / 2);
        this.graphics.pose().scale(length, thickness);
        this.graphics.fill(0, 0, 1, 1, this.withAlpha(colour));
        this.graphics.pose().popMatrix();
    }

    @Override
    public void text(String text, int x, int y, int colour, boolean shadow){
        this.graphics.drawString(this.text.getFont(), text, x, y, this.withAlpha(colour), shadow);
    }

    @Override
    public void text(Message message, int x, int y, int colour, boolean shadow){
        this.graphics.drawString(this.text.getFont(), Messages.toComponent(message), x, y, this.withAlpha(colour), shadow);
    }

    @Override
    public void centeredText(Message message, int centerX, int y, int colour, boolean shadow){
        Component component = Messages.toComponent(message);
        int x = centerX - this.text.getFont().width(component) / 2;
        this.graphics.drawString(this.text.getFont(), component, x, y, this.withAlpha(colour), shadow);
    }

    @Override
    public int wrappedText(Message message, int x, int y, int width, int colour){
        List<FormattedCharSequence> lines = this.text.getFont().split(Messages.toComponent(message), Math.max(1, width));
        int lineHeight = this.text.lineHeight();
        int top = y;
        for(FormattedCharSequence line : lines){
            this.graphics.drawString(this.text.getFont(), line, x, top, this.withAlpha(colour), false);
            top += lineHeight;
        }
        return top - y;
    }

    @Override
    public void item(ItemStack stack, int x, int y){
        this.item(stack, x, y, ITEM_SIZE);
    }

    @Override
    public void item(ItemStack stack, int x, int y, int size){
        if(stack.isEmpty() || size <= 0 || this.alpha <= 0)
            return;
        // The game's own item pictures are exact at their own size and cheaper; small animations of a button are too
        boolean own = size == ITEM_SIZE && this.alpha >= 1 && Math.abs(this.graphics.pose().m00() - 1) <= 0.1f;
        if(!own && ItemPictureRenderer.draw(this.graphics, stack, x, y, size, this.alpha, this.itemPictures)){
            this.itemPictures++;
            return;
        }
        this.graphics.pose().pushMatrix();
        this.graphics.pose().translate(x, y);
        this.graphics.pose().scale(size / (float)ITEM_SIZE, size / (float)ITEM_SIZE);
        this.graphics.renderItem(stack, 0, 0);
        this.graphics.pose().popMatrix();
    }

    @Override
    public void itemDecorations(ItemStack stack, int x, int y){
        if(this.alpha >= 1){
            this.graphics.renderItemDecorations(this.text.getFont(), stack, x, y);
            return;
        }
        // The game draws these without a colour
        if(stack.isEmpty())
            return;
        if(stack.isBarVisible()){
            this.fill(x + 2, y + 13, 13, 2, 0xFF000000);
            this.fill(x + 2, y + 13, stack.getBarWidth(), 1, 0xFF000000 | stack.getBarColor());
        }
        if(stack.getCount() != 1){
            String count = String.valueOf(stack.getCount());
            this.text(count, x + 17 - this.text.getFont().width(count), y + 9, 0xFFFFFFFF, true);
        }
    }

    @Override
    public void blockTexture(ResourceLocation sprite, int x, int y, int width, int height, int colour){
        if(width <= 0 || height <= 0)
            return;
        TextureAtlasSprite texture = Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS).getSprite(sprite);
        SpriteContents contents = texture.contents();
        if(!contents.isAnimated() || this.clock.getMode() == AnimationMode.ON){
            this.graphics.blitSprite(RenderPipelines.GUI_TEXTURED, texture, x, y, width, height, this.withAlpha(colour));
            return;
        }
        // The atlas moves along with the game, so a still picture comes from the first frame of the texture's file
        ResourceLocation file = contents.name().withPath(path -> "textures/" + path + ".png");
        this.texture(
            file, x, y, width, height, 0, 0, contents.width(), contents.height(),
            contents.getOriginalImage().getWidth(), contents.getOriginalImage().getHeight(), colour
        );
    }

    @Override
    public boolean entity(EntityType<?> type, Rect area, float turn){
        return PreviewEntities.draw(this.graphics, type, area, turn, this.clock.getMillis());
    }

    @Override
    public void sprite(ResourceLocation sprite, int x, int y, int width, int height){
        this.sprite(sprite, x, y, width, height, 0xFFFFFFFF);
    }

    @Override
    public void sprite(ResourceLocation sprite, int x, int y, int width, int height, int colour){
        // The icons of Papyrus have no textures, they are drawn from their bitmaps
        if(Icons.drawBitmap(this::fill, sprite, x, y, Math.min(width, height), colour))
            return;
        this.graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, x, y, width, height, this.withAlpha(colour));
    }

    @Override
    public void texture(ResourceLocation texture, int x, int y, int width, int height, float u, float v, int partWidth, int partHeight,
                        int textureWidth, int textureHeight){
        this.texture(texture, x, y, width, height, u, v, partWidth, partHeight, textureWidth, textureHeight, 0xFFFFFFFF);
    }

    @Override
    public void texture(ResourceLocation texture, int x, int y, int width, int height, float u, float v, int partWidth, int partHeight,
                        int textureWidth, int textureHeight, int colour){
        this.graphics.blit(
            RenderPipelines.GUI_TEXTURED, texture, x, y, u, v, width, height, partWidth, partHeight, textureWidth, textureHeight,
            this.withAlpha(colour)
        );
    }

    @Override
    public void pushClip(Rect area){
        this.graphics.enableScissor(area.x(), area.y(), area.right(), area.bottom());
    }

    @Override
    public void popClip(){
        this.graphics.disableScissor();
    }

    @Override
    public void pushTransform(){
        this.graphics.pose().pushMatrix();
    }

    @Override
    public void translate(float x, float y){
        this.graphics.pose().translate(x, y);
    }

    @Override
    public void scale(float x, float y){
        this.graphics.pose().scale(x, y);
    }

    @Override
    public void rotate(float radians){
        this.graphics.pose().rotate(radians);
    }

    @Override
    public void popTransform(){
        this.graphics.pose().popMatrix();
    }

    @Override
    public void pushAlpha(float alpha){
        this.alphaStack.push(this.alpha);
        this.alpha *= Math.max(0, Math.min(1, alpha));
    }

    @Override
    public void popAlpha(){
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

    /**
     * Draws the frame's last tooltip on top of everything drawn before. The screen calls this at the end of its frame.
     */
    public void drawTooltip(){
        if(this.tooltip.isEmpty())
            return;
        this.graphics.nextStratum();
        Tooltips.draw(this, this.tooltip, this.tooltipPlace);
        this.tooltip = List.of();
    }

    @Override
    public <T> T unwrap(Class<T> type){
        return type.isInstance(this.graphics) ? type.cast(this.graphics) : null;
    }
}
