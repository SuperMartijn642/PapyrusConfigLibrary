package com.supermartijn642.papyrus.client;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.core.PapyrusCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;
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
                entity = type.create(current, EntitySpawnReason.LOAD);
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
        draw(context, graphics, Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(entity), entity, area, turn, partialTick);
    }

    private static <E extends Entity, S extends EntityRenderState> void draw(GuiGraphicsDrawContext context, GuiGraphics graphics,
                                                                            EntityRenderer<? super E,S> renderer, E entity, Rect area,
                                                                            float turn, float partialTick){
        S state = renderer.createRenderState(entity, partialTick);

        Quaternionf tilt = new Quaternionf().rotateX(TILT);
        Quaternionf rotation = new Quaternionf().rotateZ((float)Math.PI).mul(tilt);
        if(state instanceof LivingEntityRenderState living){
            living.bodyRot = 180 + turn;
            living.yRot = 0;
            living.xRot = 0;
            living.boundingBoxWidth /= living.scale;
            living.boundingBoxHeight /= living.scale;
            living.scale = 1;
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
        float boxWidth = Math.max(0.25F, state.boundingBoxWidth);
        float boxHeight = Math.max(0.25F, state.boundingBoxHeight);
        float scale = Math.min(width / (boxWidth * 1.6F), height / (boxHeight * 1.25F));
        float depth = scale * Math.max(boxWidth, boxHeight);
        float raise = context.raise(x0, y0, x1, y1, DISTANCE - depth, DISTANCE + depth);

        EntityRenderDispatcher dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
        PoseStack pose = graphics.pose();
        context.enableScissor(x0, y0, x1, y1);
        pose.pushPose();
        try{
            // The model is turned around its middle, in the middle of the area
            pose.translate(((x0 + x1) / 2F - moveX) / zoom, ((y0 + y1) / 2F - moveY) / zoom, DISTANCE + raise);
            pose.scale(scale / zoom, scale / zoom, -scale);
            pose.translate(0, state.boundingBoxHeight / 2, 0);
            pose.mulPose(rotation);
            graphics.flush();
            Lighting.setupForEntityInInventory();
            dispatcher.overrideCameraOrientation(tilt.conjugate(new Quaternionf()).rotateY((float)Math.PI));
            // Previews have no shadow, and no hitboxes, which the game would draw when they're turned on
            dispatcher.setRenderShadow(false);
            graphics.drawSpecial(buffers -> {
                Vec3 offset = renderer.getRenderOffset(state);
                pose.translate(offset);
                renderer.render(state, pose, buffers, FULL_BRIGHT);
            });
        }finally{
            dispatcher.setRenderShadow(true);
            pose.popPose();
            Lighting.setupFor3DItems();
            graphics.disableScissor();
        }
    }
}
