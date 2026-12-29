package com.supermartijn642.papyrus.api.screen.preview;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.Widget;
import com.supermartijn642.papyrus.core.screen.preview.AnimatedPreview;
import com.supermartijn642.papyrus.core.screen.preview.ButtonRowPreview;
import com.supermartijn642.papyrus.core.screen.preview.CaptionedPreview;
import com.supermartijn642.papyrus.core.screen.preview.ChunkGridPreview;
import com.supermartijn642.papyrus.core.screen.preview.ColourPreview;
import com.supermartijn642.papyrus.core.screen.preview.EntityPreview;
import com.supermartijn642.papyrus.core.screen.preview.ItemsPreview;
import com.supermartijn642.papyrus.core.screen.preview.PainterPreview;
import com.supermartijn642.papyrus.core.screen.preview.PreviewButton;
import com.supermartijn642.papyrus.core.screen.preview.SlotGridPreview;
import com.supermartijn642.papyrus.core.screen.preview.SoundPreview;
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
 * <p>
 * How much room a preview gets depends on the window. Beside the settings it is about 150 wide and at most 104 high. In a
 * small window it is a wide strip above its section, 80 high, or 54 when the list is very low. Design for about 150 by 90,
 * draw within the area that is given and leave out what doesn't fit; a custom widget can ask for another height in the
 * strip than beside the settings by looking at the width its preferred height is asked for.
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
     * An animation with a beginning and an end. A thin line at the bottom shows how far it is, with a button to pause it,
     * and the player can jump to any moment by clicking or dragging the line or with the keyboard. After a short rest at
     * the end it starts again. With animations turned off it stands still at {@code stillMoment} until the player plays
     * it.
     *
     * @param height      the height it would like in GUI pixels, the progress line included
     * @param length      how long the animation takes in milliseconds
     * @param stillMoment the moment in milliseconds that shows best what the animation is about
     */
    public static Widget animated(int height, int length, int stillMoment, TimedPainter painter){
        return new AnimatedPreview(height, () -> length, () -> stillMoment, painter);
    }

    /**
     * An animation whose length follows the values.
     *
     * @see #animated(int, int, int, TimedPainter)
     */
    public static Widget animated(int height, IntSupplier length, IntSupplier stillMoment, TimedPainter painter){
        return new AnimatedPreview(height, length, stillMoment, painter);
    }

    /**
     * A button for each sound, with a line that shows how far it has played. A sound only plays when its button is
     * pressed, starts over when pressed again and stops when the screen closes.
     */
    public static Widget sound(PreviewSound... sounds){
        return new SoundPreview(List.of(sounds));
    }

    /**
     * The preview with a line of text below it, which is wrapped when it doesn't fit and which the narrator reads for
     * the setting.
     *
     * @param caption asked again every frame, so it can follow the values; null for no text right now
     */
    public static Widget captioned(Widget preview, Supplier<Message> caption){
        return new CaptionedPreview(preview, caption);
    }

    /**
     * A small button for in or under a preview, see {@link #withButtons(Widget, Widget...)}.
     *
     * @param label asked again every frame, so it can follow the values
     */
    public static Widget button(Supplier<Message> label, Runnable action){
        return new PreviewButton(label, action);
    }

    /**
     * The preview with a row of buttons below it.
     */
    public static Widget withButtons(Widget preview, Widget... buttons){
        return new ButtonRowPreview(preview, List.of(buttons));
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
