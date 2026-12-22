package com.supermartijn642.papyrus.api.builder;

import com.supermartijn642.papyrus.api.ConfigSide;
import com.supermartijn642.papyrus.api.ConfigValue;
import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.condition.Condition;
import com.supermartijn642.papyrus.api.condition.Values;
import com.supermartijn642.papyrus.api.screen.preview.PreviewContext;
import com.supermartijn642.papyrus.api.screen.preview.PreviewFactory;
import com.supermartijn642.papyrus.core.ItemIcons;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;

import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Settings for a category, returned by {@link ConfigBuilder#push(String)}. Settings apply to every value in the
 * category and its subcategories.
 */
public interface CategoryBuilder {

    /**
     * The comment above the category in the file.
     */
    CategoryBuilder comment(String comment);

    /**
     * Narrows where the category's values exist: a {@link ConfigSide#CLIENT} category in a common config exists only
     * on clients, a {@link ConfigSide#SERVER} one isn't sent to players.
     */
    CategoryBuilder side(ConfigSide side);

    CategoryBuilder condition(Condition condition);

    CategoryBuilder perWorld();

    CategoryBuilder hidden();

    CategoryBuilder advanced();

    CategoryBuilder dontSync();

    /**
     * Shows the category's subcategories in the screen as rows of one table, with a column per value key, such as one
     * row per machine tier. Subcategories should have the same keys; a key some lack shows an empty cell. The file
     * isn't affected.
     */
    CategoryBuilder table();

    /**
     * An item in front of the category's name in the screen, such as the machine its values are about. Read when the
     * screen first shows it, so the item doesn't need to be registered yet.
     */
    default CategoryBuilder icon(Supplier<? extends ItemLike> item){
        return this.iconStack(() -> ItemIcons.of(item.get().asItem()));
    }

    /**
     * An item by its id, for items of other mods. There is no icon when the item doesn't exist.
     */
    default CategoryBuilder icon(Identifier item){
        return this.iconStack(() -> BuiltInRegistries.ITEM.getOptional(item).map(ItemIcons::of).orElse(ItemStack.EMPTY));
    }

    /**
     * An item stack in front of the category's name, for items that look different with other data. The game can't make
     * a stack until a world's data is loaded, so before that the icon is missing.
     */
    CategoryBuilder iconStack(Supplier<ItemStack> icon);

    /**
     * A preview of the category in the screen: beside the list for its values without a preview of their own, or on top
     * of the category in windows without room beside the list. See
     * {@link com.supermartijn642.papyrus.api.screen.preview.Previews} for ready-made ones.
     */
    CategoryBuilder preview(PreviewFactory<PreviewContext> preview);

    /**
     * A check over several values. While it fails, the message shows on each value it names and the values are
     * refused.
     */
    CategoryBuilder check(Predicate<Values> check, Message message, ConfigValue<?>... involved);
}
