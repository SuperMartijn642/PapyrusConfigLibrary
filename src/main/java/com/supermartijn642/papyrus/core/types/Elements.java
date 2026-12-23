package com.supermartijn642.papyrus.core.types;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.element.ConfigElement;
import com.supermartijn642.papyrus.api.element.ConfigTable;
import com.supermartijn642.papyrus.api.type.InvalidValueException;

import java.math.BigDecimal;
import java.util.List;

/**
 * Helpers shared by the built-in types for reading elements and text.
 */
final class Elements {

    private Elements(){
    }

    static InvalidValueException invalid(String key, String fallback, Object... arguments){
        return new InvalidValueException(Message.translatable(key, fallback, arguments));
    }

    /**
     * The reason for a value of which some entries were dropped; the problems name the entries.
     */
    static Message dropped(List<String> problems){
        return Message.translatable("papyrus.type.dropped", "Dropped entries that can't be read: %s", String.join("; ", problems));
    }

    static InvalidValueException expected(String expected, ConfigElement found){
        String text = found.toString();
        if(text.length() > 40)
            text = text.substring(0, 37) + "...";
        return invalid("papyrus.type.expected", "Expected %s, but found %s", expected, text);
    }

    static InvalidValueException missingField(String name){
        return invalid("papyrus.type.missing_field", "The field '%s' is missing", name);
    }

    static long readLong(ConfigElement element){
        if(element.isInteger())
            return element.asLong();
        if(element.isDecimal()){
            double value = element.asDouble();
            if(value == Math.rint(value) && Math.abs(value) < 9.0E18)
                return (long)value;
            throw invalid("papyrus.type.number.whole", "Must be a whole number");
        }
        throw expected("a whole number", element);
    }

    static int readInt(ConfigElement element){
        return checkInt(readLong(element));
    }

    static double readDouble(ConfigElement element){
        if(element.isNumber())
            return element.asDouble();
        // JSON has no literals for these, so a lenient reader hands them back as strings
        if(element.isString()){
            String text = element.asString().trim();
            if(text.equals("NaN") || text.equals("Infinity") || text.equals("-Infinity"))
                return Double.parseDouble(text);
        }
        throw expected("a number", element);
    }

    static String readString(ConfigElement element){
        if(element.isString())
            return element.asString();
        throw expected("a string", element);
    }

    static ConfigTable readTable(ConfigElement element){
        if(element.isTable())
            return element.asTable();
        throw expected("a table", element);
    }

    /**
     * Returns the value as an int, or fails when it doesn't fit, so it isn't silently clamped.
     */
    static int checkInt(long value){
        if(value < Integer.MIN_VALUE || value > Integer.MAX_VALUE)
            throw invalid("papyrus.type.between", "Must be between %s and %s", Integer.MIN_VALUE, Integer.MAX_VALUE);
        return (int)value;
    }

    /**
     * Parses a whole number, also accepting forms such as {@code 5.0} and {@code 1e3}.
     */
    static long parseLong(String text){
        String trimmed = text.trim();
        try{
            return Long.parseLong(trimmed);
        }catch(NumberFormatException ignore){
        }
        try{
            return new BigDecimal(trimmed).longValueExact();
        }catch(NumberFormatException | ArithmeticException e){
            throw invalid("papyrus.type.number.invalid_whole", "'%s' is not a whole number", text);
        }
    }

    static int parseInt(String text){
        return checkInt(parseLong(text));
    }

    /**
     * Parses a number, also accepting {@code inf}, {@code +inf}, {@code -inf} and {@code nan} as TOML writes them.
     */
    static double parseDouble(String text){
        String trimmed = text.trim();
        if(trimmed.equalsIgnoreCase("inf") || trimmed.equalsIgnoreCase("+inf"))
            return Double.POSITIVE_INFINITY;
        if(trimmed.equalsIgnoreCase("-inf"))
            return Double.NEGATIVE_INFINITY;
        if(trimmed.equalsIgnoreCase("nan"))
            return Double.NaN;
        try{
            return Double.parseDouble(trimmed);
        }catch(NumberFormatException e){
            throw invalid("papyrus.type.number.invalid", "'%s' is not a number", text);
        }
    }
}
