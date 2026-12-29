package com.supermartijn642.papyrus.client;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.TextureFormat;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.supermartijn642.papyrus.api.Papyrus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.util.OptionalInt;

/**
 * Draws items with an opacity. The game draws items without a colour, and most of the render types they use don't blend,
 * so an item is drawn as it always is, over a part of the screen of which a copy is kept, and the copy is then drawn
 * back over it with the opacity that's left. That fades every item alike, with its foil and its own renderer.
 */
final class FadedItems {

    private static final ResourceLocation BEHIND = ResourceLocation.fromNamespaceAndPath(Papyrus.MODID, "behind_faded_item");
    /**
     * Makes the screen opaque without changing its colours, which the copy needs to be drawn back as it is.
     */
    private static final RenderPipeline OPAQUE = RenderPipeline.builder(RenderPipelines.GUI_SNIPPET)
        .withLocation(ResourceLocation.fromNamespaceAndPath(Papyrus.MODID, "pipeline/opaque"))
        .withColorWrite(false, true)
        .withoutBlend()
        .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
        .withDepthWrite(false)
        .build();

    private static Copy behind;

    private FadedItems(){
    }

    /**
     * Runs the drawing and gives what it drew the opacity.
     *
     * @param left  the part of the screen the drawing stays within, in GUI pixels, as are the other sides
     * @param alpha the opacity of what's drawn
     */
    static void draw(GuiGraphics graphics, float left, float top, float right, float bottom, float alpha, Runnable drawing){
        Minecraft minecraft = Minecraft.getInstance();
        RenderTarget screen = minecraft.getMainRenderTarget();
        float guiScale = (float)minecraft.getWindow().getGuiScale();
        // The part in whole screen pixels
        int x0 = Math.max(0, Mth.floor(left * guiScale)), x1 = Math.min(screen.width, Mth.ceil(right * guiScale));
        int y0 = Math.max(0, Mth.floor(top * guiScale)), y1 = Math.min(screen.height, Mth.ceil(bottom * guiScale));
        if(x0 >= x1 || y0 >= y1)
            return;
        float l = x0 / guiScale, r = x1 / guiScale, t = y0 / guiScale, b = y1 / guiScale;

        // What was drawn before has to be on the screen to be part of the copy
        graphics.flush();
        makeOpaque(screen, l, t, r, b);
        GpuTexture copy = behind(screen.width, screen.height);
        // Textures count from the bottom. The game mixes up sizes and corners when it copies, which only goes well from the
        // corner where both textures start
        RenderSystem.getDevice().createCommandEncoder()
            .copyTextureToTexture(screen.getColorTexture(), copy, 0, 0, 0, 0, 0, x1, screen.height - y0);

        drawing.run();
        graphics.flush();

        float u0 = x0 / (float)copy.getWidth(0), u1 = x1 / (float)copy.getWidth(0);
        float v0 = (screen.height - y0) / (float)copy.getHeight(0), v1 = (screen.height - y1) / (float)copy.getHeight(0);
        int colour = (Math.round((1 - alpha) * 255) << 24) | 0xFFFFFF;
        graphics.drawSpecial(buffers -> {
            VertexConsumer buffer = buffers.getBuffer(RenderType.guiTexturedOverlay(BEHIND));
            buffer.addVertex(l, t, 0).setUv(u0, v0).setColor(colour);
            buffer.addVertex(l, b, 0).setUv(u0, v1).setColor(colour);
            buffer.addVertex(r, b, 0).setUv(u1, v1).setColor(colour);
            buffer.addVertex(r, t, 0).setUv(u1, v0).setColor(colour);
        });
    }

    private static void makeOpaque(RenderTarget screen, float left, float top, float right, float bottom){
        BufferBuilder builder = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        builder.addVertex(left, top, 0).setColor(-1);
        builder.addVertex(left, bottom, 0).setColor(-1);
        builder.addVertex(right, bottom, 0).setColor(-1);
        builder.addVertex(right, top, 0).setColor(-1);
        try(MeshData mesh = builder.buildOrThrow()){
            GpuBuffer vertices = OPAQUE.getVertexFormat().uploadImmediateVertexBuffer(mesh.vertexBuffer());
            int count = mesh.drawState().indexCount();
            RenderSystem.AutoStorageIndexBuffer sequence = RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS);
            GpuBuffer indices = sequence.getBuffer(count);
            CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
            try(RenderPass pass = encoder.createRenderPass(screen.getColorTexture(), OptionalInt.empty())){
                pass.setPipeline(OPAQUE);
                pass.setVertexBuffer(0, vertices);
                pass.setIndexBuffer(indices, sequence.type());
                pass.drawIndexed(0, count);
            }
        }
    }

    /**
     * The texture for the copy, at least as large as asked for.
     */
    private static GpuTexture behind(int width, int height){
        if(behind == null || behind.getTexture().getWidth(0) < width || behind.getTexture().getHeight(0) < height){
            if(behind != null){
                width = Math.max(width, behind.getTexture().getWidth(0));
                height = Math.max(height, behind.getTexture().getHeight(0));
            }
            behind = new Copy(width, height);
            // This closes the one before
            Minecraft.getInstance().getTextureManager().register(BEHIND, behind);
        }
        return behind.getTexture();
    }

    private static final class Copy extends AbstractTexture {

        private Copy(int width, int height){
            this.texture = RenderSystem.getDevice().createTexture("papyrus_behind_faded_item", TextureFormat.RGBA8, width, height, 1);
            this.texture.setTextureFilter(FilterMode.NEAREST, false);
        }
    }
}
