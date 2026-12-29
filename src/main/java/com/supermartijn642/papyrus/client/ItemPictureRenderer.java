package com.supermartijn642.papyrus.client;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.item.TrackingItemStackRenderState;
import net.minecraft.client.renderer.state.gui.BlitRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3x2f;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Draws an item at the size it shows on screen, into a texture of its own. The game draws GUI items 16 GUI pixels large
 * and stretches that picture for anything larger, and it can't fade them.
 */
public final class ItemPictureRenderer extends PictureInPictureRenderer<ItemPictureRenderer.State> {

    /**
     * A renderer has one texture, and the game may keep a single renderer for all items of a frame. So the renderer the
     * game has only hands each item on to one of these, picked by the item's place in the frame.
     */
    private static final Map<Integer, ItemPictureRenderer> PICTURES = new HashMap<>();
    private static int renderers;

    private final boolean picture;
    private Object drawn;

    public ItemPictureRenderer(){
        this(false);
    }

    private ItemPictureRenderer(boolean picture){
        this.picture = picture;
        if(!picture)
            renderers++;
    }

    /**
     * Draws the item with its top left corner at the position, within the graphics' current transform.
     *
     * @param alpha   the opacity of the item
     * @param ordinal a number no other item of this frame has
     * @return false when the transform turns or stretches, which this can't draw
     */
    static boolean draw(GuiGraphicsExtractor graphics, ItemStack stack, int x, int y, int size, float alpha, int ordinal){
        Matrix3x2f pose = graphics.pose();
        float zoom = pose.m00();
        if(pose.m01() != 0 || pose.m10() != 0 || zoom <= 0 || Math.abs(pose.m11() - zoom) > 0.001f)
            return false;
        Minecraft minecraft = Minecraft.getInstance();
        int guiScale = minecraft.getWindow().getGuiScale();
        // In whole screen pixels, so the item is as sharp as the game's own
        float drawnSize = Math.round(size * zoom * guiScale) / (float)guiScale;
        float left = Math.round((pose.m20() + x * zoom) * guiScale) / (float)guiScale;
        float top = Math.round((pose.m21() + y * zoom) * guiScale) / (float)guiScale;
        if(drawnSize <= 0)
            return true;
        int x0 = Mth.floor(left), y0 = Mth.floor(top);
        int x1 = Mth.ceil(left + drawnSize), y1 = Mth.ceil(top + drawnSize);
        TrackingItemStackRenderState item = new TrackingItemStackRenderState();
        minecraft.getItemModelResolver().updateForTopItem(item, stack, ItemDisplayContext.GUI, minecraft.level, minecraft.player, 0);
        // The text renderer's parameters are the public way to the current scissor area
        ScreenRectangle scissor = graphics.textRenderer().defaultParameters().scissor();
        int fade = ARGB.color(Math.round(alpha * 255), Math.round(alpha * 255), Math.round(alpha * 255), Math.round(alpha * 255));
        graphics.getRenderState().addPicturesInPictureState(new State(
            item, x0, y0, x1, y1, drawnSize, left + drawnSize / 2 - (x0 + x1) / 2f, top + drawnSize / 2 - (y0 + y1) / 2f,
            fade, scissor, PictureInPictureRenderState.getBounds(x0, y0, x1, y1, scissor), ordinal
        ));
        return true;
    }

    @Override
    public Class<State> getRenderStateClass(){
        return State.class;
    }

    @Override
    public void prepare(State state, GuiRenderState renderState, FeatureRenderDispatcher features, int guiScale){
        if(this.picture){
            super.prepare(state, renderState, features, guiScale);
            return;
        }
        PICTURES.computeIfAbsent(state.ordinal(), ordinal -> new ItemPictureRenderer(true))
            .prepare(state, renderState, features, guiScale);
    }

    @Override
    protected void renderToTexture(State state, PoseStack poseStack, SubmitNodeCollector nodes){
        poseStack.scale(1, -1, -1);
        poseStack.translate(state.offsetX() / state.scale(), -state.offsetY() / state.scale(), 0);
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.gameRenderer.lighting().setupFor(state.item().usesBlockLight() ? Lighting.Entry.ITEMS_3D : Lighting.Entry.ITEMS_FLAT);
        state.item().submit(poseStack, nodes, 15728880, OverlayTexture.NO_OVERLAY, 0);
        this.drawn = state.content();
    }

    @Override
    protected boolean textureIsReadyToBlit(State state){
        return !state.item().isAnimated() && state.content().equals(this.drawn);
    }

    /**
     * The game's own blit of the texture, with the item's fade as its colour. The base class keeps its texture to itself,
     * so the blit is taken from it and handed on.
     */
    @Override
    protected void blitTexture(State state, GuiRenderState renderState){
        super.blitTexture(state, new GuiRenderState() {
            @Override
            public void addBlitToCurrentLayer(BlitRenderState blit){
                renderState.addBlitToCurrentLayer(new BlitRenderState(
                    blit.pipeline(), blit.textureSetup(), blit.pose(), blit.x0(), blit.y0(), blit.x1(), blit.y1(),
                    blit.u0(), blit.u1(), blit.v0(), blit.v1(), state.fade(), blit.scissorArea(), blit.bounds()
                ));
            }
        });
    }

    @Override
    protected float getTranslateY(int height, int guiScale){
        return height / 2f;
    }

    @Override
    protected String getTextureLabel(){
        return "papyrus_item";
    }

    @Override
    public void close(){
        super.close();
        if(!this.picture && --renderers == 0){
            PICTURES.values().forEach(ItemPictureRenderer::close);
            PICTURES.clear();
        }
    }

    /**
     * One item of one frame. Its place in the frame and its picture make it equal to itself in the next frame, so a game
     * which keeps a renderer for each item hands it the same one.
     */
    public record State(TrackingItemStackRenderState item, int x0, int y0, int x1, int y1, float scale, float offsetX,
                        float offsetY, int fade, ScreenRectangle scissorArea, ScreenRectangle bounds,
                        int ordinal) implements PictureInPictureRenderState {

        /**
         * Everything that changes what's in the texture.
         */
        private Object content(){
            return List.of(this.item.getModelIdentity(), this.scale, this.offsetX, this.offsetY);
        }

        @Override
        public boolean equals(Object other){
            return other instanceof State state && this.ordinal == state.ordinal && Objects.equals(this.content(), state.content());
        }

        @Override
        public int hashCode(){
            return Objects.hash(this.content(), this.ordinal);
        }
    }
}
