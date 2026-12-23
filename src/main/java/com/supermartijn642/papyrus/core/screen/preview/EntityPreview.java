package com.supermartijn642.papyrus.core.screen.preview;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.MouseInput;
import net.minecraft.world.entity.EntityType;

import java.util.Objects;
import java.util.function.Supplier;

/**
 * A turning model of an entity.
 */
public final class EntityPreview extends PreviewWidget {

    private final Supplier<EntityType<?>> type;
    private final Spin spin = new Spin(Math.toRadians(30), 0);

    public EntityPreview(Supplier<EntityType<?>> type){
        this.type = Objects.requireNonNull(type);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY){
        this.spin.update(context.getClock());
        EntityType<?> type = this.type.get();
        if(type == null || !context.entity(type, this.getBounds(), (float)Math.toDegrees(this.spin.getTurn())))
            centered(context, this.getBounds(), Message.translatable("papyrus.preview.no_entity", "No preview"));
    }

    @Override
    public boolean mouseClicked(MouseInput input, boolean doubleClick){
        if(!input.isLeft() || !this.isHovered(input.x(), input.y()))
            return false;
        this.spin.startDrag();
        return true;
    }

    @Override
    public boolean mouseDragged(MouseInput input, double dragX, double dragY){
        return this.spin.drag(dragX, 0);
    }

    @Override
    public boolean mouseReleased(MouseInput input){
        return this.spin.endDrag();
    }
}
