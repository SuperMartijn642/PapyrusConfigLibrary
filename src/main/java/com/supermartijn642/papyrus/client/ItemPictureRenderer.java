package com.supermartijn642.papyrus.client;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeStorage;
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

import java.util.List;
import java.util.Objects;

/**
 * Draws an item at the size it shows on screen, into a texture of its own. The game draws GUI items 16 GUI pixels large
 * and stretches that picture for anything larger, and it can't fade them.
 */
public final class ItemPictureRenderer extends PictureInPictureRenderer<ItemPictureRenderer.State> {

    private Object drawn;
    private GpuTextureView picture;

    public ItemPictureRenderer(MultiBufferSource.BufferSource bufferSource){
        super(bufferSource);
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
        // The clip stack's class is private on Forge, but a text collector carries the clip on top of it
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
    protected void renderToTexture(State state, PoseStack poseStack){
        poseStack.scale(1, -1, -1);
        poseStack.translate(state.offsetX() / state.scale(), -state.offsetY() / state.scale(), 0);
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.gameRenderer.getLighting().setupFor(state.item().usesBlockLight() ? Lighting.Entry.ITEMS_3D : Lighting.Entry.ITEMS_FLAT);
        FeatureRenderDispatcher features = minecraft.gameRenderer.getFeatureRenderDispatcher();
        SubmitNodeStorage nodes = features.getSubmitNodeStorage();
        state.item().submit(poseStack, nodes, 15728880, OverlayTexture.NO_OVERLAY, 0);
        features.renderAllFeatures();
        // The base class keeps its texture to itself; this is the one being drawn into
        this.picture = RenderSystem.outputColorTextureOverride;
        this.drawn = state.content();
    }

    @Override
    protected boolean textureIsReadyToBlit(State state){
        return !state.item().isAnimated() && state.content().equals(this.drawn);
    }

    @Override
    protected void blitTexture(State state, GuiRenderState renderState){
        renderState.addBlitToCurrentLayer(new BlitRenderState(
            RenderPipelines.GUI_TEXTURED_PREMULTIPLIED_ALPHA,
            TextureSetup.singleTexture(this.picture, RenderSystem.getSamplerCache().getRepeat(FilterMode.NEAREST)),
            state.pose(), state.x0(), state.y0(), state.x1(), state.y1(), 0, 1, 1, 0, state.fade(), state.scissorArea(), null
        ));
    }

    @Override
    protected float getTranslateY(int height, int guiScale){
        return height / 2f;
    }

    @Override
    protected String getTextureLabel(){
        return "papyrus_item";
    }

    /**
     * One item of one frame. Its place in the frame and its picture make it equal to itself in the next frame, so the
     * game hands it the same texture and it's only drawn again when the picture changes.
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
