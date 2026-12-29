package com.supermartijn642.papyrus.core.screen.editor;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.type.InvalidValueException;
import com.supermartijn642.papyrus.api.type.ValueType;
import com.supermartijn642.papyrus.api.value.DurationUnit;
import com.supermartijn642.papyrus.core.screen.widget.TextField;
import com.supermartijn642.papyrus.core.types.DurationType;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * How the screen explains durations: the unit behind a plain number, what a number of ticks is in seconds, and that
 * other units can be typed.
 */
public final class Durations {

    private static final long SECOND = 1000, MINUTE = 60 * SECOND, HOUR = 60 * MINUTE, DAY = 24 * HOUR;
    private static final long TICKS_PER_SECOND = SECOND / DurationUnit.TICKS.getMilliseconds();
    private static final Message TYPE_HINT = Message.translatable("papyrus.duration.hint.type", "You can also type 5s or 1m 30s");

    private Durations(){
    }

    /**
     * What the details say about a value, or nothing for values that aren't durations.
     *
     * @param editable whether the player can type a value
     */
    public static List<Message> hints(ValueType<?> type, Object value, boolean editable){
        if(!(type instanceof DurationType duration))
            return List.of();
        List<Message> hints = new ArrayList<>();
        if(duration.getUnit() == DurationUnit.TICKS){
            long ticks = (Long)value;
            Message second = words("seconds", BigDecimal.ONE);
            Message perSecond = words("ticks", BigDecimal.valueOf(TICKS_PER_SECOND));
            hints.add(ticks <= 0 || ticks == TICKS_PER_SECOND ? Message.translatable("papyrus.duration.hint.ticks", "%s = %s", perSecond, second)
                : Message.translatable("papyrus.duration.hint.ticks_value", "%s = %s, so %s = %s", perSecond, second,
                words("ticks", BigDecimal.valueOf(ticks)), readable(milliseconds(duration.getUnit(), ticks))));
        }
        if(editable)
            hints.add(TYPE_HINT);
        return hints;
    }

    /**
     * A number of the unit in words, such as "50 ticks".
     */
    static Message words(DurationUnit unit, long value){
        return words(unit == DurationUnit.TICKS ? "ticks" : "milliseconds", BigDecimal.valueOf(value));
    }

    private static Message words(String unit, BigDecimal amount){
        String number = amount.signum() == 0 ? "0" : amount.stripTrailingZeros().toPlainString();
        String form = amount.compareTo(BigDecimal.ONE) == 0 ? "one" : "many";
        String english = form.equals("one") ? unit.substring(0, unit.length() - 1) : unit;
        return Message.translatable("papyrus.duration." + unit + "." + form, "%s " + english, number);
    }

    private static BigDecimal milliseconds(DurationUnit unit, long value){
        return BigDecimal.valueOf(value).multiply(BigDecimal.valueOf(unit.getMilliseconds()));
    }

    /**
     * A time in words: "2.5 seconds", or "1 minute 30 seconds" from a minute on.
     */
    private static Message readable(BigDecimal milliseconds){
        List<Message> parts = new ArrayList<>();
        BigDecimal rest = milliseconds;
        String[] units = {"days", "hours", "minutes"};
        long[] sizes = {DAY, HOUR, MINUTE};
        for(int i = 0; i < units.length; i++){
            BigDecimal[] split = rest.divideAndRemainder(BigDecimal.valueOf(sizes[i]));
            if(split[0].signum() > 0)
                parts.add(words(units[i], split[0].setScale(0, RoundingMode.DOWN)));
            rest = split[1];
        }
        if(rest.signum() > 0 || parts.isEmpty())
            parts.add(words("seconds", rest.movePointLeft(3)));
        Message joined = parts.get(0);
        for(int i = 1; i < parts.size(); i++)
            joined = Message.translatable("papyrus.duration.join", "%s %s", joined, parts.get(i));
        return joined;
    }

    /**
     * A time as short as the file writes it, with parts of a second as decimals: "2.5s" or "1m 30s".
     */
    private static String brief(BigDecimal milliseconds){
        StringBuilder text = new StringBuilder();
        BigDecimal rest = milliseconds;
        String[] units = {"d", "h", "m"};
        long[] sizes = {DAY, HOUR, MINUTE};
        for(int i = 0; i < units.length; i++){
            BigDecimal[] split = rest.divideAndRemainder(BigDecimal.valueOf(sizes[i]));
            if(split[0].signum() > 0)
                text.append(split[0].setScale(0, RoundingMode.DOWN).toPlainString()).append(units[i]).append(' ');
            rest = split[1];
        }
        if(rest.signum() > 0 || text.isEmpty())
            text.append(rest.signum() == 0 ? "0" : rest.movePointLeft(3).stripTrailingZeros().toPlainString()).append('s');
        return text.toString().trim();
    }

    private static String symbol(DurationUnit unit){
        return unit == DurationUnit.TICKS ? "t" : "ms";
    }

    /**
     * What a duration's text field shows around the typed text: the unit behind a plain number, and at the end of the field
     * what the text comes to in other words.
     */
    static TextField.Annotation annotation(DurationType type){
        return new TextField.Annotation() {
            @Override
            public String suffix(String text){
                return DurationType.isPlainNumber(text) ? symbol(type.getUnit()) : "";
            }

            @Override
            public String note(String text){
                long value;
                try{
                    value = type.parseText(text);
                }catch(InvalidValueException e){
                    return "";
                }
                if(value < 0)
                    return "";
                if(!DurationType.isPlainNumber(text))
                    return "= " + value + symbol(type.getUnit());
                BigDecimal milliseconds = milliseconds(type.getUnit(), value);
                // Milliseconds below a second say nothing new
                if(type.getUnit() == DurationUnit.MILLISECONDS && milliseconds.compareTo(BigDecimal.valueOf(SECOND)) < 0)
                    return "";
                return "= " + brief(milliseconds);
            }

            @Override
            public Message narrated(String text){
                if(!DurationType.isPlainNumber(text))
                    return Message.literal(text);
                return words(type.getUnit() == DurationUnit.TICKS ? "ticks" : "milliseconds", new BigDecimal(text.trim()));
            }
        };
    }
}
