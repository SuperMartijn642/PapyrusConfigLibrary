package com.supermartijn642.papyrus.core.types;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.element.ConfigArray;
import com.supermartijn642.papyrus.api.element.ConfigElement;
import com.supermartijn642.papyrus.api.element.ConfigTable;
import com.supermartijn642.papyrus.api.type.CompoundType;
import com.supermartijn642.papyrus.api.type.InvalidValueException;
import com.supermartijn642.papyrus.api.type.PapyrusBuffer;
import com.supermartijn642.papyrus.api.type.ValueType;
import com.supermartijn642.papyrus.api.type.ValueTypes;
import com.supermartijn642.papyrus.api.value.DoubleRange;
import com.supermartijn642.papyrus.api.value.IntRange;
import com.supermartijn642.papyrus.api.value.Size;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.supermartijn642.papyrus.core.types.TypeAsserts.assertInvalid;
import static com.supermartijn642.papyrus.core.types.TypeAsserts.message;
import static com.supermartijn642.papyrus.core.types.TypeAsserts.roundTrip;
import static org.junit.jupiter.api.Assertions.*;

class StructureTypesTest {

    // Ranges and sizes

    @Test
    void intRanges(){
        ValueType<IntRange> type = ValueTypes.intRangeType(0, 100);
        roundTrip(type, new IntRange(3, 8));
        roundTrip(type, new IntRange(5, 5));
        ConfigTable table = type.write(new IntRange(3, 8)).asTable();
        assertFalse(table.isSection(), "ranges are inline tables");
        assertEquals(3, table.get("min").asLong());
        assertEquals(8, table.get("max").asLong());
        assertEquals(new IntRange(1, 2), type.parseText("1..2"));
        assertEquals(new IntRange(1, 2), type.parseText("1 to 2"));
        assertEquals(new IntRange(-4, -2), ValueTypes.intRangeType(-10, 10).parseText("-4..-2"));
        assertEquals("The minimum can't be larger than the maximum", message(() -> type.parseText("5..2")));
        assertInvalid(() -> type.parseText("1,2"));
        assertInvalid(() -> type.read(ConfigElement.of(true)));
        ConfigTable missing = ConfigTable.inline();
        missing.put("min", ConfigElement.of(1L));
        assertEquals("The field 'max' is missing", message(() -> type.read(missing)));
        assertTrue(type.validate(new IntRange(0, 100)).isEmpty());
        assertFalse(type.validate(new IntRange(-1, 5)).isEmpty());
        assertEquals(new IntRange(0, 100), type.correct(new IntRange(-5, 500)));
        assertThrows(IllegalArgumentException.class, () -> ValueTypes.intRangeType(5, 1));
    }

    @Test
    void doubleRanges(){
        ValueType<DoubleRange> type = ValueTypes.doubleRangeType(0, 10);
        roundTrip(type, new DoubleRange(0.25, 2.5));
        assertEquals(new DoubleRange(0.5, 2), type.parseText("0.5..2"));
        assertEquals(new DoubleRange(1, 2), type.read(type.write(new DoubleRange(1, 2))));
        assertEquals(new DoubleRange(0, 10), type.correct(new DoubleRange(-1, 11)));
        assertInvalid(() -> type.parseText("2..0.5"));
    }

    @Test
    void sizes(){
        ValueType<Size> type = ValueTypes.sizeType(6, 9);
        roundTrip(type, new Size(3, 9));
        assertEquals("3x9", type.write(new Size(3, 9)).asString());
        assertEquals(new Size(4, 5), type.parseText(" 4 X 5 "));
        ConfigTable table = ConfigTable.inline();
        table.put("rows", ConfigElement.of(2L));
        table.put("columns", ConfigElement.of(3L));
        assertEquals(new Size(2, 3), type.read(table));
        assertInvalid(() -> type.parseText("0x3"));
        assertInvalid(() -> type.parseText("3"));
        assertInvalid(() -> type.read(ConfigElement.of(3L)));
        assertTrue(type.validate(new Size(6, 9)).isEmpty());
        assertEquals(2, type.validate(new Size(7, 10)).size());
        assertEquals(new Size(6, 9), type.correct(new Size(7, 10)));
    }

    // Lists

    @Test
    void lists(){
        ValueType<List<Integer>> type = ValueTypes.listType(ValueTypes.intType(0, 9), 1, 3, false);
        roundTrip(type, List.of(1, 2, 3));
        roundTrip(type, List.of(7));
        ConfigArray array = type.write(List.of(4, 5)).asArray();
        assertEquals(2, array.size());
        assertEquals("[4, 5]", type.toText(List.of(4, 5)));
        assertEquals(List.of(4, 5), type.parseText("4, 5"), "brackets are optional");
        assertEquals(List.of(), type.parseText("[]"));
        assertEquals(List.of(4, 5), type.parseText(" [ 4 , 5 ] "));
        assertTrue(type.areEqual(List.of(1, 2), List.of(1, 2)));
        assertFalse(type.areEqual(List.of(1, 2), List.of(2, 1)));
        assertEquals("Entries: Range: 0 to 9. Size: 1 to 3", type.getHint());
    }

