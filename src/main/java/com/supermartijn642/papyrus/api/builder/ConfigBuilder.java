package com.supermartijn642.papyrus.api.builder;

import com.supermartijn642.papyrus.api.ConfigChangeListener;
import com.supermartijn642.papyrus.api.ConfigSide;
import com.supermartijn642.papyrus.api.ConfigValue;
import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.condition.Condition;
import com.supermartijn642.papyrus.api.condition.Values;
import com.supermartijn642.papyrus.api.type.ValueType;
import com.supermartijn642.papyrus.api.value.DoubleRange;
import com.supermartijn642.papyrus.api.value.DurationUnit;
import com.supermartijn642.papyrus.api.value.Filter;
import com.supermartijn642.papyrus.api.value.IntRange;
import com.supermartijn642.papyrus.api.value.Size;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;

import java.util.function.Predicate;

/**
 * Builds one config file. Values are added in the current category ({@link #push(String)} and {@link #pop()}); call
 * {@link #build()} when all values are added.
 * <p>
 * Keys are used in the file and in translation keys ({@code config.<modid>.<path>}), so they shouldn't change once
 * released; use {@link ValueBuilder#migrateFrom(String)} when they do.
 */
public interface ConfigBuilder {

    String getModid();

    ConfigSide getSide();

    /**
     * Enters a category. Values added until the matching {@link #pop()} go into it.
     */
    CategoryBuilder push(String category);

    /**
     * Leaves the current category.
     */
    ConfigBuilder pop();

    /**
     * Makes the whole config inactive while the condition isn't met.
     */
    ConfigBuilder condition(Condition condition);

    /**
     * A check over several values anywhere in the config. While it fails, the message shows on each value it names and
     * the values are refused.
     */
    ConfigBuilder check(Predicate<Values> check, Message message, ConfigValue<?>... involved);

    /**
     * Called once per apply with every value of this config whose value in effect changed and the cause: a saved file
     * or screen, a command, values from the server, or a world starting, stopping, being joined or left. Values
     * waiting for a rejoin are included when they take effect. Values that didn't change aren't included, and the
     * listener isn't called when nothing changed.
     */
    ConfigBuilder onChange(ConfigChangeListener listener);

    BasicValueBuilder<Boolean> booleanValue(String key);

    IntValueBuilder intValue(String key);

    LongValueBuilder longValue(String key);

    FloatValueBuilder floatValue(String key);

    DoubleValueBuilder doubleValue(String key);

    StringValueBuilder stringValue(String key);

    /**
     * An enum value, written in lowercase and read in any case.
     */
    <E extends Enum<E>> BasicValueBuilder<E> enumValue(String key, Class<E> enumClass);

    ColourValueBuilder colourValue(String key);

    DurationValueBuilder durationValue(String key, DurationUnit unit);

    /**
     * A range with a minimum and a maximum, each between {@code lowest} and {@code highest}.
     */
    BasicValueBuilder<IntRange> intRangeValue(String key, int lowest, int highest);

    /**
     * A range with a default inside it, such as how far players can set a radius and where it starts. The ends are each
     * between {@code lowest} and {@code highest}.
     */
    IntRangeWithDefaultBuilder intRangeWithDefaultValue(String key, int lowest, int highest);

    BasicValueBuilder<DoubleRange> doubleRangeValue(String key, double lowest, double highest);

    /**
     * Rows and columns, written as {@code "4x9"}, each at least 1 and at most the given maximum.
     */
    BasicValueBuilder<Size> sizeValue(String key, int maxRows, int maxColumns);

    BasicValueBuilder<ResourceLocation> identifierValue(String key);

    /**
     * An entry of a registry, such as a block or a biome. Ids that aren't registered (from mods that aren't installed)
     * are kept and logged as warnings.
     */
    <T> BasicValueBuilder<ResourceKey<T>> registryValue(String key, ResourceKey<? extends Registry<T>> registry);

    <T> BasicValueBuilder<TagKey<T>> tagValue(String key, ResourceKey<? extends Registry<T>> registry);

    /**
     * Ids, tags ({@code #c:ores}) and mod ids ({@code @create}) of a registry, used as a whitelist or a blacklist.
     */
    <T> BasicValueBuilder<Filter<T>> filterValue(String key, ResourceKey<? extends Registry<T>> registry);

    <E> ListValueBuilder<E> listValue(String key, ValueType<E> elementType);

    /**
     * A value of any type, including the mod's own types.
     */
    <T> BasicValueBuilder<T> value(String key, ValueType<T> type);

    /**
     * Finishes the config: checks every value, reads the files and registers the config. Must be called while mods
     * initialize.
     */
    void build();
}
