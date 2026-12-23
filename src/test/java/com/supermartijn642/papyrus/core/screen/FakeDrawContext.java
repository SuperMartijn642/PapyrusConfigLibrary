package com.supermartijn642.papyrus.core.screen;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.AnimationClock;
import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.api.screen.TextMetrics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Draws nothing: records the texts, and checks that clips, transforms and alphas are closed as often as they're opened.
 */
public class FakeDrawContext implements DrawContext {

    public final List<String> texts = new ArrayList<>();
    private final TextMetrics text;
    private final AnimationClock clock;
    private final int width, height;
    private int clips, transforms, alphas;

    public FakeDrawContext(TextMetrics text, AnimationClock clock, int width, int height){
        this.text = text;
        this.clock = clock;
        this.width = width;
        this.height = height;
    }

    /**
     * Fails when a clip, transform or alpha is still open.
     */
    public void assertClosed(){
        assertEquals(0, this.clips, "open clips");
        assertEquals(0, this.transforms, "open transforms");
        assertEquals(0, this.alphas, "open alphas");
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
        return this.width;
    }

    @Override
    public int getScreenHeight(){
        return this.height;
    }

    @Override
    public void fill(int x, int y, int width, int height, int colour){
    }

    @Override
    public void fillGradient(int x, int y, int width, int height, int topColour, int bottomColour){
    }

    @Override
    public void outline(int x, int y, int width, int height, int colour){
    }

    @Override
    public void line(float x1, float y1, float x2, float y2, float thickness, int colour){
    }

    @Override
    public void text(String text, int x, int y, int colour, boolean shadow){
        this.texts.add(text);
    }

    @Override
    public void text(Message message, int x, int y, int colour, boolean shadow){
        this.texts.add(this.text.translate(message));
    }

    @Override
    public void centeredText(Message message, int centerX, int y, int colour, boolean shadow){
        this.texts.add(this.text.translate(message));
    }

    @Override
    public int wrappedText(Message message, int x, int y, int width, int colour){
        this.texts.add(this.text.translate(message));
        return this.text.lineHeight();
    }

    @Override
    public void item(ItemStack stack, int x, int y){
    }

    @Override
    public void itemDecorations(ItemStack stack, int x, int y){
    }

    @Override
    public boolean entity(EntityType<?> type, Rect area, float turn){
        return false;
    }

    @Override
    public void sprite(ResourceLocation sprite, int x, int y, int width, int height){
    }

    @Override
    public void sprite(ResourceLocation sprite, int x, int y, int width, int height, int colour){
    }

    @Override
    public void texture(ResourceLocation texture, int x, int y, int width, int height, float u, float v, int partWidth, int partHeight,
                        int textureWidth, int textureHeight){
    }

    @Override
    public void pushClip(Rect area){
        this.clips++;
    }

    @Override
    public void popClip(){
        this.clips--;
        assertTrue(this.clips >= 0, "a clip closed too often");
    }

    @Override
    public void pushTransform(){
        this.transforms++;
    }

    @Override
    public void translate(float x, float y){
    }

    @Override
    public void scale(float x, float y){
    }

    @Override
    public void rotate(float radians){
    }

    @Override
    public void popTransform(){
        this.transforms--;
        assertTrue(this.transforms >= 0, "a transform closed too often");
    }

    @Override
    public void pushAlpha(float alpha){
        this.alphas++;
    }

    @Override
    public void popAlpha(){
        this.alphas--;
        assertTrue(this.alphas >= 0, "an alpha closed too often");
    }

    @Override
    public void tooltip(List<Message> lines, int x, int y){
    }

    @Override
    public void tooltip(List<Message> lines, Rect area){
    }

    @Override
    public <T> T unwrap(Class<T> type){
        return null;
    }
}
