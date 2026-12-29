package com.supermartijn642.papyrus.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.TextureUtil;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.supermartijn642.papyrus.api.Papyrus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/**
 * Draws items with an opacity. The game draws items without a colour, and most of the render types they use don't
 * blend, so an item is drawn as it always is, over a part of the screen of which a copy is kept, and the copy is then
 * drawn back over it with the opacity that's left. That fades every item alike, with its foil and its own renderer.
 */
final class FadedItems {

    private static final ResourceLocation BEHIND = ResourceLocation.fromNamespaceAndPath(Papyrus.MODID, "behind_faded_item");

    /**
     * The copy of what's behind the item being drawn. It only grows.
     */
    private static Copy behind;

    /**
     * Draws with the opacity whatever stays within the part of the screen, which is given in units of the screen.
     */
    static void draw(GuiGraphics graphics, float left, float top, float right, float bottom, float alpha, Runnable drawing){
        Minecraft minecraft = Minecraft.getInstance();
        Window window = minecraft.getWindow();
        RenderTarget screen = minecraft.getMainRenderTarget();
        float guiScale = (float)window.getGuiScale();
        int x0 = Math.max(0, Mth.floor(left * guiScale)), y0 = Math.max(0, Mth.floor(top * guiScale));
        int x1 = Math.min(screen.width, Mth.ceil(right * guiScale)), y1 = Math.min(screen.height, Mth.ceil(bottom * guiScale));
        if(x1 <= x0 || y1 <= y0)
            return;
        int width = x1 - x0, height = y1 - y0;

        graphics.flush();
        makeOpaque(graphics, guiScale, x0, y0, x1, y1);
        Copy copy = behind(width, height);
        // The screen's rows count from the bottom
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, screen.frameBufferId);
        copy.bind();
        GlStateManager._glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, x0, screen.height - y1, width, height);

        drawing.run();
        graphics.flush();

        float u = width / (float)copy.width, v = height / (float)copy.height;
        float l = x0 / guiScale, t = y0 / guiScale, r = x1 / guiScale, b = y1 / guiScale;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        RenderSystem.setShaderTexture(0, copy.getId());
        // The shader with a colour for every corner leaves out what's nearly clear, so the shader colour is used
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderColor(1, 1, 1, 1 - alpha);
        Matrix4f matrix = new Matrix4f();
        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        buffer.addVertex(matrix, l, t, 0).setUv(0, v);
        buffer.addVertex(matrix, l, b, 0).setUv(0, 0);
        buffer.addVertex(matrix, r, b, 0).setUv(u, 0);
        buffer.addVertex(matrix, r, t, 0).setUv(u, v);
        BufferUploader.drawWithShader(buffer.buildOrThrow());
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.enableDepthTest();
        RenderSystem.disableBlend();
    }

    /**
     * Gives a part of the screen, in pixels, its full opacity. Only then drawing the copy of it back restores it.
     */
    private static void makeOpaque(GuiGraphics graphics, float guiScale, int x0, int y0, int x1, int y1){
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.setIdentity();
        pose.scale(1 / guiScale, 1 / guiScale, 1);
        RenderSystem.colorMask(false, false, false, true);
        graphics.fill(RenderType.guiOverlay(), x0, y0, x1, y1, 0xFF000000);
        graphics.flush();
        RenderSystem.colorMask(true, true, true, true);
        pose.popPose();
    }

    private static Copy behind(int width, int height){
        if(behind == null || behind.width < width || behind.height < height){
            int newWidth = behind == null ? width : Math.max(width, behind.width);
            int newHeight = behind == null ? height : Math.max(height, behind.height);
            behind = new Copy(newWidth, newHeight);
            // Registering it closes the one before
            Minecraft.getInstance().getTextureManager().register(BEHIND, behind);
        }
        return behind;
    }

    private static final class Copy extends AbstractTexture {

        private final int width, height;

        private Copy(int width, int height){
            this.width = width;
            this.height = height;
            TextureUtil.prepareImage(this.getId(), width, height);
            this.setFilter(false, false);
        }

        @Override
        public void load(ResourceManager resources){
            // There's no file, the copy is made while drawing
        }
    }
}
