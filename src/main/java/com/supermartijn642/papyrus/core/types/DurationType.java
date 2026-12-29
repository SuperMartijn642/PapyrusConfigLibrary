package com.supermartijn642.papyrus.core.types;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.element.ConfigElement;
import com.supermartijn642.papyrus.api.type.InvalidValueException;
import com.supermartijn642.papyrus.api.type.PapyrusBuffer;
import com.supermartijn642.papyrus.api.type.ValueType;
import com.supermartijn642.papyrus.api.value.DurationUnit;

import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Durations in a {@link DurationUnit}. Written as text such as {@code "1h 30m"}, {@code "20t"} or {@code "500ms"};
 * plain numbers are read in the unit.
 */
public final class DurationType implements ValueType<Long> {

    private static final Pattern PLAIN = Pattern.compile("-?\\d+(\\.\\d+)?");
    private static final Pattern TOKEN = Pattern.compile("\\s*(-?\\d+(?:\\.\\d+)?)\\s*(ms|d|h|m|s|t)\\s*", Pattern.CASE_INSENSITIVE);
    private static final long TICK = 50;
    private static final long SECOND = 1000;
    private static final long MINUTE = 60 * SECOND;
    private static final long HOUR = 60 * MINUTE;
    private static final long DAY = 24 * HOUR;

    private final DurationUnit unit;
    private final long min;
    private final long max;
    private final boolean bounded;

    public DurationType(DurationUnit unit, long min, long max){
        if(min > max)
            throw new IllegalArgumentException("Minimum " + min + " is larger than maximum " + max + "!");
        this.unit = unit;
        this.min = min;
        this.max = max;
        this.bounded = min != Long.MIN_VALUE || max != Long.MAX_VALUE;
    }

    @Override
    public String getId(){
        return "papyrus:duration";
    }

    public DurationUnit getUnit(){
        return this.unit;
    }

    /**
     * Whether a text is a number without a unit, which is read in the type's unit.
     */
    public static boolean isPlainNumber(String text){
        return PLAIN.matcher(text.trim()).matches();
    }

    /**
     * Formats a number of units as text, such as {@code "1h 30m"}. Negative values are written as plain numbers.
     */
    public String format(long value){
        if(value < 0)
            return Long.toString(value);
        long milliseconds;
        try{
            milliseconds = Math.multiplyExact(value, this.unit.getMilliseconds());
        }catch(ArithmeticException e){
            return Long.toString(value);
        }
        if(milliseconds == 0)
            return "0s";
        StringBuilder builder = new StringBuilder();
        milliseconds = this.append(builder, milliseconds, DAY, "d");
        milliseconds = this.append(builder, milliseconds, HOUR, "h");
        milliseconds = this.append(builder, milliseconds, MINUTE, "m");
        milliseconds = this.append(builder, milliseconds, SECOND, "s");
        if(milliseconds > 0){
            if(!builder.isEmpty())
                builder.append(' ');
            if(this.unit == DurationUnit.TICKS)
                builder.append(milliseconds / TICK).append('t');
            else
                builder.append(milliseconds).append("ms");
        }
        return builder.toString();
    }

    private long append(StringBuilder builder, long milliseconds, long size, String suffix){
        long count = milliseconds / size;
        if(count > 0){
            if(!builder.isEmpty())
                builder.append(' ');
            builder.append(count).append(suffix);
        }
        return milliseconds % size;
    }

    @Override
    public ConfigElement write(Long value){
        return ConfigElement.of(this.format(value));
    }

    @Override
    public Long read(ConfigElement element) throws InvalidValueException{
        if(element.isString())
            return this.parseText(element.asString());
        if(element.isInteger())
            return element.asLong();
        if(element.isDecimal())
            return Math.round(element.asDouble());
        throw Elements.expected("a duration such as \"5s\" or \"1h 30m\"", element);
    }

    @Override
    public void encode(Long value, PapyrusBuffer buffer){
        buffer.writeLong(value);
    }

    @Override
    public Long decode(PapyrusBuffer buffer) throws InvalidValueException{
        return buffer.readLong();
    }

    @Override
    public List<Message> validate(Long value){
        if(value < this.min || value > this.max)
            return List.of(Message.translatable("papyrus.type.between", "Must be between %s and %s", this.format(this.min), this.format(this.max)));
        return List.of();
    }

    @Override
    public Long correct(Long value){
        return Math.max(this.min, Math.min(this.max, value));
    }

    @Override
    public String toText(Long value){
        return this.format(value);
    }

    @Override
    public Long parseText(String text) throws InvalidValueException{
        String trimmed = text.trim();
        if(isPlainNumber(trimmed))
            return Math.round(Double.parseDouble(trimmed));
        double milliseconds = 0;
        Matcher matcher = TOKEN.matcher(trimmed);
        int position = 0;
        while(position < trimmed.length()){
            matcher.region(position, trimmed.length());
            if(!matcher.lookingAt())
                throw Elements.invalid("papyrus.type.duration.invalid", "'%s' is not a duration, use for example 5s, 1h 30m or 20t", text);
            double number = Double.parseDouble(matcher.group(1));
            milliseconds += number * switch(matcher.group(2).toLowerCase(Locale.ROOT)){
                case "d" -> DAY;
                case "h" -> HOUR;
                case "m" -> MINUTE;
                case "s" -> SECOND;
                case "t" -> TICK;
                default -> 1;
            };
            position = matcher.end();
        }
        if(trimmed.isEmpty())
            throw Elements.invalid("papyrus.type.duration.invalid", "'%s' is not a duration, use for example 5s, 1h 30m or 20t", text);
        return Math.round(milliseconds / this.unit.getMilliseconds());
    }

    @Override
    public String getHint(){
        String format = "Format: 1h 30m, 5s, 20t or 500ms";
        return this.bounded ? format + ". Range: " + this.format(this.min) + " to " + this.format(this.max) : format;
    }
}