    @Test
    void listReadsNameTheBadEntryAndKeepTheRest(){
        ValueType<List<Integer>> type = ValueTypes.listType(ValueTypes.intType(), 0, 10, false);
        InvalidValueException notAList = assertThrows(InvalidValueException.class, () -> type.read(ConfigElement.of(5L)));
        assertNull(notAList.getPartialValue());
        ConfigArray array = new ConfigArray();
        array.add(ConfigElement.of(1L));
        array.add(ConfigElement.of("two"));
        array.add(ConfigElement.of(3L));
        array.add(ConfigElement.of(5.5));
        InvalidValueException e = assertThrows(InvalidValueException.class, () -> type.read(array));
        assertTrue(e.getMessage().contains("Entry 2: Expected a whole number"), e.getMessage());
        assertTrue(e.getMessage().contains("Entry 4: Must be a whole number"), e.getMessage());
        assertEquals(List.of(1, 3), e.getPartialValue(), "the readable entries are kept");
        assertEquals(e.getMessage(), e.getReason().getText());

        ConfigArray allBad = new ConfigArray();
        allBad.add(ConfigElement.of("x"));
        assertNull(assertThrows(InvalidValueException.class, () -> type.read(allBad)).getPartialValue(), "nothing to keep");
        assertTrue(message(() -> type.parseText("1, two")).startsWith("Entry 2: 'two' is not a whole number"), "text forms stay strict");
    }

    @Test
    void invalidValueExceptionPartialValue(){
        assertNull(new InvalidValueException("x").getPartialValue());
        assertNull(new InvalidValueException(Message.literal("x")).getPartialValue());
        InvalidValueException e = new InvalidValueException(Message.literal("x"), List.of(1));
        assertEquals(List.of(1), e.getPartialValue());
        assertEquals("x", e.getMessage());
    }

    @Test
    void listValidateAndCorrect(){
        ValueType<List<Integer>> type = ValueTypes.listType(ValueTypes.intType(0, 9), 1, 3, true);
        assertTrue(type.validate(List.of(1, 2)).isEmpty());
        assertEquals("Must have between 1 and 3 entries", type.validate(List.of()).get(0).getText());
        assertEquals("Entry 2: Must be between 0 and 9", type.validate(List.of(1, 20)).get(0).getText());
        assertEquals("Entry 2 is a duplicate", type.validate(List.of(1, 1)).get(0).getText());
        assertEquals(List.of(1, 9, 3), type.correct(List.of(1, 15, 1, 3, 4, 5)), "clamps, drops duplicates and trims to the maximum");
        assertNull(type.correct(List.of()), "too few entries can't be corrected");
        assertEquals(List.of(2), type.correct(List.of(2, 2)));
    }

    @Test
    void listsOfLists(){
        ValueType<List<List<String>>> type = ValueTypes.listType(ValueTypes.listType(ValueTypes.stringType(), 0, 5, false), 0, 5, false);
        List<List<String>> value = List.of(List.of("a", "b, c"), List.of(), List.of("[x", "\"q\""));
        roundTrip(type, value);
        assertEquals(List.of(List.of("a"), List.of("b", "c")), type.parseText("[[a], [b, c]]"));
    }

    @Test
    void listDecodeRejectsAbsurdSizes(){
        ValueType<List<Boolean>> type = ValueTypes.listType(ValueTypes.booleanType(), 0, Integer.MAX_VALUE, false);
        PapyrusBuffer buffer = new PapyrusBuffer();
        buffer.writeVarInt(Integer.MAX_VALUE);
        assertThrows(InvalidValueException.class, () -> type.decode(PapyrusBuffer.wrap(buffer.toByteArray())));
        PapyrusBuffer truncated = new PapyrusBuffer();
        truncated.writeVarInt(3);
        truncated.writeBoolean(true);
        assertThrows(IllegalStateException.class, () -> type.decode(PapyrusBuffer.wrap(truncated.toByteArray())));
    }

    // Compound types

    record Stack(String name, int count, List<String> tags) {
    }

    private static final CompoundType.Builder<Stack> BUILDER = CompoundType.builder("test:stack");
    private static final CompoundType.Field<Stack,String> NAME = BUILDER.field("name", ValueTypes.stringType(1, 10, null, null), Stack::name);
    private static final CompoundType.Field<Stack,Integer> COUNT = BUILDER.field("count", ValueTypes.intType(1, 64), Stack::count);
    private static final CompoundType.Field<Stack,List<String>> TAGS =
        BUILDER.field("tags", ValueTypes.listType(ValueTypes.stringType(), 0, 4, false), Stack::tags);
    private static final ValueType<Stack> STACK = BUILDER.build(values -> new Stack(values.get(NAME), values.get(COUNT), values.get(TAGS)));

