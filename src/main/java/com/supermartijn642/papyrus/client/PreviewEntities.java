package com.supermartijn642.papyrus.client;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.core.PapyrusCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Draws the entity models of previews. The entities are made once per world and never added to it; a type which can't
 * be made or drawn is skipped from then on.
 */
final class PreviewEntities {

    private static final int MILLIS_PER_TICK = 50;
    /**
     * How far the camera looks down on the model, in radians.
     */
    private static final float TILT = (float)Math.toRadians(-12);
    /**
     * How far towards the viewer the middle of a model is, as the game places the one of the inventory.
     */
    private static final float DISTANCE = 50;
    private static final int FULL_BRIGHT = 15728880;

    private static final Map<EntityType<?>,Entity> ENTITIES = new HashMap<>();
    private static final Set<EntityType<?>> BROKEN = new HashSet<>();
    private static ClientLevel level;

    private PreviewEntities(){
    }

    /**
     * @return false when nothing was drawn
     */
    static boolean draw(GuiGraphicsDrawContext context, GuiGraphics graphics, EntityType<?> type, Rect area, float turn, long millis){
        ClientLevel current = Minecraft.getInstance().level;
        if(level != current){
            ENTITIES.clear();
            BROKEN.clear();
            level = current;
        }
        if(current == null || BROKEN.contains(type) || area.width() <= 0 || area.height() <= 0)
            return false;
        try{
            Entity entity = ENTITIES.get(type);
            if(entity == null){
                entity = type.create(current);
                if(entity == null){
                    BROKEN.add(type);
                    return false;
                }
                ENTITIES.put(type, entity);
            }
            draw(context, graphics, entity, area, turn, millis);
            return true;
        }catch(Exception | LinkageError e){
            BROKEN.add(type);
            ENTITIES.remove(type);
            PapyrusCore.LOGGER.error("Failed to draw a preview of entity '" + EntityType.getKey(type) + "'!", e);
            return false;
        }
    }

    private static void draw(GuiGraphicsDrawContext context, GuiGraphics graphics, Entity entity, Rect area, float turn, long millis){
        entity.tickCount = (int)(millis / MILLIS_PER_TICK);
        float partialTick = millis % MILLIS_PER_TICK / (float)MILLIS_PER_TICK;

        Quaternionf tilt = new Quaternionf().rotateX(TILT);
        Quaternionf rotation = new Quaternionf().rotateZ((float)Math.PI).mul(tilt);
        float entityScale = 1;
        if(entity instanceof LivingEntity living){
            living.yBodyRot = living.yBodyRotO = 180 + turn;
            living.yHeadRot = living.yHeadRotO = 180 + turn;
            living.setYRot(180 + turn);
            living.setXRot(0);
            living.yRotO = 180 + turn;
            living.xRotO = 0;
            entityScale = living.getScale();
        }else
            rotation.rotateY((float)Math.toRadians(turn));

        // The area and the model are placed in screen coordinates, so the pose's place and zoom are applied by hand
        Matrix4f matrix = graphics.pose().last().pose();
        float zoom = matrix.m00(), moveX = matrix.m30(), moveY = matrix.m31();
        float left = moveX + area.x() * zoom;
        float top = moveY + area.y() * zoom;
        float width = area.width() * zoom;
        float height = area.height() * zoom;
        int x0 = Math.round(left), y0 = Math.round(top), x1 = Math.round(left + width), y1 = Math.round(top + height);
        if(x1 <= x0 || y1 <= y0)
            return;
        float boxWidth = Math.max(0.25F, entity.getBbWidth() / entityScale);
        float boxHeight = Math.max(0.25F, entity.getBbHeight() / entityScale);
        float scale = Math.min(width / (boxWidth * 1.6F), height / (boxHeight * 1.25F));
        float depth = scale * Math.max(boxWidth, boxHeight);
        float raise = context.raise(x0, y0, x1, y1, DISTANCE - depth, DISTANCE + depth);

        EntityRenderDispatcher dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
        boolean hitboxes = dispatcher.shouldRenderHitBoxes();
        PoseStack pose = graphics.pose();
        graphics.enableScissor(x0, y0, x1, y1);
        pose.pushPose();
        try{
            // The model is turned around its middle, in the middle of the area, and drawn at its own size
            pose.translate(((x0 + x1) / 2F - moveX) / zoom, ((y0 + y1) / 2F - moveY) / zoom, DISTANCE + raise);
            pose.scale(scale / zoom, scale / zoom, -scale);
            pose.translate(0, entity.getBbHeight() / entityScale / 2, 0);
            pose.mulPose(rotation);
            pose.scale(1 / entityScale, 1 / entityScale, 1 / entityScale);
            graphics.flush();
            Lighting.setupForEntityInInventory();
            dispatcher.overrideCameraOrientation(tilt.conjugate(new Quaternionf()).rotateY((float)Math.PI));
            // Previews have no shadow, and no hitboxes, which the game would draw when they're turned on
            dispatcher.setRenderShadow(false);
            dispatcher.setRenderHitBoxes(false);
            RenderSystem.runAsFancy(
                () -> dispatcher.render(entity, 0, 0, 0, 0, partialTick, pose, graphics.bufferSource(), FULL_BRIGHT)
            );
            graphics.flush();
        }finally{
            dispatcher.setRenderShadow(true);
            dispatcher.setRenderHitBoxes(hitboxes);
            pose.popPose();
            Lighting.setupFor3DItems();
            graphics.disableScissor();
        }
    }
}
