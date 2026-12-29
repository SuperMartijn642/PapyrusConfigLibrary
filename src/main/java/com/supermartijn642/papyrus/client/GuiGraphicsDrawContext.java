package com.supermartijn642.papyrus.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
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
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * Draws through the game's {@link GuiGraphics}: the immediate GUI of 1.21 and 1.21.1 with its 3D pose stack and render
 * types, and tooltips deferred to the end of the frame. Alpha is applied by multiplying colours; clips nest through the
 * graphics' scissor stack.
 * <p>
 * Everything flat is drawn without a depth test, so it comes out in the order it's drawn. Items and entities need the
 * depth test, and are raised above the ones drawn before them at the same place.
 * <p>
 * Items are drawn straight to the screen, so scaling the pose draws them sharp at any size. The game draws them without
 * a colour, so faded ones are drawn by {@link FadedItems}.
 */
public final class GuiGraphicsDrawContext implements DrawContext {

    private static final int ITEM_SIZE = 16;
    private static final int FULL_BRIGHT = 15728880;
    /**
     * How far behind and in front of the screen an item and its decorations reach, as the game draws them.
     */
    private static final float ITEM_BACK = 134, ITEM_FRONT = 166, DECORATIONS_BACK = 200, DECORATIONS_FRONT = 201;

