package com.supermartijn642.papyrus.core.screen.page;

import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.core.PapyrusCore;
import com.supermartijn642.papyrus.core.screen.model.EditSession;
import com.supermartijn642.papyrus.core.screen.model.SectionNode;
import com.supermartijn642.papyrus.core.screen.model.ValueEdit;
import com.supermartijn642.papyrus.core.screen.widget.Shapes;
import com.supermartijn642.papyrus.core.screen.widget.Theme;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/**
 * The items beside the names of a page's sections and values, and the colours of its sections. Sections without an item
 * get a small square in their colour.
 */
final class EntryIcons {

    static final int SIZE = 16;
    /**
     * An item with the gap to the name after it.
     */
    static final int SPACE = SIZE + 4;
    private static final int MARK_SIZE = 5;
    private static final int MARK_SPACE = MARK_SIZE + 5;
    /**
     * How far nested sections move along the colours, so they don't start with the colour of the section around them.
     */
    private static final int DEPTH_STEP = 3;

    private final EditSession session;
    // Items by category and value; made once, as suppliers may be slow
    private final Map<Object,ItemStack> items = new IdentityHashMap<>();
    // Values that keep room for an item, as one beside them has one
    private Set<ValueEdit<?>> aligned;

    EntryIcons(EditSession session){
        this.session = session;
    }

    /**
     * The section's item, empty for none.
     */
    ItemStack get(SectionNode section){
        if(section.getCategory() == null)
            return ItemStack.EMPTY;
        return this.get(section.getCategory(), section.getCategory().getIcon(), "section", section.getCategory().getPath());
    }

    /**
     * The value's item, empty for none.
     */
    ItemStack get(ValueEdit<?> edit){
        return this.get(edit.getConfigValue(), edit.getConfigValue().getIcon(), "value", edit.getConfigValue().getPath());
    }

    private ItemStack get(Object owner, Supplier<ItemStack> icon, String kind, Object path){
        if(icon == null)
            return ItemStack.EMPTY;
        ItemStack stack = this.items.get(owner);
        if(stack == null){
            try{
                stack = icon.get();
            }catch(Exception | LinkageError e){
                PapyrusCore.LOGGER.error("Failed to get the icon of " + kind + " '" + path + "' from mod '" + this.session.getModid() + "'!", e);
            }
            if(stack == null)
                stack = ItemStack.EMPTY;
            this.items.put(owner, stack);
        }
        return stack;
    }

    /**
     * The room before the value's name: an item's when the value or another one in its section has an item, so the names
     * in a card line up.
     */
    int getSpace(ValueEdit<?> edit){
        if(this.aligned == null){
            this.aligned = new HashSet<>();
            this.session.getTabs().forEach(tab -> {
                this.align(this.session.getRoot(tab));
                this.align(this.session.getServerOnly(tab));
            });
        }
        return this.aligned.contains(edit) ? SPACE : 0;
    }

    private void align(SectionNode section){
        if(section == null)
            return;
        this.align(section.getValues());
        section.getChildren().forEach(this::align);
    }

    private void align(List<ValueEdit<?>> values){
        for(ValueEdit<?> edit : values){
            if(!this.get(edit).isEmpty()){
                this.aligned.addAll(values);
                return;
            }
        }
    }

    /**
     * The room {@link #draw} takes before the section's name.
     */
    int getSpace(SectionNode section){
        return !this.get(section).isEmpty() ? SPACE : Theme.isColourful() ? MARK_SPACE : 0;
    }

    /**
     * The middle of the icons in the given room, from its left.
     */
    static int getCentre(int space){
        return space == SPACE ? SIZE / 2 : MARK_SIZE / 2;
    }

    /**
     * Where the section's icon starts in the given room, or the name when it has none.
     */
    int getStart(SectionNode section, int space){
        if(!this.get(section).isEmpty())
            return 0;
        return !Theme.isColourful() ? space : space == SPACE ? (SIZE - MARK_SIZE) / 2 : 0;
    }

    /**
     * Draws the section's item or its coloured square, in the middle of the given room.
     */
    void draw(DrawContext context, SectionNode section, int x, int centreY, int space){
        ItemStack stack = this.get(section);
        if(!stack.isEmpty())
            context.item(stack, x, centreY - SIZE / 2);
        else if(Theme.isColourful()){
            int markX = space == SPACE ? x + (SIZE - MARK_SIZE) / 2 : x;
            Shapes.round(context, markX, centreY - MARK_SIZE / 2, MARK_SIZE, MARK_SIZE, 1, colour(section));
        }
    }

    /**
     * The section's own colour, by its place among the sections around it; muted without coloured icons.
     */
    static int colour(SectionNode section){
        int index = 0;
        for(SectionNode node = section; node.getParent() != null; node = node.getParent())
            index += node == section ? Math.max(0, node.getParent().getChildren().indexOf(node)) : DEPTH_STEP;
        return Theme.tint(Theme.TINTS[index % Theme.TINTS.length]);
    }
}
