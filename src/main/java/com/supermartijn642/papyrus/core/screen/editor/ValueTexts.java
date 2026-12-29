package com.supermartijn642.papyrus.core.screen.editor;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.type.ValueType;
import com.supermartijn642.papyrus.api.value.DoubleRange;
import com.supermartijn642.papyrus.api.value.DurationUnit;
import com.supermartijn642.papyrus.api.value.Filter;
import com.supermartijn642.papyrus.api.value.IntRange;
import com.supermartijn642.papyrus.api.value.IntRangeWithDefault;
import com.supermartijn642.papyrus.core.screen.widget.WidgetText;
import com.supermartijn642.papyrus.core.types.*;

import java.util.List;

/**
 * Values as the screen says them, in place of how files and commands write them: "On" for {@code true}, the names of
 * options and special numbers, "All but these: ..." for a filter.
 */
public final class ValueTexts {

    private static final Message NONE = Message.translatable("papyrus.value.none", "None");

    private ValueTexts(){
    }

    public static <T> Message shown(ValueType<T> type, T value){
        if(type instanceof BooleanType)
            return (Boolean)value ? WidgetText.ON : WidgetText.OFF;
        if(type instanceof EnumType<?> options)
            return option(options, value);
        if(type instanceof NumberType<?> number)
            return number(number, value);
        // Ticks as the field shows them, not as the file's "2s 10t"
        if(type instanceof DurationType duration && duration.getUnit() == DurationUnit.TICKS)
            return Durations.words(duration.getUnit(), (Long)value);
        if(value instanceof IntRange range)
            return range(range.min(), range.max());
        if(value instanceof DoubleRange range)
            return range(range.min(), range.max());
        if(type instanceof IntRangeWithDefaultType withDefault && value instanceof IntRangeWithDefault range)
            return rangeWithDefault(withDefault, range);
        if(type instanceof FilterType<?> && value instanceof Filter<?> filter)
            return filter(filter);
        if(type instanceof ListType<?> list)
            return list(list, value);
        return Message.literal(type.toText(value));
    }

    private static <E extends Enum<E>> Message option(EnumType<E> type, Object value){
        return type.getName(type.getEnumClass().cast(value));
    }

    @SuppressWarnings("unchecked")
    private static <N extends Number> Message number(NumberType<N> type, Object value){
        N number = (N)value;
        return type.isSpecial(number) ? type.getSpecialLabel() : Message.literal(type.toText(number));
    }

    private static Message range(Object min, Object max){
        return Message.translatable("papyrus.widget.range", "%s to %s", min, max);
    }

    /**
     * "3 to 11, starts at 8", or with the mod's name for the default "3 to 11, Usual size: 8".
     */
    private static Message rangeWithDefault(IntRangeWithDefaultType type, IntRangeWithDefault value){
        Message name = type.getDefaultName();
        if(name == null)
            return Message.translatable("papyrus.value.range_with_default", "%s to %s, starts at %s", value.min(), value.max(), value.defaultValue());
        return Message.translatable("papyrus.value.range_with_named_default", "%s to %s, %s: %s", value.min(), value.max(), name, value.defaultValue());
    }

    private static Message filter(Filter<?> filter){
        List<String> entries = filter.getEntries();
        if(entries.isEmpty())
            return filter.isWhitelist() ? Message.translatable("papyrus.value.filter.nothing", "Nothing")
                : Message.translatable("papyrus.value.filter.everything", "Everything");
        String joined = String.join(", ", entries);
        return filter.isWhitelist() ? Message.translatable("papyrus.value.filter.only", "Only these: %s", joined)
            : Message.translatable("papyrus.value.filter.except", "All but these: %s", joined);
    }

    private static <E> Message list(ListType<E> type, Object value){
        @SuppressWarnings("unchecked")
        List<E> entries = (List<E>)value;
        if(entries.isEmpty())
            return NONE;
        ValueType<E> elements = type.getElementType();
        // Plain entries are one text, so that a long list doesn't become a deeply nested message
        if(!(elements instanceof EnumType<?>) && !(elements instanceof BooleanType))
            return Message.literal(String.join(", ", entries.stream().map(entry -> Texts.quoteIfNeeded(elements.toText(entry))).toList()));
        return join(entries.stream().map(entry -> shown(elements, entry)).toList());
    }

    private static Message join(List<Message> parts){
        if(parts.size() == 1)
            return parts.get(0);
        int middle = parts.size() / 2;
        return Message.translatable("papyrus.value.list", "%s, %s", join(parts.subList(0, middle)), join(parts.subList(middle, parts.size())));
    }
}
