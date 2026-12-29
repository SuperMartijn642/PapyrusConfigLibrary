package com.supermartijn642.papyrus.api.type;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.value.DoubleRange;
import com.supermartijn642.papyrus.api.value.DurationUnit;
import com.supermartijn642.papyrus.api.value.Filter;
import com.supermartijn642.papyrus.api.value.IntRange;
import com.supermartijn642.papyrus.api.value.IntRangeWithDefault;
import com.supermartijn642.papyrus.api.value.Size;
import com.supermartijn642.papyrus.core.types.BooleanType;
import com.supermartijn642.papyrus.core.types.ColourType;
import com.supermartijn642.papyrus.core.types.DoubleRangeType;
import com.supermartijn642.papyrus.core.types.DoubleType;
import com.supermartijn642.papyrus.core.types.DurationType;
import com.supermartijn642.papyrus.core.types.EnumType;
import com.supermartijn642.papyrus.core.types.FilterType;
import com.supermartijn642.papyrus.core.types.FloatType;
import com.supermartijn642.papyrus.core.types.IdentifierType;
import com.supermartijn642.papyrus.core.types.IntRangeType;
import com.supermartijn642.papyrus.core.types.IntRangeWithDefaultType;
import com.supermartijn642.papyrus.core.types.IntType;
import com.supermartijn642.papyrus.core.types.ListType;
import com.supermartijn642.papyrus.core.types.LongType;
import com.supermartijn642.papyrus.core.types.RegistryType;
import com.supermartijn642.papyrus.core.types.SizeType;
import com.supermartijn642.papyrus.core.types.StringType;
import com.supermartijn642.papyrus.core.types.TagType;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;

import java.util.List;
import java.util.regex.Pattern;

/**
 * The built-in value types, for list elements, compound type fields and {@link
 * com.supermartijn642.papyrus.api.builder.ConfigBuilder#value(String, ValueType)}.
 */
public final class ValueTypes {

    private ValueTypes(){
    }

    public static ValueType<Boolean> booleanType(){
        return BooleanType.INSTANCE;
    }

    public static ValueType<Integer> intType(){
        return IntType.UNBOUNDED;
    }

    /**
     * Whole numbers from {@code min} to {@code max}, both included.
     */
    public static ValueType<Integer> intType(int min, int max){
        return new IntType(min, max);
    }

    public static ValueType<Long> longType(){
        return LongType.UNBOUNDED;
    }

    public static ValueType<Long> longType(long min, long max){
        return new LongType(min, max);
    }

    public static ValueType<Float> floatType(){
        return FloatType.UNBOUNDED;
    }

    public static ValueType<Float> floatType(float min, float max){
        return new FloatType(min, max);
    }

    public static ValueType<Double> doubleType(){
        return DoubleType.UNBOUNDED;
    }

    public static ValueType<Double> doubleType(double min, double max){
        return new DoubleType(min, max);
    }

    public static ValueType<String> stringType(){
        return StringType.UNBOUNDED;
    }

    /**
     * Strings with a length from {@code minLength} to {@code maxLength}, both included, that match the pattern when one
     * is given.
     *
     * @param pattern            a pattern the whole string must match, or null
     * @param patternDescription what the pattern allows, shown when a string doesn't match; null without a pattern
     */
    public static ValueType<String> stringType(int minLength, int maxLength, Pattern pattern, Message patternDescription){
        return new StringType(minLength, maxLength, pattern, patternDescription);
    }

    /**
     * Enum constants, written in lowercase and read in any case.
     */
    public static <E extends Enum<E>> ValueType<E> enumType(Class<E> enumClass){
        return new EnumType<>(enumClass, false);
    }

    /**
     * ARGB colours written as {@code "#RRGGBB"}, or {@code "#AARRGGBB"} with alpha.
     */
    public static ValueType<Integer> colourType(boolean alpha){
        return alpha ? ColourType.ARGB : ColourType.RGB;
    }

    /**
     * Durations written with a unit ({@code "250ms"}, {@code "5s"}, {@code "100t"}, {@code "3m"}, {@code "2h"},
     * {@code "7d"}), given to the mod as a number of {@code unit}s, from {@code min} to {@code max}.
     */
    public static ValueType<Long> durationType(DurationUnit unit, long min, long max){
        return new DurationType(unit, min, max);
    }

    public static ValueType<IntRange> intRangeType(int lowest, int highest){
        return new IntRangeType(lowest, highest);
    }

    /**
     * A range with a default inside it, the ends between {@code lowest} and {@code highest}.
     */
    public static ValueType<IntRangeWithDefault> intRangeWithDefaultType(int lowest, int highest){
        return new IntRangeWithDefaultType(lowest, highest);
    }

    public static ValueType<DoubleRange> doubleRangeType(double lowest, double highest){
        return new DoubleRangeType(lowest, highest);
    }

    public static ValueType<Size> sizeType(int maxRows, int maxColumns){
        return new SizeType(maxRows, maxColumns);
    }

    public static ValueType<ResourceLocation> identifierType(){
        return IdentifierType.INSTANCE;
    }

    /**
     * Entries of a registry by id. Ids that aren't registered are kept and logged as warnings.
     */
    public static <T> ValueType<ResourceKey<T>> registryType(ResourceKey<? extends Registry<T>> registry){
        return new RegistryType<>(registry);
    }

    /**
     * Tags of a registry, written as {@code "#namespace:path"}.
     */
    public static <T> ValueType<TagKey<T>> tagType(ResourceKey<? extends Registry<T>> registry){
        return new TagType<>(registry);
    }

    public static <T> ValueType<Filter<T>> filterType(ResourceKey<? extends Registry<T>> registry){
        return new FilterType<>(registry);
    }

    /**
     * Lists of the element type with a size from {@code minSize} to {@code maxSize}.
     */
    public static <E> ValueType<List<E>> listType(ValueType<E> elementType, int minSize, int maxSize, boolean noDuplicates){
        return new ListType<>(elementType, minSize, maxSize, noDuplicates);
    }
}
