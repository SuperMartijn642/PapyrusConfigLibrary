package com.supermartijn642.papyrus.fabric.client.screen;

import com.mojang.blaze3d.vertex.PoseStack;
import com.supermartijn642.papyrus.client.ItemPictureRenderer;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.renderer.MultiBufferSource;

import java.util.ArrayList;
import java.util.List;

/**
 * Up to Minecraft 1.21.7 one picture renderer exists for each kind of state, Fabric API adds no more, which would draw
 * every item of a frame into the same texture. This gives each item of a frame an {@link ItemPictureRenderer} of its own.
 */
final class FabricItemPictureRenderer extends PictureInPictureRenderer<ItemPictureRenderer.State> {

    /**
     * By the state's ordinal; kept until this renderer closes.
     */
    private final List<ItemPictureRenderer> renderers = new ArrayList<>();

    FabricItemPictureRenderer(MultiBufferSource.BufferSource bufferSource){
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
