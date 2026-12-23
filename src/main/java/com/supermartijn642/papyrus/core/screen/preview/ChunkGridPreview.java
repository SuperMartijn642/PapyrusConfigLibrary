package com.supermartijn642.papyrus.core.screen.preview;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.AnimatedValue;
import com.supermartijn642.papyrus.api.screen.AnimationClock;
import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.api.screen.preview.Previews;
import com.supermartijn642.papyrus.core.screen.widget.Shapes;
import com.supermartijn642.papyrus.core.screen.widget.Theme;

import java.util.Objects;
import java.util.function.IntSupplier;

/**
 * Chunks seen from above around the one in the centre, with how many are included.
 */
public final class ChunkGridPreview extends PreviewWidget {

    private static final int MAXIMUM_CELL = 14;
    /**
     * More chunks than this in each direction would be too small to see.
     */
    private static final int MAXIMUM_RADIUS = 32;
    private static final int RESIZE_MILLIS = 180;

    private final IntSupplier radius;
    private final Previews.ChunkTest included;
    private AnimatedValue shownRadius, shownCell;

    public ChunkGridPreview(IntSupplier radius, Previews.ChunkTest included){
        this.radius = Objects.requireNonNull(radius);
        this.included = Objects.requireNonNull(included);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY){
        AnimationClock clock = context.getClock();
        int wanted = Math.max(0, this.radius.getAsInt());
        int count = 0;
        // Chunks outside the drawn part count too, up to what is reasonable to ask every frame
        int counted = Math.min(wanted, MAXIMUM_RADIUS * 2);
        for(int x = -counted; x <= counted; x++){
            for(int z = -counted; z <= counted; z++){
                if(this.included.test(x, z))
                    count++;
            }
        }
        Rect area = caption(context, this.getBounds(), count == 1
            ? Message.translatable("papyrus.preview.chunk", "1 chunk")
            : Message.translatable("papyrus.preview.chunks", "%s chunks", count));

        int radius = Math.min(wanted, MAXIMUM_RADIUS);
        int cell = Math.max(1, Math.min(MAXIMUM_CELL, Math.min(area.width(), area.height()) / (radius * 2 + 1)));
        if(this.shownRadius == null){
            this.shownRadius = new AnimatedValue(radius, RESIZE_MILLIS, false);
            this.shownCell = new AnimatedValue(cell, RESIZE_MILLIS, false);
        }
        this.shownRadius.set(radius, clock);
        this.shownCell.set(cell, clock);
        float shownRadius = this.shownRadius.get(clock);

        // Rings that are coming or going are partly transparent
        int rings = (int)Math.ceil(shownRadius);
        int gap = cell >= 4 ? 1 : 0;
        int offset = (cell - gap) / 2;
        context.pushClip(area);
        context.pushTransform();
        context.translate(area.x() + area.width() / 2, area.y() + area.height() / 2);
        float scale = this.shownCell.get(clock) / cell;
        context.scale(scale, scale);
        for(int x = -rings; x <= rings; x++){
            for(int z = -rings; z <= rings; z++){
                float alpha = Math.max(0, Math.min(1, shownRadius - Math.max(Math.abs(x), Math.abs(z)) + 1));
                boolean included = this.included.test(x, z);
                int colour = x == 0 && z == 0 && included ? Theme.ACCENT : included ? Shapes.withAlpha(Theme.ACCENT, 0.45f) : Theme.CARD;
                context.fill(x * cell - offset, z * cell - offset, cell - gap, cell - gap, Shapes.withAlpha(colour, alpha));
            }
        }
        context.popTransform();
        context.popClip();
    }
}
