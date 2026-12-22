package com.supermartijn642.papyrus.core.format;

import com.supermartijn642.papyrus.api.element.ConfigArray;
import com.supermartijn642.papyrus.api.element.ConfigElement;
import com.supermartijn642.papyrus.api.element.ConfigTable;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class TomlFormatTest {

    private static ConfigTable read(String text) throws ConfigParseException{
        return TomlFormat.INSTANCE.read(text);
    }

    private static ConfigParseException fails(String text){
        return assertThrows(ConfigParseException.class, () -> read(text));
    }

    private static void assertFailsAt(String text, int line, int column){
        String problem = failsAt(text, line, column);
        assertNull(problem, problem);
    }

    private static String failsAt(String text, int line, int column){
        try{
            read(text);
            return "No error for: " + text;
        }catch(ConfigParseException e){
            if(e.getLine() == line && e.getColumn() == column)
                return null;
            return "Wrong position for '" + text.replace("\n", "\\n") + "', expected " + line + ":" + column + " but got: " + e.getMessage();
        }
    }

    @Test
    public void extension(){
        assertEquals("toml", TomlFormat.INSTANCE.getExtension());
    }

    @Test
    public void emptyAndComments() throws Exception{
        assertTrue(read("").isEmpty());
        assertTrue(read("# only a comment\n\n   \n").isEmpty());
    }

    @Test
    public void keys() throws Exception{
        ConfigTable table = read("""
            bare = 1
            bare-key_1 = 2
            "quoted key" = 3
            'literal key' = 4
            "" = 5
            a.b.c = 6
            site."google.com" = 7
            """);
        assertEquals(1, table.get("bare").asLong());
        assertEquals(2, table.get("bare-key_1").asLong());
        assertEquals(3, table.get("quoted key").asLong());
        assertEquals(4, table.get("literal key").asLong());
        assertEquals(5, table.get("").asLong());
        assertEquals(6, table.get(new String[]{"a", "b", "c"}).asLong());
        assertEquals(7, table.get(new String[]{"site", "google.com"}).asLong());
    }

    @Test
    public void strings() throws Exception{
        ConfigTable table = read("""
            basic = "tab\\there \\"quoted\\" \\\\ \\u00E9 \\U0001F600"
            literal = 'C:\\Users\\no\\escapes'
            multi = \"\"\"
            first
            second \\
               third\"\"\"
            multiLiteral = '''
            raw \\n text
            two'''
            """);
        assertEquals("tab\there \"quoted\" \\ \u00E9 \uD83D\uDE00", table.get("basic").asString());
        assertEquals("C:\\Users\\no\\escapes", table.get("literal").asString());
        assertEquals("first\nsecond third", table.get("multi").asString());
        assertEquals("raw \\n text\ntwo", table.get("multiLiteral").asString());
    }

    @Test
    public void integers() throws Exception{
        ConfigTable table = read("""
            plain = 42
            plus = +17
            minus = -17
            zero = 0
            underscores = 1_000_000
            hex = 0xDEAD_beef
            octal = 0o755
            binary = 0b1101
            """);
        assertEquals(42, table.get("plain").asLong());
        assertEquals(17, table.get("plus").asLong());
        assertEquals(-17, table.get("minus").asLong());
        assertEquals(0, table.get("zero").asLong());
        assertEquals(1000000, table.get("underscores").asLong());
        assertEquals(0xDEADBEEFL, table.get("hex").asLong());
        assertEquals(493, table.get("octal").asLong());
        assertEquals(13, table.get("binary").asLong());
        assertTrue(table.get("plain").isInteger());
    }

    @Test
    public void floats() throws Exception{
        ConfigTable table = read("""
            a = 3.14
            b = -0.5
            c = 1e3
            d = 6.626e-34
            e = 5_0.0_1
            f = inf
            g = -inf
            h = +inf
            i = nan
            j = 1.0
            """);
        assertEquals(3.14, table.get("a").asDouble());
        assertEquals(-0.5, table.get("b").asDouble());
        assertEquals(1000.0, table.get("c").asDouble());
        assertEquals(6.626e-34, table.get("d").asDouble());
        assertEquals(50.01, table.get("e").asDouble());
        assertEquals(Double.POSITIVE_INFINITY, table.get("f").asDouble());
        assertEquals(Double.NEGATIVE_INFINITY, table.get("g").asDouble());
        assertEquals(Double.POSITIVE_INFINITY, table.get("h").asDouble());
        assertTrue(Double.isNaN(table.get("i").asDouble()));
        assertTrue(table.get("j").isDecimal());
        assertFalse(table.get("j").isInteger());
    }

    @Test
    public void booleans() throws Exception{
        ConfigTable table = read("t = true\nf = false\n");
        assertTrue(table.get("t").isBoolean());
        assertTrue(table.get("t").asBoolean());
        assertFalse(table.get("f").asBoolean());
    }

    @Test
    public void datesAreStrings() throws Exception{
        ConfigTable table = read("""
            odt = 1979-05-27T07:32:00Z
            odt2 = 1979-05-27 07:32:00.999+01:00
            ldt = 1979-05-27T07:32:00
            ld = 1979-05-27
            lt = 07:32:00
            """);
        assertEquals("1979-05-27T07:32:00Z", table.get("odt").asString());
        assertEquals("1979-05-27 07:32:00.999+01:00", table.get("odt2").asString());
        assertEquals("1979-05-27T07:32:00", table.get("ldt").asString());
        assertEquals("1979-05-27", table.get("ld").asString());
        assertEquals("07:32:00", table.get("lt").asString());
    }

    @Test
    public void arrays() throws Exception{
        ConfigTable table = read("""
            ints = [1, 2, 3]
            empty = []
            nested = [[1, 2], ["a", "b"]]
            mixed = [1, "two", 3.0, true]
            trailing = [1, 2, ]
            multi = [
                # A comment inside
                "a",
                "b", # Another one
                "c",
            ]
            """);
        ConfigArray ints = table.get("ints").asArray();
        assertEquals(3, ints.size());
        assertEquals(2, ints.get(1).asLong());
        assertTrue(table.get("empty").asArray().isEmpty());
        assertEquals(2, table.get("nested").asArray().size());
        assertEquals("b", table.get("nested").asArray().get(1).asArray().get(1).asString());
        ConfigArray mixed = table.get("mixed").asArray();
        assertEquals(4, mixed.size());
        assertEquals("two", mixed.get(1).asString());
        assertTrue(mixed.get(2).isDecimal());
        assertTrue(mixed.get(3).asBoolean());
        assertEquals(2, table.get("trailing").asArray().size());
        assertEquals(3, table.get("multi").asArray().size());
        assertEquals("c", table.get("multi").asArray().get(2).asString());
    }

    @Test
    public void inlineTables() throws Exception{
        ConfigTable table = read("""
            point = { x = 1, y = 2 }
            empty = {}
            nested = { a = { b = [1, { c = true }] }, "d e" = "f" }
            dotted = { a.b = 1 }
            """);
        ConfigTable point = table.get("point").asTable();
        assertFalse(point.isSection());
        assertEquals(1, point.get("x").asLong());
        assertEquals(2, point.get("y").asLong());
        assertTrue(table.get("empty").asTable().isEmpty());
        assertTrue(table.get(new String[]{"nested", "a", "b"}).asArray().get(1).asTable().get("c").asBoolean());
        assertEquals("f", table.get(new String[]{"nested", "d e"}).asString());
        assertEquals(1, table.get(new String[]{"dotted", "a", "b"}).asLong());
    }

    @Test
    public void sectionTables() throws Exception{
        ConfigTable table = read("""
            top = 1

            [a]
            x = 2

            [a.b]
            y = 3

            [ "c d" . e ]
            z = 4

            [f]
            [a.g]
            """);
        assertEquals(1, table.get("top").asLong());
        assertTrue(table.get("a").asTable().isSection());
        assertEquals(2, table.get(new String[]{"a", "x"}).asLong());
        assertEquals(3, table.get(new String[]{"a", "b", "y"}).asLong());
        assertTrue(table.get(new String[]{"a", "b"}).asTable().isSection());
        assertEquals(4, table.get(new String[]{"c d", "e", "z"}).asLong());
        assertTrue(table.get("f").asTable().isEmpty());
        assertTrue(table.get(new String[]{"a", "g"}).asTable().isEmpty());
    }

    @Test
    public void superTableDefinedAfterChild() throws Exception{
        ConfigTable table = read("""
            [a.b]
            y = 3

            [a]
            x = 2
            """);
        assertEquals(2, table.get(new String[]{"a", "x"}).asLong());
        assertEquals(3, table.get(new String[]{"a", "b", "y"}).asLong());
    }

    @Test
    public void arraysOfTables() throws Exception{
        ConfigTable table = read("""
            [[products]]
            name = "Hammer"
            sku = 738594937

            [[products]]

            [[products]]
            name = "Nail"

            [[products.tags]]
            id = 1

            [[products.tags]]
            id = 2
            """);
        ConfigArray products = table.get("products").asArray();
        assertEquals(3, products.size());
        assertEquals("Hammer", products.get(0).asTable().get("name").asString());
        assertTrue(products.get(1).asTable().isEmpty());
        assertEquals("Nail", products.get(2).asTable().get("name").asString());
        ConfigArray tags = products.get(2).asTable().get("tags").asArray();
        assertEquals(2, tags.size());
        assertEquals(2, tags.get(1).asTable().get("id").asLong());
        assertFalse(products.get(0).asTable().isSection());
    }

    @Test
    public void commentsBecomeKeyComments() throws Exception{
        ConfigTable table = read("""
            # The header of the file

            # First line
            # Second line
            key = 1
            other = 2 # Trailing comments are dropped

            # About the section
            [section]
            # About inner
            inner = 3
            """);
        assertEquals("First line\nSecond line", table.getComment("key"));
        assertNull(table.getComment("other"));
        assertEquals("About the section", table.getComment("section"));
        assertEquals("About inner", table.get("section").asTable().getComment("inner"));
    }

    @Test
    public void commentsKeepIndentationOut() throws Exception{
        ConfigTable table = read("[a]\n    # Indented comment\n    x = 1\n");
        assertEquals("Indented comment", table.get("a").asTable().getComment("x"));
    }

    @Test
    public void windowsLineEndings() throws Exception{
        ConfigTable table = read("# Comment\r\na = 1\r\n\r\n[b]\r\nc = \"x\"\r\n");
        assertEquals(1, table.get("a").asLong());
        assertEquals("Comment", table.getComment("a"));
        assertEquals("x", table.get(new String[]{"b", "c"}).asString());
    }

    @Test
    public void duplicateKeyIsAnError(){
        assertFailsAt("a = 1\na = 2\n", 2, 1);
        assertFailsAt("a = 1\n\"a\" = 2\n", 2, 1);
        assertFailsAt("[t]\nx = 1\nx = 2\n", 3, 1);
        assertFailsAt("a = { x = 1, x = 2 }\n", 1, 14);
    }

    @Test
    public void redefinedTableIsAnError(){
        assertFailsAt("[a]\nx = 1\n[a]\n", 3, 1);
        assertFailsAt("[a.b]\n[a]\n[a.b]\n", 3, 1);
        assertFailsAt("a = 1\n[a]\n", 2, 1);
        assertFailsAt("a = { x = 1 }\n[a]\n", 2, 1);
        assertFailsAt("a = { x = 1 }\n[a.y]\n", 2, 1);
        assertFailsAt("a = [1]\n[[a]]\n", 2, 1);
    }

    @Test
    public void syntaxErrorsHavePositions(){
        StringBuilder problems = new StringBuilder();
        String[] results = {
            failsAt("a = \n", 1, 5),
            failsAt("a 1\n", 1, 3),
            failsAt("a = 1 b = 2\n", 1, 7),
            failsAt("a = [1, 2\n", 1, 5),
            failsAt("\n\na = \"unterminated\n", 3, 5),
            failsAt("[a\nx = 1\n", 1, 3),
            failsAt("a = 01\n", 1, 5),
            failsAt("a = 1__0\n", 1, 5),
            failsAt("= 1\n", 1, 1),
            failsAt("a = tru\n", 1, 5)
        };
        for(String result : results)
            if(result != null)
                problems.append(result).append('\n');
        assertEquals("", problems.toString());
    }

    @Test
    public void strictParserRejectsUnknownEscapes(){
        ConfigParseException e = assertThrows(ConfigParseException.class, () -> new TomlParser("a = \"\\q\"\n", false).parse());
        assertEquals(1, e.getLine());
        assertEquals(6, e.getColumn());
    }

    @Test
    public void unknownEscapesInOldFilesAreKeptAsTyped() throws Exception{
        // 1.1.x wrote backslashes without escaping them
        // Known escapes still count
        assertEquals("C:\new\\q", read("a = \"C:\\new\\q\"\n").get("a").asString());
        assertEquals("\\q", read("a = \"\\q\"\n").get("a").asString());
        assertEquals("x\\y", read("a = \"x\\y\"\n").get("a").asString());
    }

    @Test
    public void trailingCommaInInlineTableIsAccepted() throws Exception{
        assertEquals(1, read("a = {x = 1,}\n").get(new String[]{"a", "x"}).asLong());
    }

    @Test
    public void errorMessageNamesLineAndColumn(){
        ConfigParseException e = fails("a = 1\nb\n");
        assertTrue(e.getMessage().contains("line 2"), e.getMessage());
    }

    @Test
    public void controlCharactersAreRejected(){
        fails("a = \"x\u0001y\"\n");
        fails("a = 'x\ny'\n");
        fails("a = \"x\ny\"\n");
    }

    @Test
    public void deepNestingDoesNotOverflowTheStack(){
        String open = "[".repeat(100000);
        assertThrows(ConfigParseException.class, () -> read("a = " + open + "\n"));
        String inline = "{ a = ".repeat(100000);
        assertThrows(ConfigParseException.class, () -> read("a = " + inline + "\n"));
    }

    @Test
    public void readsLegacyFile() throws Exception{
        // As 1.1.x wrote it: indented, hint lines, unescaped strings, a space in one key, blank lines in between
        String text = """
            [general]

                #Whether the thing is on
                enabled = true

                #The path to use
                #Allowed values: anything
                path = "C:\\Users\\steve\\config"

                #A list
                list = [1, 2, 3]

                #A decimal
                ratio = 0.75

                "some key" = "value"

                [general.nested]

                    #Deep value
                    deep = 12

            [other]

                big = 123456789012
            """;
        ConfigTable table = read(text);
        ConfigTable general = table.get("general").asTable();
        assertTrue(general.get("enabled").asBoolean());
        assertEquals("Whether the thing is on", general.getComment("enabled"));
        assertEquals("C:\\Users\\steve\\config", general.get("path").asString());
        assertEquals("The path to use\nAllowed values: anything", general.getComment("path"));
        assertEquals(3, general.get("list").asArray().size());
        assertEquals(0.75, general.get("ratio").asDouble());
        assertEquals("value", general.get("some key").asString());
        assertEquals(12, table.get(new String[]{"general", "nested", "deep"}).asLong());
        assertEquals(123456789012L, table.get(new String[]{"other", "big"}).asLong());
    }

    @Test
    public void readsLegacyDoubleSpellings() throws Exception{
        ConfigTable table = read("a = Infinity\nb = -Infinity\nc = NaN\nd = 1.0E10\n");
        assertEquals(Double.POSITIVE_INFINITY, table.get("a").asDouble());
        assertEquals(Double.NEGATIVE_INFINITY, table.get("b").asDouble());
        assertTrue(Double.isNaN(table.get("c").asDouble()));
        assertEquals(1.0E10, table.get("d").asDouble());
    }

    // The writer

    private static ConfigTable sample(){
        ConfigTable root = ConfigTable.section();
        root.put("name", ConfigElement.of("Steve"));
        root.setComment("name", "The name");
        root.put("count", ConfigElement.of(3));
        root.put("ratio", ConfigElement.of(2.0));
        root.put("on", ConfigElement.of(true));
        ConfigTable sub = ConfigTable.section();
        sub.put("x", ConfigElement.of(-1));
        sub.setComment("x", "First line\nSecond line");
        ConfigTable deep = ConfigTable.section();
        deep.put("y", ConfigElement.of("deep"));
        sub.put("deep", deep);
        sub.setComment("deep", "A deeper section");
        root.put("sub", sub);
        root.setComment("sub", "The section");
        return root;
    }

    @Test
    public void writerOutput(){
        String expected = """
            # Header line one
            # Header line two

            # The name
            name = "Steve"

            count = 3

            ratio = 2.0

            on = true

            # The section
            [sub]
                # First line
                # Second line
                x = -1

                # A deeper section
                [sub.deep]
                    y = "deep"
            """;
        assertEquals(expected, TomlFormat.INSTANCE.write(sample(), "Header line one\nHeader line two"));
    }

    @Test
    public void writerRoundTrip() throws Exception{
        ConfigTable original = sample();
        String text = TomlFormat.INSTANCE.write(original, "Header");
        ConfigTable back = read(text);
        assertEquals(original, back);
        assertEquals("The name", back.getComment("name"));
        assertEquals("The section", back.getComment("sub"));
        assertEquals("First line\nSecond line", back.get("sub").asTable().getComment("x"));
        assertEquals("A deeper section", back.get("sub").asTable().getComment("deep"));
        assertEquals(text, TomlFormat.INSTANCE.write(back, "Header"));
    }

    @Test
    public void writerEmptyTable(){
        assertEquals("", TomlFormat.INSTANCE.write(ConfigTable.section(), null));
        assertEquals("# Only a header\n", TomlFormat.INSTANCE.write(ConfigTable.section(), "Only a header"));
    }

    @Test
    public void writerEscapesStrings() throws Exception{
        ConfigTable root = ConfigTable.section();
        String nasty = "quote \" backslash \\ tab \t newline \n cr \r bell \u0007 del \u007F unicode \u00E9 emoji \uD83D\uDE00 #hash";
        root.put("s", ConfigElement.of(nasty));
        String text = TomlFormat.INSTANCE.write(root, null);
        assertTrue(text.startsWith("s = \"quote \\\" backslash \\\\ tab \\t newline \\n cr \\r bell \\u0007 del \\u007F unicode \u00E9"), text);
        assertEquals(nasty, read(text).get("s").asString());
    }

    @Test
    public void writerQuotesKeys() throws Exception{
        ConfigTable root = ConfigTable.section();
        root.put("plain-key_1", ConfigElement.of(1));
        root.put("with space", ConfigElement.of(2));
        root.put("dot.ted", ConfigElement.of(3));
        root.put("", ConfigElement.of(4));
        root.put("quote\"d", ConfigElement.of(5));
        root.put("na\u00EFve", ConfigElement.of(6));
        String text = TomlFormat.INSTANCE.write(root, null);
        assertTrue(text.contains("plain-key_1 = 1"), text);
        assertTrue(text.contains("\"with space\" = 2"), text);
        assertTrue(text.contains("\"dot.ted\" = 3"), text);
        assertTrue(text.contains("\"\" = 4"), text);
        assertTrue(text.contains("\"quote\\\"d\" = 5"), text);
        assertEquals(root, read(text));
    }

    @Test
    public void writerDoubles() throws Exception{
        ConfigTable root = ConfigTable.section();
        root.put("whole", ConfigElement.of(5.0));
        root.put("small", ConfigElement.of(1.0E-7));
        root.put("big", ConfigElement.of(1.0E22));
        root.put("neg", ConfigElement.of(-0.5));
        root.put("inf", ConfigElement.of(Double.POSITIVE_INFINITY));
        root.put("ninf", ConfigElement.of(Double.NEGATIVE_INFINITY));
        root.put("nan", ConfigElement.of(Double.NaN));
        root.put("int", ConfigElement.of(7));
        String text = TomlFormat.INSTANCE.write(root, null);
        assertTrue(text.contains("whole = 5.0\n"), text);
        assertTrue(text.contains("inf = inf\n"), text);
        assertTrue(text.contains("ninf = -inf\n"), text);
        assertTrue(text.contains("nan = nan\n"), text);
        assertTrue(text.contains("int = 7\n"), text);
        ConfigTable back = read(text);
        assertEquals(root, back);
        assertTrue(back.get("whole").isDecimal());
        assertTrue(back.get("int").isInteger());
    }

    @Test
    public void writerArrays() throws Exception{
        ConfigTable root = ConfigTable.section();
        ConfigArray small = new ConfigArray();
        small.add(ConfigElement.of(1));
        small.add(ConfigElement.of(2));
        root.put("small", small);
        root.put("empty", new ConfigArray());
        ConfigArray nested = new ConfigArray();
        nested.add(small.copy());
        nested.add(new ConfigArray());
        root.put("nested", nested);
        ConfigArray mixed = new ConfigArray();
        mixed.add(ConfigElement.of("a"));
        mixed.add(ConfigElement.of(1));
        mixed.add(ConfigElement.of(true));
        mixed.add(ConfigElement.of(1.5));
        root.put("mixed", mixed);
        ConfigArray longer = new ConfigArray();
        for(int i = 0; i < 12; i++)
            longer.add(ConfigElement.of("element number " + i));
        root.put("longer", longer);
        ConfigArray tables = new ConfigArray();
        ConfigTable one = ConfigTable.inline();
        one.put("id", ConfigElement.of(1));
        one.put("name", ConfigElement.of("a b"));
        tables.add(one);
        tables.add(ConfigTable.inline());
        root.put("tables", tables);

        String text = TomlFormat.INSTANCE.write(root, null);
        assertTrue(text.contains("small = [1, 2]\n"), text);
        assertTrue(text.contains("empty = []\n"), text);
        assertTrue(text.contains("nested = [[1, 2], []]\n"), text);
        assertTrue(text.contains("mixed = [\"a\", 1, true, 1.5]\n"), text);
        assertTrue(text.contains("longer = [\n    \"element number 0\",\n"), text);
        assertTrue(text.contains("    \"element number 11\"\n]\n"), text);
        assertTrue(text.contains("tables = [\n    { id = 1, name = \"a b\" },\n    {}\n]\n"), text);
        assertEquals(root, read(text));
    }

    @Test
    public void writerInlineAndSectionTables() throws Exception{
        ConfigTable root = ConfigTable.section();
        ConfigTable inline = ConfigTable.inline();
        inline.put("a", ConfigElement.of(1));
        ConfigTable innerInline = ConfigTable.inline();
        innerInline.put("b", ConfigElement.of("x"));
        inline.put("inner", innerInline);
        root.put("point", inline);
        ConfigTable section = ConfigTable.section();
        section.put("k", ConfigElement.of(2));
        ConfigTable sectionWithInline = ConfigTable.inline();
        sectionWithInline.put("z", ConfigElement.of(3));
        section.put("inl", sectionWithInline);
        root.put("sec", section);
        ConfigTable emptySection = ConfigTable.section();
        root.put("emptySec", emptySection);

        String text = TomlFormat.INSTANCE.write(root, null);
        assertTrue(text.contains("point = { a = 1, inner = { b = \"x\" } }\n"), text);
        assertTrue(text.contains("\n[sec]\n    k = 2\n\n    inl = { z = 3 }\n"), text);
        assertTrue(text.contains("[emptySec]"), text);
        ConfigTable back = read(text);
        assertEquals(root, back);
        assertFalse(back.get("point").asTable().isSection());
        assertTrue(back.get("sec").asTable().isSection());
        assertTrue(back.get("emptySec").asTable().isSection());
    }

    @Test
    public void writerCommentsOnEveryKind() throws Exception{
        ConfigTable root = ConfigTable.section();
        ConfigArray array = new ConfigArray();
        array.add(ConfigElement.of(1));
        root.put("arr", array);
        root.setComment("arr", "An array");
        ConfigTable inline = ConfigTable.inline();
        inline.put("a", ConfigElement.of(1));
        root.put("inl", inline);
        root.setComment("inl", "Inline table\n\nAfter an empty line");
        String text = TomlFormat.INSTANCE.write(root, null);
        ConfigTable back = read(text);
        assertEquals("An array", back.getComment("arr"));
        assertEquals("Inline table\n\nAfter an empty line", back.getComment("inl"));
    }

    @Test
    public void writerCommentsWithCarriageReturnsAndControlCharacters() throws Exception{
        ConfigTable root = ConfigTable.section();
        root.put("a", ConfigElement.of(1));
        root.put("b", ConfigElement.of(2));
        root.put("c", ConfigElement.of(3));
        root.setComment("a", "line one\rline two");
        root.setComment("b", "crlf one\r\ncrlf two");
        root.setComment("c", "bell" + (char)7 + "and" + (char)0x7F + "delete");
        String text = TomlFormat.INSTANCE.write(root, "head\rer");
        assertFalse(text.contains("\r"), "no carriage returns are written");
        assertTrue(text.contains("# line one\n# line two\n"), text);
        assertTrue(text.contains("# crlf one\n# crlf two\n"), text);
        assertTrue(text.contains("# bell and delete\n"), text);
        ConfigTable back = read(text);
        assertEquals(1, back.get("a").asLong());
        assertEquals(2, back.get("b").asLong());
        assertEquals(3, back.get("c").asLong());
        assertEquals("line one\nline two", back.getComment("a"));
        assertEquals("crlf one\ncrlf two", back.getComment("b"));
        assertEquals("bell and delete", back.getComment("c"));
    }

    @Test
    public void writerRootValuesBeforeSections() throws Exception{
        ConfigTable root = ConfigTable.section();
        ConfigTable section = ConfigTable.section();
        section.put("a", ConfigElement.of(1));
        root.put("sec", section);
        root.put("late", ConfigElement.of(2));
        String text = TomlFormat.INSTANCE.write(root, null);
        assertTrue(text.indexOf("late = 2") < text.indexOf("[sec]"), text);
        ConfigTable back = read(text);
        assertEquals(2, back.get("late").asLong());
        assertEquals(1, back.get(new String[]{"sec", "a"}).asLong());
    }

    @Test
    public void writerSectionsWithKeysThatNeedQuoting() throws Exception{
        ConfigTable root = ConfigTable.section();
        ConfigTable section = ConfigTable.section();
        ConfigTable child = ConfigTable.section();
        child.put("v", ConfigElement.of(1));
        section.put("child key", child);
        root.put("my section", section);
        String text = TomlFormat.INSTANCE.write(root, null);
        assertTrue(text.contains("[\"my section\".\"child key\"]"), text);
        assertEquals(root, read(text));
    }

    @Test
    public void unicodeSurvivesARoundTrip() throws Exception{
        ConfigTable root = ConfigTable.section();
        root.put("s", ConfigElement.of("\u00E9\u4E2D\uD83D\uDE00"));
        root.setComment("s", "Commentaire \u00E9");
        ConfigTable back = read(TomlFormat.INSTANCE.write(root, "En-t\u00EAte"));
        assertEquals("\u00E9\u4E2D\uD83D\uDE00", back.get("s").asString());
        assertEquals("Commentaire \u00E9", back.getComment("s"));
    }

    @Test
    public void roundTripOfParsedDocument() throws Exception{
        String text = """
            # The first
            a = 1

            # Table comment
            [t]
            # Inner comment
            b = [1, 2, 3]
            c = { d = 1, e = "x" }

            [t.u]
            f = 1.5

            [[list]]
            g = 1

            [[list]]
            g = 2
            """;
        ConfigTable parsed = read(text);
        String written = TomlFormat.INSTANCE.write(parsed, "H");
        ConfigTable again = read(written);
        assertEquals(parsed, again);
        assertEquals("The first", again.getComment("a"));
        assertEquals("Table comment", again.getComment("t"));
        assertEquals("Inner comment", again.get("t").asTable().getComment("b"));
    }
}