    private final GuiGraphics graphics;
    private final FontTextMetrics text;
    private final AnimationClock clock;
    private final Deque<Float> alphaStack = new ArrayDeque<>();
    private final List<Solid> solids = new ArrayList<>();
    private float alpha = 1;
    private List<Message> tooltip = List.of();
    private Tooltips.Place tooltipPlace;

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
        this.graphics.fill(RenderType.guiOverlay(), x, y, x + width, y + height, this.withAlpha(colour));
    }

    @Override
    public void fillGradient(int x, int y, int width, int height, int topColour, int bottomColour){
        if(width <= 0 || height <= 0)
            return;
        this.graphics.fillGradient(RenderType.guiOverlay(), x, y, x + width, y + height, this.withAlpha(topColour), this.withAlpha(bottomColour), 0);
    }

    @Override
    public void outline(int x, int y, int width, int height, int colour){
        if(width <= 0 || height <= 0)
            return;
        // The game's own outline is depth tested, so its four sides are filled here
        this.fill(x, y, width, 1, colour);
        this.fill(x, y + height - 1, width, 1, colour);
        this.fill(x, y + 1, 1, height - 2, colour);
        this.fill(x + width - 1, y + 1, 1, height - 2, colour);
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
        this.pushTransform();
        this.translate(x1, y1);
        this.rotate((float)Math.atan2(dy, dx));
        this.translate(0, -thickness / 2);
        this.scale(length, thickness);
        this.fill(0, 0, 1, 1, colour);
        this.popTransform();
    }

    @Override
    public void text(String text, int x, int y, int colour, boolean shadow){
        this.drawLine(Language.getInstance().getVisualOrder(FormattedText.of(text)), x, y, colour, shadow);
    }

    @Override
    public void text(Message message, int x, int y, int colour, boolean shadow){
        this.drawLine(Messages.toComponent(message).getVisualOrderText(), x, y, colour, shadow);
    }

    @Override
    public void centeredText(Message message, int centerX, int y, int colour, boolean shadow){
        FormattedCharSequence line = Messages.toComponent(message).getVisualOrderText();
        this.drawLine(line, centerX - this.text.getFont().width(line) / 2, y, colour, shadow);
    }

    @Override
    public int wrappedText(Message message, int x, int y, int width, int colour){
        List<FormattedCharSequence> lines = this.text.getFont().split(Messages.toComponent(message), Math.max(1, width));
        int lineHeight = this.text.lineHeight();
        int top = y;
        for(FormattedCharSequence line : lines){
            this.drawLine(line, x, top, colour, false);
            top += lineHeight;
        }
        return top - y;
    }

    private void drawLine(FormattedCharSequence line, int x, int y, int colour, boolean shadow){
        int drawn = this.withAlpha(colour);
        // The font draws colours which have hardly any opacity fully opaque
        if((drawn & 0xFC000000) == 0)
            return;
        this.text.getFont().drawInBatch(
            line, x, y, drawn, shadow, this.graphics.pose().last().pose(), this.graphics.bufferSource(), Font.DisplayMode.SEE_THROUGH, 0,
            FULL_BRIGHT
        );
        this.graphics.flush();
    }

    @Override
    public void item(ItemStack stack, int x, int y){
        this.item(stack, x, y, ITEM_SIZE);
    }

    @Override
    public void item(ItemStack stack, int x, int y, int size){
        if(stack.isEmpty() || size <= 0 || this.alpha <= 0)
            return;
        float scale = size / (float)ITEM_SIZE;
        // An item gets as deep as it gets large, its back stays where the game's own items have theirs
        this.drawRaised(x, y, size, ITEM_BACK, ITEM_BACK + (ITEM_FRONT - ITEM_BACK) * scale, () -> {
            PoseStack pose = this.graphics.pose();
            pose.pushPose();
            pose.translate(x, y, ITEM_BACK * (1 - scale));
            pose.scale(scale, scale, scale);
            if(this.alpha >= 1)
                this.graphics.renderItem(stack, 0, 0);
            else{
                // Models may reach past their square, so the part to fade is twice as wide and high
                Matrix4f matrix = pose.last().pose();
                Vector3f from = matrix.transformPosition(-ITEM_SIZE / 2f, -ITEM_SIZE / 2f, 0, new Vector3f());
                Vector3f to = matrix.transformPosition(ITEM_SIZE * 1.5f, ITEM_SIZE * 1.5f, 0, new Vector3f());
                FadedItems.draw(
                    this.graphics, Math.min(from.x, to.x), Math.min(from.y, to.y), Math.max(from.x, to.x), Math.max(from.y, to.y),
                    this.alpha, () -> this.graphics.renderItem(stack, 0, 0)
                );
            }
            pose.popPose();
        });
    }

    @Override
    public void itemDecorations(ItemStack stack, int x, int y){
        if(this.alpha >= 1){
            if(!stack.isEmpty())
                this.drawRaised(
                    x, y, ITEM_SIZE, DECORATIONS_BACK, DECORATIONS_FRONT,
                    () -> this.graphics.renderItemDecorations(this.text.getFont(), stack, x, y)
                );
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
        TextureAtlasSprite texture = Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(sprite);
        SpriteContents contents = texture.contents();
        if(contents.getUniqueFrames().count() <= 1 || this.clock.getMode() == AnimationMode.ON){
            this.drawTextured(colour, () -> this.graphics.blit(x, y, 0, width, height, texture));
            return;
        }
        // The atlas moves along with the game, so a still picture comes from the first frame of the texture's file
        ResourceLocation file = contents.name().withPath(path -> "textures/" + path + ".png");
        // Loaded textures don't tell their size, so the graphics card is asked for it
        Minecraft.getInstance().getTextureManager().getTexture(file).bind();
        int wholeWidth = GlStateManager._getTexLevelParameter(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH);
        int wholeHeight = GlStateManager._getTexLevelParameter(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);
        this.texture(file, x, y, width, height, 0, 0, contents.width(), contents.height(), wholeWidth, wholeHeight, colour);
    }

    /**
     * Draws something with depth into the square at the position, {@link #raise raised} as far as needed.
     */
    private void drawRaised(int x, int y, int size, float back, float front, Runnable drawing){
        Matrix4f matrix = this.graphics.pose().last().pose();
        Vector3f from = matrix.transformPosition(x, y, 0, new Vector3f());
        Vector3f to = matrix.transformPosition(x + size, y + size, 0, new Vector3f());
        float raise = this.raise(
            Math.min(from.x, to.x), Math.min(from.y, to.y), Math.max(from.x, to.x), Math.max(from.y, to.y), back, front
        );
        this.graphics.pose().pushPose();
        this.graphics.pose().translate(0, 0, raise);
        drawing.run();
        this.graphics.pose().popPose();
    }

    /**
     * How far something with depth has to be moved towards the viewer to come out on top of what was drawn with depth
     * in the same part of the screen before. It's counted as drawn there.
     *
     * @param back  how far towards the viewer the thing begins when not moved
     * @param front how far towards the viewer it ends when not moved
     */
    float raise(float left, float top, float right, float bottom, float back, float front){
        float raise = 0;
        for(Solid other : this.solids){
            if(left < other.right() && right > other.left() && top < other.bottom() && bottom > other.top())
                raise = Math.max(raise, other.front() - back);
        }
        this.solids.add(new Solid(left, top, right, bottom, front + raise));
        return raise;
    }

    @Override
    public boolean entity(EntityType<?> type, Rect area, float turn){
        return PreviewEntities.draw(this, this.graphics, type, area, turn, this.clock.getMillis());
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
        this.drawTextured(colour, () -> this.graphics.blitSprite(sprite, x, y, width, height));
    }

    @Override
    public void texture(ResourceLocation texture, int x, int y, int width, int height, float u, float v, int partWidth, int partHeight,
                        int textureWidth, int textureHeight){
        this.texture(texture, x, y, width, height, u, v, partWidth, partHeight, textureWidth, textureHeight, 0xFFFFFFFF);
    }

    @Override
    public void texture(ResourceLocation texture, int x, int y, int width, int height, float u, float v, int partWidth, int partHeight,
                        int textureWidth, int textureHeight, int colour){
        this.drawTextured(
            colour,
            () -> this.graphics.blit(texture, x, y, width, height, u, v, partWidth, partHeight, textureWidth, textureHeight)
        );
    }

    /**
     * Draws textures with a colour, blended and without a depth test. The game draws them right away here, with whatever
     * is set at that moment.
     */
    private void drawTextured(int colour, Runnable drawing){
        int drawn = this.withAlpha(colour);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        this.graphics.setColor((drawn >> 16 & 0xFF) / 255F, (drawn >> 8 & 0xFF) / 255F, (drawn & 0xFF) / 255F, (drawn >>> 24) / 255F);
        drawing.run();
        this.graphics.setColor(1, 1, 1, 1);
        RenderSystem.enableDepthTest();
        RenderSystem.disableBlend();
    }

    @Override
    public void pushClip(Rect area){
        Matrix4f matrix = this.graphics.pose().last().pose();
        Vector3f from = matrix.transformPosition(area.x(), area.y(), 0, new Vector3f());
        Vector3f to = matrix.transformPosition(area.right(), area.bottom(), 0, new Vector3f());
        int left = Mth.floor(from.x), top = Mth.floor(from.y);
        this.graphics.enableScissor(left, top, left + Mth.floor(to.x - from.x), top + Mth.floor(to.y - from.y));
    }

    @Override
    public void popClip(){
        this.graphics.disableScissor();
    }

    @Override
    public void pushTransform(){
        this.graphics.pose().pushPose();
    }

    @Override
    public void translate(float x, float y){
        this.graphics.pose().translate(x, y, 0);
    }

    @Override
    public void scale(float x, float y){
        this.graphics.pose().scale(x, y, 1);
    }

    @Override
    public void rotate(float radians){
        this.graphics.pose().mulPose(Axis.ZP.rotation(radians));
    }

    @Override
    public void popTransform(){
        this.graphics.pose().popPose();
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
        Tooltips.draw(this, this.tooltip, this.tooltipPlace);
        this.tooltip = List.of();
    }

    @Override
    public <T> T unwrap(Class<T> type){
        return type.isInstance(this.graphics) ? type.cast(this.graphics) : null;
    }

    /**
     * A part of the screen where something with depth was drawn, and how far towards the viewer it reaches.
     */
    private record Solid(float left, float top, float right, float bottom, float front){
    }
}
