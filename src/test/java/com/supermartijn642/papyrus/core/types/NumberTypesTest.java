package com.supermartijn642.papyrus.core.types;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.element.ConfigElement;
import com.supermartijn642.papyrus.api.element.ConfigTable;
import com.supermartijn642.papyrus.api.type.PapyrusBuffer;
import com.supermartijn642.papyrus.api.type.ValueType;
import com.supermartijn642.papyrus.api.type.ValueTypes;
import com.supermartijn642.papyrus.api.value.DoubleRange;
import com.supermartijn642.papyrus.core.format.ConfigParseException;
import com.supermartijn642.papyrus.core.format.JsonFormat;
import org.junit.jupiter.api.Test;

import static com.supermartijn642.papyrus.core.types.TypeAsserts.assertInvalid;
import static com.supermartijn642.papyrus.core.types.TypeAsserts.message;
import static com.supermartijn642.papyrus.core.types.TypeAsserts.roundTrip;
import static org.junit.jupiter.api.Assertions.*;

class NumberTypesTest {

    @Test
    void booleans(){
        ValueType<Boolean> type = ValueTypes.booleanType();
        roundTrip(type, true);
        roundTrip(type, false);
        assertEquals(true, type.read(ConfigElement.of(true)));
        assertEquals(true, type.parseText(" TRUE "));
        assertInvalid(() -> type.read(ConfigElement.of("maybe")));
        assertInvalid(() -> type.parseText("maybe"));
        assertEquals(true, type.correct(true));
    }

    @Test
    void intRoundTripAndLenientReads(){
        ValueType<Integer> type = ValueTypes.intType(-10, 10);
        for(int value : new int[]{-10, 0, 7, 10})
            roundTrip(type, value);
        assertEquals(5, type.read(ConfigElement.of(5L)));
        assertEquals(5, type.read(ConfigElement.of(5.0)), "whole decimals are accepted");
        assertEquals(1000, type.parseText("1e3"));
        assertEquals("Must be between -2147483648 and 2147483647", message(() -> type.read(ConfigElement.of(Long.MAX_VALUE))), "huge numbers aren't clamped silently");
        assertInvalid(() -> type.read(ConfigElement.of(3_000_000_000L)));
        assertInvalid(() -> type.read(ConfigElement.of(-3_000_000_000L)));
        assertInvalid(() -> type.parseText("3000000000"));
        assertEquals(Integer.MAX_VALUE, type.read(ConfigElement.of((long)Integer.MAX_VALUE)));
        assertEquals(Integer.MIN_VALUE, type.read(ConfigElement.of((long)Integer.MIN_VALUE)));
        assertInvalid(() -> type.read(ConfigElement.of(5.5)));
        assertInvalid(() -> type.read(ConfigElement.of("5")));
        assertInvalid(() -> type.parseText("five"));
    }

    @Test
    void intValidateAndCorrect(){
        ValueType<Integer> type = ValueTypes.intType(1, 5);
        assertTrue(type.validate(3).isEmpty());
        assertEquals("Must be between 1 and 5", type.validate(9).get(0).getText());
        assertEquals("papyrus.type.between", type.validate(0).get(0).getTranslationKey());
        assertEquals(5, type.correct(9));
        assertEquals(1, type.correct(-4));
        assertEquals(3, type.correct(3));
        assertEquals("Range: 1 to 5", type.getHint());
        assertNull(ValueTypes.intType().getHint());
        assertThrows(IllegalArgumentException.class, () -> ValueTypes.intType(5, 1));
    }

    @Test
    void specialNumbersAreValidOutsideTheRange(){
        NumberType<Integer> type = (NumberType<Integer>)ValueTypes.intType(1, 64);
        type.markSpecial(-1, Message.literal("No limit"));
        roundTrip(type, -1);
        assertTrue(type.validate(-1).isEmpty());
        assertEquals(-1, type.correct(-1));
        assertEquals(1, type.correct(0));
        assertEquals(64, type.correct(100));
        assertEquals("papyrus.type.between_or", type.validate(0).get(0).getTranslationKey());
        assertEquals("Range: 1 to 64, or -1 for 'No limit'", type.getHint());
    }

    @Test
    void specialNumbersInTheRangeAreMentionedOnce(){
        NumberType<Integer> type = (NumberType<Integer>)ValueTypes.intType(-1, 5);
        type.markSpecial(-1, Message.literal("No limit"));
        assertEquals("papyrus.type.between", type.validate(6).get(0).getTranslationKey());
        assertEquals("Range: -1 to 5, where -1 is 'No limit'", type.getHint());
    }

    @Test
    void longs(){
        ValueType<Long> type = ValueTypes.longType(0, Long.MAX_VALUE);
        roundTrip(type, 0L);
        roundTrip(type, Long.MAX_VALUE);
        assertEquals(0L, type.correct(-5L));
        assertEquals(12345678901L, type.parseText("12345678901"));
        assertFalse(type.validate(-1L).isEmpty());
    }

    @Test
    void doubles(){
        ValueType<Double> type = ValueTypes.doubleType(0, 1);
        roundTrip(type, 0.25);
        roundTrip(type, 1.0);
        assertEquals(3.0, type.read(ConfigElement.of(3L)), "whole numbers are read as doubles");
        assertEquals(1.0, type.correct(7.5));
        assertNull(type.correct(Double.NaN), "NaN can't be corrected");
        assertFalse(type.validate(Double.NaN).isEmpty());
        assertTrue(type.areEqual(Double.NaN, Double.NaN));
        assertEquals("Range: 0.0 to 1.0", type.getHint());
        assertInvalid(() -> type.parseText("abc"));
    }

