package com.supermartijn642.papyrus.core.types;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.element.ConfigElement;
import com.supermartijn642.papyrus.api.type.InvalidValueException;
import com.supermartijn642.papyrus.api.type.ValueType;
import com.supermartijn642.papyrus.api.type.ValueTypes;
import com.supermartijn642.papyrus.api.value.DurationUnit;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.regex.Pattern;

import static com.supermartijn642.papyrus.core.types.TypeAsserts.assertInvalid;
import static com.supermartijn642.papyrus.core.types.TypeAsserts.roundTrip;
import static org.junit.jupiter.api.Assertions.*;

class TextTypesTest {

    enum Mode {
        FAST, SLOW_DOWN
    }

    @Test
    void stringLengthAndPattern(){
        ValueType<String> type = ValueTypes.stringType(2, 5, Pattern.compile("[a-z]+"), Message.literal("Lowercase letters only"));
        roundTrip(type, "abc");
        assertTrue(type.validate("abc").isEmpty());
        assertEquals(1, type.validate("a").size());
        assertEquals("Must be between 2 and 5 characters long", type.validate("a").get(0).getText());
        assertEquals("Lowercase letters only", type.validate("AB").get(0).getText());
        assertEquals(2, type.validate("ABCDEFG").size());
        assertEquals("abcde", type.correct("abcdefg"), "too long strings are trimmed");
        assertNull(type.correct("ABC"), "a string that breaks the pattern can't be corrected");
        assertNull(type.correct("a"), "a string that is too short can't be corrected");
        assertEquals("Length: 2 to 5, Lowercase letters only", type.getHint());
        assertNull(ValueTypes.stringType().getHint());
        assertInvalid(() -> type.read(ConfigElement.of(5L)));
    }

    @Test
    void stringKeepsEverythingInText(){
        ValueType<String> type = ValueTypes.stringType();
        roundTrip(type, "");
        roundTrip(type, "with, comma and [brackets] and \"quotes\"");
        roundTrip(type, new String(new char[]{0xFC, 'n', 0xEF, 'c', 0xF6, 'd', 0xE9, ' ', 0x2713}));
    }

    @Test
    void enumsAreLowercaseAndReadInAnyCase(){
        ValueType<Mode> type = ValueTypes.enumType(Mode.class);
        roundTrip(type, Mode.FAST);
        roundTrip(type, Mode.SLOW_DOWN);
        assertEquals("slow_down", type.write(Mode.SLOW_DOWN).asString());
        assertEquals(Mode.SLOW_DOWN, type.read(ConfigElement.of("Slow_Down")));
        assertEquals(Mode.FAST, type.parseText(" fast "));
        assertEquals("Options: fast, slow_down", type.getHint());
        String message = assertThrows(InvalidValueException.class, () -> type.read(ConfigElement.of("medium"))).getMessage();
        assertEquals("'medium' is not one of: fast, slow_down", message);
        assertEquals(Mode.FAST, type.correct(Mode.FAST));
    }

