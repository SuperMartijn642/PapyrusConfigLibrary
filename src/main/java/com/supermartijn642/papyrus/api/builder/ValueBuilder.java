package com.supermartijn642.papyrus.api.builder;

import com.supermartijn642.papyrus.api.ChangeListener;
import com.supermartijn642.papyrus.api.ConfigValue;
import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.ReloadAction;
import com.supermartijn642.papyrus.api.condition.Condition;
import com.supermartijn642.papyrus.api.condition.Values;
import com.supermartijn642.papyrus.api.screen.preview.PreviewFactory;
import com.supermartijn642.papyrus.api.screen.preview.ValuePreviewContext;
import com.supermartijn642.papyrus.api.type.ValueType;
import com.supermartijn642.papyrus.core.ItemIcons;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;

import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Sets up one value. The builder is the value itself, so it can be stored as a {@link ConfigValue} right away:
 * <pre>{@code
 * ConfigValue<Integer> radius = builder.intValue("radius").range(1, 6).defaultValue(2).live();
 * }</pre>
 * Every value needs a default. The settings can only be changed until {@link ConfigBuilder#build()}; after that the
 * setters throw an {@link IllegalStateException}.
 *
 * @param <T> the type of the value
 * @param <B> the builder's own type
 */
public interface ValueBuilder<T, B extends ValueBuilder<T,B>> extends ConfigValue<T> {

    /**
     * The comment above the value in the file. Also the description in the screen when there is no translation for
     * {@code config.<modid>.<path>.tooltip} and no description in code.
     */
    B comment(String comment);

    /**
     * A description in the screen that depends on the value as edited, such as "Uses 4 power per tick". Shown in the
     * details pane and the row's tooltip in place of the translated description or comment while it returns non-null.
     * A value with a description in code needs no {@code .tooltip} translation.
     */
    B description(Function<? super T,Message> description);

    /**
     * Like {@link #description(Function)}, for a description that also depends on other values, such as "Takes 40 of
     * the 200 power". The given {@link Values} read them as they're edited in the screen.
     */
    B description(BiFunction<? super T,? super Values,Message> description);

    /**
     * The name of an option of an enum value, or of a list of them. A translation for
     * {@code config.<modid>.<path>.<constant in lowercase>} is shown in its place. Without either, the name is made
     * from the constant, such as "Bar and numbers" for {@code BAR_AND_NUMBERS}. The file keeps the constant.
     */
    <E extends Enum<E>> B optionName(E option, String englishName);

    /**
     * An item in front of the value's name in the screen, such as the block the value is about. Read when the screen
     * first shows it, so the item doesn't need to be registered yet.
     */
    default B icon(Supplier<? extends ItemLike> item){
        return this.iconStack(() -> ItemIcons.of(item.get().asItem()));
    }

    /**
     * An item by its id, for items of other mods. There is no icon when the item doesn't exist.
     */
    default B icon(Identifier item){
        return this.iconStack(() -> BuiltInRegistries.ITEM.getOptional(item).map(ItemIcons::of).orElse(ItemStack.EMPTY));
    }

    /**
     * An item stack in front of the value's name, for items that look different with other data. The game can't make a
     * stack until a world's data is loaded, so before that the icon is missing.
     */
    B iconStack(Supplier<ItemStack> icon);

    /**
     * A preview of the value in the screen, in place of the one its type has. See
     * {@link com.supermartijn642.papyrus.api.screen.preview.Previews} for ready-made ones.
     */
    B preview(PreviewFactory<? super ValuePreviewContext<T>> preview);

    B defaultValue(T value);

    /**
     * The value the mod reads while the value's condition isn't met. The default when not set.
     */
    B fallback(T value);

    /**
     * Changes apply at once and call the change listeners.
     */
    B live();

    /**
     * Changes apply when a world is loaded or joined next. The default for values built with the 1.1.x API.
     */
    B rejoin();

    /**
     * Changes apply after a restart. Such values aren't sent from the server to its players.
     */
    B gameRestart();

    /**
     * In a common config, the server doesn't send this value to its players; each side reads its own file.
     */
    B dontSync();

    /**
     * In a client config, the player's value is sent to the server they're on, which reads it with
     * {@link ConfigValue#get(net.minecraft.world.entity.player.Player)}.
     */
    B sentToServer();

    /**
     * Each world can override the value in its {@code serverconfig} folder; worlds that don't, use the config file.
     */
    B perWorld();

    /**
     * Not shown in the config screen.
     */
    B hidden();

    /**
     * Can't be changed by players editing a server's values remotely.
     */
    B locked();

    /**
     * Shown in the screen only when advanced values are turned on.
     */
    B advanced();

    /**
     * Makes the value inactive while the condition isn't met. Several conditions must all be met.
     */
    B condition(Condition condition);

    /**
     * An extra check on the value; values that fail it are refused with the message.
     */
    B validate(Predicate<? super T> check, Message message);

    /**
     * Something to run after this value changed. Each action runs once per batch of changes.
     */
    B reloadAction(ReloadAction action);

    @Override
    B onChange(ChangeListener<? super T> listener);

    /**
     * The value used to be stored under another key. A key with dots is a path from the top of the config, one without
     * is in the value's own category. The old entry is removed when the file is written.
     */
    B migrateFrom(String oldKey);

    /**
     * The value used to be stored under another key, with another type.
     */
    <O> B migrateFrom(String oldKey, ValueType<O> oldType, Function<? super O,? extends T> converter);

    /**
     * The value used to have another type, under the same key.
     */
    <O> B migrateFrom(ValueType<O> oldType, Function<? super O,? extends T> converter);

    /**
     * The value is made from several old entries, such as a minimum and a maximum that became one range:
     * <pre>{@code
     * .migrateFromKeys(List.of("lowest", "highest"), old -> new IntRange(
     *     old.get("lowest", ValueTypes.intType(), 3), old.get("highest", ValueTypes.intType(), 11)))
     * }</pre>
     * The converter runs when the file has at least one of the keys and nothing under this value's own key. It returns
     * null to take nothing over; the old values are not put in order for it, so a range may come in reversed. The old
     * entries are removed when the file is written.
     */
    B migrateFromKeys(List<String> oldKeys, Function<? super OldValues,? extends T> converter);
}