    @Test
    void floats(){
        ValueType<Float> type = ValueTypes.floatType(-1, 1);
        roundTrip(type, 0.1f);
        roundTrip(type, -0.75f);
        ConfigElement element = type.write(0.1f);
        assertEquals(0.1, element.asDouble(), 0.0, "0.1f is written as 0.1, not 0.10000000149011612");
        assertEquals(1f, type.correct(2f));
        assertNull(type.correct(Float.NaN));
        assertThrows(IllegalArgumentException.class, () -> ValueTypes.floatType(2, 1));
    }

    @Test
    void negativeZeroIsZero(){
        ValueType<Double> doubles = ValueTypes.doubleType(0, 1);
        assertTrue(doubles.validate(-0.0).isEmpty(), "-0.0 is within a range from 0.0");
        assertEquals(Double.doubleToLongBits(0.0), Double.doubleToLongBits(doubles.read(ConfigElement.of(-0.0))), "read as +0.0");
        assertEquals(Double.doubleToLongBits(0.0), Double.doubleToLongBits(doubles.parseText("-0.0")));
        assertEquals(Double.doubleToLongBits(-0.0), Double.doubleToLongBits(doubles.correct(-0.0)), "values in range are left alone");
        ValueType<Float> floats = ValueTypes.floatType(0, 1);
        assertTrue(floats.validate(-0.0f).isEmpty());
        assertEquals(Float.floatToIntBits(0.0f), Float.floatToIntBits(floats.read(ConfigElement.of(-0.0))));
        assertEquals(Float.floatToIntBits(0.0f), Float.floatToIntBits(floats.parseText("-0.0")));
    }

    @Test
    void infiniteDoublesComeBackFromJson() throws ConfigParseException{
        ValueType<Double> type = ValueTypes.doubleType(0, Double.POSITIVE_INFINITY);
        ConfigTable table = ConfigTable.section();
        table.put("max", type.write(Double.POSITIVE_INFINITY));
        table.put("min", ConfigElement.of(Double.NEGATIVE_INFINITY));
        table.put("none", ConfigElement.of(Double.NaN));
        String json = JsonFormat.INSTANCE.write(table, null);
        ConfigTable back = JsonFormat.INSTANCE.read(json);
        assertEquals(Double.POSITIVE_INFINITY, type.read(back.get("max")));
        assertEquals(Double.NEGATIVE_INFINITY, ValueTypes.doubleType().read(back.get("min")));
        assertTrue(Double.isNaN(ValueTypes.doubleType().read(back.get("none"))));
        ValueType<Float> floats = ValueTypes.floatType();
        assertEquals(Float.NEGATIVE_INFINITY, floats.read(back.get("min")));
        // Other strings are still not numbers
        assertInvalid(() -> type.read(ConfigElement.of("infinite")));
    }

    @Test
    void doubleRangeTextAcceptsInfinity(){
        ValueType<DoubleRange> type = ValueTypes.doubleRangeType(-Double.MAX_VALUE, Double.POSITIVE_INFINITY);
        roundTrip(type, new DoubleRange(0, Double.POSITIVE_INFINITY));
        roundTrip(type, new DoubleRange(Double.NEGATIVE_INFINITY, 5));
        assertEquals("0.0..Infinity", type.toText(new DoubleRange(0, Double.POSITIVE_INFINITY)));
        for(String text : new String[]{"0..inf", "0..+inf", "0 to Infinity", "0..+Infinity"})
            assertEquals(Double.POSITIVE_INFINITY, type.parseText(text).max(), text);
        for(String text : new String[]{"-inf..0", "-Infinity..0", "-Infinity to 0"})
            assertEquals(Double.NEGATIVE_INFINITY, type.parseText(text).min(), text);
        assertInvalid(() -> type.parseText("inf..0"));
    }

    @Test
    void doubleRangeRejectsNaN(){
        ValueType<DoubleRange> type = ValueTypes.doubleRangeType(-10, 10);
        ConfigTable table = ConfigTable.inline();
        table.put("min", ConfigElement.of(Double.NaN));
        table.put("max", ConfigElement.of(1.0));
        assertEquals("'NaN' is not a number", message(() -> type.read(table)));
        assertEquals("'NaN' is not a number", message(() -> type.parseText("NaN..1")));
        assertEquals("'NaN' is not a number", message(() -> type.parseText("0..nan")));
    }

    @Test
    void errorMessageNamesTheProblem(){
        ValueType<Integer> type = ValueTypes.intType();
        assertTrue(message(() -> type.read(ConfigElement.of("abc"))).startsWith("Expected a whole number"));
        assertTrue(message(() -> type.read(ConfigElement.of(true))).contains("whole number"));
    }

    @Test
    void networkDecodeFailsOnTruncatedData(){
        ValueType<Integer> type = ValueTypes.intType();
        PapyrusBuffer buffer = PapyrusBuffer.wrap(new byte[]{1, 2});
        assertThrows(IllegalStateException.class, () -> type.decode(buffer));
    }
}