    @Test
    void compoundRoundTrip(){
        assertEquals("test:stack", STACK.getId());
        roundTrip(STACK, new Stack("stone", 16, List.of("a", "b")));
        roundTrip(STACK, new Stack("x", 1, List.of()));
        ConfigTable table = STACK.write(new Stack("stone", 16, List.of("a"))).asTable();
        assertFalse(table.isSection());
        assertEquals("stone", table.get("name").asString());
        assertEquals(16, table.get("count").asLong());
        assertEquals(1, table.get("tags").asArray().size());
        assertEquals("{name = stone, count = 16, tags = [a]}", STACK.toText(new Stack("stone", 16, List.of("a"))));
    }

    @Test
    void compoundReads(){
        ConfigTable table = ConfigTable.inline();
        table.put("name", ConfigElement.of("dirt"));
        table.put("count", ConfigElement.of(3L));
        table.put("tags", new ConfigArray());
        table.put("unknown", ConfigElement.of(true));
        assertEquals(new Stack("dirt", 3, List.of()), STACK.read(table), "unknown keys are ignored");

        table.remove("count");
        assertEquals("The field 'count' is missing", message(() -> STACK.read(table)));
        table.put("count", ConfigElement.of("many"));
        assertTrue(message(() -> STACK.read(table)).startsWith("count: Expected a whole number"));
        assertInvalid(() -> STACK.read(ConfigElement.of("dirt")));

        assertEquals(new Stack("a b", 2, List.of("c")), STACK.parseText("{name = \"a b\", count = 2, tags = [c]}"));
        assertEquals(new Stack("a", 2, List.of("c", "d")), STACK.parseText("name = a, count = 2, tags = [c, d]"));
        assertEquals("The field 'tags' is missing", message(() -> STACK.parseText("{name = a, count = 2}")));
        assertInvalid(() -> STACK.parseText("{name}"));
    }

    @Test
    void compoundChecks(){
        Stack fine = new Stack("stone", 16, List.of("a"));
        assertTrue(STACK.validate(fine).isEmpty());

        Stack bad = new Stack("a very long name", 100, List.of("a", "b", "c", "d", "e"));
        List<Message> messages = STACK.validate(bad);
        assertEquals(3, messages.size());
        assertEquals("name: Must be between 1 and 10 characters long", messages.get(0).getText());
        assertEquals("count: Must be between 1 and 64", messages.get(1).getText());
        assertEquals("tags: Must have between 0 and 4 entries", messages.get(2).getText());

        assertSame(fine, STACK.correct(fine), "valid values come back as they are");
        assertEquals(new Stack("a very lon", 64, List.of("a", "b", "c", "d")), STACK.correct(bad));
        assertNull(STACK.correct(new Stack("", 1, List.of())), "an empty name can't be corrected");
        assertFalse(STACK.areEqual(fine, new Stack("stone", 15, List.of("a"))));
        assertTrue(STACK.areEqual(fine, new Stack("stone", 16, List.of("a"))));
        assertEquals("Fields: name (Length: 1 to 10), count (Range: 1 to 64), tags (Size: 0 to 4)", STACK.getHint());
    }

    @Test
    void compoundBuilderRejectsMistakes(){
        CompoundType.Builder<Stack> builder = CompoundType.builder("test:other");
        assertThrows(IllegalStateException.class, () -> builder.build(values -> null));
        builder.field("a", ValueTypes.intType(), Stack::count);
        assertThrows(IllegalArgumentException.class, () -> builder.field("a", ValueTypes.intType(), Stack::count));
        assertThrows(IllegalArgumentException.class, () -> builder.field("", ValueTypes.intType(), Stack::count));
        assertThrows(IllegalArgumentException.class, () -> builder.field("a=b", ValueTypes.intType(), Stack::count));
    }

    @Test
    void compoundConstructorFailuresAreInvalidValues(){
        CompoundType.Builder<Integer> builder = CompoundType.builder("test:positive");
        CompoundType.Field<Integer,Integer> number = builder.field("number", ValueTypes.intType(), Integer::intValue);
        ValueType<Integer> type = builder.build(values -> {
            if(values.get(number) < 0)
                throw new IllegalArgumentException("negative");
            return values.get(number);
        });
        ConfigTable table = ConfigTable.inline();
        table.put("number", ConfigElement.of(-1L));
        assertEquals("The value can't be made from its fields: negative", message(() -> type.read(table)));
        table.put("number", ConfigElement.of(4L));
        assertEquals(4, type.read(table));
    }

    @Test
    void compoundsInsideLists(){
        ValueType<List<Stack>> type = ValueTypes.listType(STACK, 0, 5, false);
        roundTrip(type, List.of(new Stack("a", 1, List.of("x", "y")), new Stack("b", 2, List.of())));
    }
}
