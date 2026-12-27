package com.supermartijn642.papyrus.client;

import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.core.PapyrusCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntitySpawnRequest;
import net.minecraft.world.entity.EntityType;
import org.joml.Matrix3x2f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Draws the entity models of previews. The entities are made once per world and never added to it; a type which can't
 * be made or drawn is skipped from then on.
 */
final class PreviewEntities {

    private static final int FULL_BRIGHT = 15728880;
    private static final int MILLIS_PER_TICK = 50;
    /**
     * How far the camera looks down on the model, in radians.
     */
    private static final float TILT = (float)Math.toRadians(-12);

    private static final Map<EntityType<?>,Entity> ENTITIES = new HashMap<>();
    private static final Set<EntityType<?>> BROKEN = new HashSet<>();
    private static ClientLevel level;

    private PreviewEntities(){
    }

    /**
     * @return false when nothing was drawn
     */
    static boolean draw(GuiGraphicsExtractor graphics, EntityType<?> type, Rect area, float turn, long millis){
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
                // Without the spawn checks, as those leave out monsters on Peaceful
                entity = type.create(current, new EntitySpawnRequest(EntitySpawnReason.LOAD, true));
                if(entity == null){
                    BROKEN.add(type);
                    return false;
                }
                // Only a world gives entities an id, and drawing them asks for it
                entity.setId(-1);
                ENTITIES.put(type, entity);
            }
            draw(graphics, entity, area, turn, millis);
            return true;
        }catch(Exception | LinkageError e){
            BROKEN.add(type);
            ENTITIES.remove(type);
            PapyrusCore.LOGGER.error("Failed to draw a preview of entity '" + EntityType.getKey(type) + "'!", e);
            return false;
        }
    }

    private static void draw(GuiGraphicsExtractor graphics, Entity entity, Rect area, float turn, long millis){
        entity.tickCount = (int)(millis / MILLIS_PER_TICK);
        float partialTick = millis % MILLIS_PER_TICK / (float)MILLIS_PER_TICK;
        EntityRenderState state = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(entity).createRenderState(entity, partialTick);
        state.lightCoords = FULL_BRIGHT;
        state.shadowPieces.clear();
        state.outlineColor = 0;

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

        // The game places the model by its own coordinates and ignores the pose
        Matrix3x2f pose = graphics.pose();
        float zoom = pose.m00;
        float left = pose.m20 + area.x() * zoom;
        float top = pose.m21 + area.y() * zoom;
        float width = area.width() * zoom;
        float height = area.height() * zoom;
        float boxWidth = Math.max(0.25F, state.boundingBoxWidth);
        float boxHeight = Math.max(0.25F, state.boundingBoxHeight);
        float scale = Math.min(width / (boxWidth * 1.6F), height / (boxHeight * 1.25F));
        graphics.entity(
            state, scale, new Vector3f(0, state.boundingBoxHeight / 2, 0), rotation, tilt,
            Math.round(left), Math.round(top), Math.round(left + width), Math.round(top + height)
        );
    }
}