    @Test
    void legacyEnumsKeepTheirName(){
        ValueType<Mode> type = LegacyTypes.uppercaseEnum(Mode.class);
        roundTrip(type, Mode.SLOW_DOWN);
        assertEquals("SLOW_DOWN", type.write(Mode.SLOW_DOWN).asString());
        assertEquals(Mode.FAST, type.read(ConfigElement.of("fast")), "reading is not case-sensitive");
        assertEquals("papyrus:legacy_enum", type.getId());
        assertThrows(IllegalArgumentException.class, TextTypesTest::enumOfNonEnum);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void enumOfNonEnum(){
        Class notAnEnum = String.class;
        new EnumType(notAnEnum, false);
    }

    @Test
    void colours(){
        ValueType<Integer> rgb = ValueTypes.colourType(false);
        ValueType<Integer> argb = ValueTypes.colourType(true);
        roundTrip(rgb, 0xFF336699);
        roundTrip(argb, 0x80336699);
        assertEquals("#336699", rgb.write(0xFF336699).asString());
        assertEquals("#80336699", argb.write(0x80336699).asString());
        assertEquals(0xFF336699, rgb.read(ConfigElement.of("#336699")));
        assertEquals(0xFF336699, argb.read(ConfigElement.of("336699")), "alpha is optional and the # too");
        assertEquals(0x80336699, argb.parseText("#80336699"));
        assertEquals(0xFF0000FF, rgb.read(ConfigElement.of(255L)), "without alpha, plain numbers up to 0xFFFFFF are RGB");
        assertEquals(0x000000FF, argb.read(ConfigElement.of(255L)), "with alpha, integers are ARGB as they are");
        assertEquals(0x00FF0000, argb.read(ConfigElement.of(0x00FF0000L)), "a transparent colour stays transparent");
        assertEquals(0x80336699, argb.read(ConfigElement.of(0x80336699L)));
        assertEquals(0xFF336699, rgb.read(ConfigElement.of(0x80336699L)), "without alpha, the alpha of an ARGB integer is dropped");
        assertInvalid(() -> rgb.parseText("#80336699"));
        assertInvalid(() -> rgb.parseText("#33669"));
        assertInvalid(() -> rgb.parseText("#33669G"));
        assertInvalid(() -> rgb.read(ConfigElement.of(true)));
        assertEquals(0xFF336699, rgb.correct(0x00336699), "without alpha the colour becomes opaque");
        assertTrue(rgb.areEqual(0xFF336699, 0x00336699), "alpha is ignored without alpha");
        assertFalse(argb.areEqual(0xFF336699, 0x00336699));
        assertEquals("Format: #RRGGBB", rgb.getHint());
    }

    @Test
    void durations(){
        ValueType<Long> ticks = ValueTypes.durationType(DurationUnit.TICKS, 0, 20 * 3600);
        ValueType<Long> millis = ValueTypes.durationType(DurationUnit.MILLISECONDS, 0, Long.MAX_VALUE);
        roundTrip(ticks, 0L);
        roundTrip(ticks, 1L);
        roundTrip(ticks, 20L * 90);
        roundTrip(millis, 1500L);
        roundTrip(millis, 90_061_001L);
        assertEquals("1h 30m", ticks.write(20L * 60 * 90).asString());
        assertEquals("1m 30s", ticks.write(20L * 90).asString());
        assertEquals("1t", ticks.write(1L).asString());
        assertEquals("1d 1h 1m 1s 1ms", millis.write(90_061_001L).asString());
        assertEquals(100L, ticks.parseText("5s"));
        assertEquals(20L * 90, ticks.parseText("1m 30s"));
        assertEquals(20L * 90, ticks.parseText("1M30S"));
        assertEquals(1L, ticks.parseText("50ms"));
        assertEquals(2L, ticks.parseText("2"), "plain numbers are in the unit");
        assertEquals(30L, ticks.read(ConfigElement.of(30L)), "plain numbers in files are in the unit too");
        assertEquals(30L, millis.parseText("30ms"));
        assertEquals(1500L, millis.parseText("1.5s"));
        assertInvalid(() -> ticks.parseText("5 seconds"));
        assertInvalid(() -> ticks.parseText(""));
        assertInvalid(() -> ticks.read(ConfigElement.of(true)));
        assertFalse(ticks.validate(-1L).isEmpty());
        assertEquals(20L * 3600, ticks.correct(1_000_000L));
        assertEquals(0L, ticks.correct(-4L));
        assertEquals("Format: 1h 30m, 5s, 20t or 500ms. Range: 0s to 1h", ticks.getHint());
    }

    @Test
    void identifiers(){
        ValueType<ResourceLocation> type = ValueTypes.identifierType();
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("papyrus", "some/path");
        roundTrip(type, id);
        assertEquals("papyrus:some/path", type.write(id).asString());
        assertEquals("minecraft:stone", type.parseText("stone").toString(), "no namespace means minecraft");
        assertInvalid(() -> type.parseText("Not Valid"));
        assertInvalid(() -> type.read(ConfigElement.of(1L)));
        assertInvalid(() -> type.read(ConfigElement.of("")));
        assertInvalid(() -> type.parseText("  "));
        assertInvalid(() -> type.parseText("minecraft:"));
    }

    @Test
    void stringCorrectNeverCutsASurrogatePair(){
        ValueType<String> type = ValueTypes.stringType(0, 10, null, null);
        String emoji = new String(Character.toChars(0x1F600));
        assertEquals("abcdefghi", type.correct("abcdefghi" + emoji), "the pair would be cut in half, so it is dropped whole");
        assertEquals("abcdefgh" + emoji, type.correct("abcdefgh" + emoji + "xyz"), "a pair that fits stays");
        assertEquals("abcdefghij", type.correct("abcdefghijk"));
    }
}
