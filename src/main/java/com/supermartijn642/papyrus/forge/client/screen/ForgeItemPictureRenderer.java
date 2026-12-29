package com.supermartijn642.papyrus.forge.client.screen;

import com.mojang.blaze3d.vertex.PoseStack;
import com.supermartijn642.papyrus.client.ItemPictureRenderer;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.state.gui.GuiRenderState;

import java.util.ArrayList;
import java.util.List;

/**
 * The game keeps one picture renderer for each kind of state on Forge, which would draw every item of a frame into the
 * same texture. This gives each item of a frame an {@link ItemPictureRenderer} of its own.
 */
final class ForgeItemPictureRenderer extends PictureInPictureRenderer<ItemPictureRenderer.State> {

    /**
     * By the state's ordinal; kept until the game closes its renderers.
     */
    private final List<ItemPictureRenderer> renderers = new ArrayList<>();

    ForgeItemPictureRenderer(MultiBufferSource.BufferSource bufferSource){
        super(bufferSource);
    }

    @Override
    public Class<ItemPictureRenderer.State> getRenderStateClass(){
        return ItemPictureRenderer.State.class;
    }

    @Override
    public void prepare(ItemPictureRenderer.State state, GuiRenderState renderState, int guiScale){
        while(this.renderers.size() <= state.ordinal())
            this.renderers.add(new ItemPictureRenderer(this.bufferSource));
        this.renderers.get(state.ordinal()).prepare(state, renderState, guiScale);
    }

    @Override
    protected void renderToTexture(ItemPictureRenderer.State state, PoseStack poseStack){
        // Never called, prepare hands the state on
    }

    @Override
    protected String getTextureLabel(){
        return "papyrus_item";
    }

    @Override
    public void close(){
        this.renderers.forEach(ItemPictureRenderer::close);
        this.renderers.clear();
        super.close();
    }
}
