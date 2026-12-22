package com.supermartijn642.papyrus.api.screen.preview;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.Widget;
import com.supermartijn642.papyrus.core.screen.preview.ChunkGridPreview;
import com.supermartijn642.papyrus.core.screen.preview.ColourPreview;
import com.supermartijn642.papyrus.core.screen.preview.EntityPreview;
import com.supermartijn642.papyrus.core.screen.preview.ItemsPreview;
import com.supermartijn642.papyrus.core.screen.preview.PainterPreview;
import com.supermartijn642.papyrus.core.screen.preview.SlotGridPreview;
import com.supermartijn642.papyrus.core.screen.preview.TooltipPreview;
import com.supermartijn642.papyrus.core.screen.preview.WireframePreview;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.function.DoubleSupplier;
import java.util.function.IntFunction;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/**
 * Ready-made previews. They ask their suppliers again every frame, so give them ones that read the preview's context, such
 * as {@code () -> context.get(RADIUS)}.
 */
public final class Previews {

    private Previews(){
    }

    /**
     * A preview drawn by the painter.
     *
     * @param height the height it would like in GUI pixels, at most about 100 is given
     */
    public static Widget draw(int height, PreviewPainter painter){
        return new PainterPreview(height, painter);
    }

    /**
     * A single item drawn large, or several in a grid. More than fit are shown in turns.
     */
    public static Widget items(Supplier<List<ItemStack>> items){
        return new ItemsPreview(items, false, null);
    }

    /**
     * One large item that changes to the next every second.
     */
    public static Widget cyclingItem(Supplier<List<ItemStack>> items){
        return new ItemsPreview(items, true, null);
    }

    /**
     * Empty inventory slots.
     */
    public static Widget slotGrid(IntSupplier columns, IntSupplier rows){
        return new SlotGridPreview(columns, rows, null);
    }

    /**
     * Inventory slots.
     *
     * @param contents the item per slot index, counted from the top left along each row; null for an empty slot
     */
    public static Widget slotGrid(IntSupplier columns, IntSupplier rows, IntFunction<ItemStack> contents){
        return new SlotGridPreview(columns, rows, contents);
    }

    /**
     * The square of chunks within the radius around a chunk. Radius 0 is only the chunk itself.
     */
    public static Widget chunkGrid(IntSupplier radius){
        return new ChunkGridPreview(radius, (x, z) -> true);
    }

    /**
     * The chunks around a chunk.
     *
     * @param radius   how many chunks to show in each direction
     * @param included which of them are highlighted
     */
    public static Widget chunkGrid(IntSupplier radius, ChunkTest included){
        return new ChunkGridPreview(radius, included);
    }

    /**
     * The outline of a box of blocks with a block in its centre, for ranges and areas. It turns slowly, and by dragging.
     */
    public static Widget box(DoubleSupplier sizeX, DoubleSupplier sizeY, DoubleSupplier sizeZ){
        return WireframePreview.box(sizeX, sizeY, sizeZ);
    }

    /**
     * The outline of a sphere with a block in its centre. It turns slowly, and by dragging.
     *
     * @param radius the radius in blocks
     */
    public static Widget sphere(DoubleSupplier radius){
        return WireframePreview.sphere(radius);
    }

    /**
     * An item tooltip with the lines.
     */
    public static Widget tooltip(Supplier<List<Message>> lines){
        return new TooltipPreview(lines);
    }

    /**
     * A swatch of the ARGB colour, over a checkerboard where it's transparent.
     */
    public static Widget colour(IntSupplier colour){
        return new ColourPreview(colour);
    }

    /**
     * A turning model of the entity. Needs a world: without one it says so.
     */
    public static Widget entity(Supplier<EntityType<?>> type){
        return new EntityPreview(type);
    }

    /**
     * Picks chunks by their distance from the centre chunk.
     */
    @FunctionalInterface
    public interface ChunkTest {

        boolean test(int x, int z);
    }
}
