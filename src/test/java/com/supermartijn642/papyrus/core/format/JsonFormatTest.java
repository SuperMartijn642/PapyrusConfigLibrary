package com.supermartijn642.papyrus.core.format;

import com.supermartijn642.papyrus.api.element.ConfigArray;
import com.supermartijn642.papyrus.api.element.ConfigElement;
import com.supermartijn642.papyrus.api.element.ConfigTable;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class JsonFormatTest {

    private static ConfigTable read(String text) throws ConfigParseException{
        return JsonFormat.INSTANCE.read(text);
    }

    @Test
    public void extension(){
        assertEquals("json", JsonFormat.INSTANCE.getExtension());
    }

    @Test
    public void readsLegacyFile() throws Exception{
        String text = """
            {
              "general": {
                "comment": "General settings",
                "enabled": {
                  "comment": "Whether the thing is on",
                  "value": true
                },
                "path": {
                  "comment": "The path",
                  "hint": "Allowed values: anything",
                  "value": "C:\\\\Users\\\\steve"
                },
                "list": {
                  "value": [1, 2, 3]
                },
                "ratio": {
                  "value": 0.75
                },
                "nested": {
                  "deep": {
                    "comment": "Deep",
                    "value": 12
                  }
                }
              },
              "top": {
                "value": "level"
              }
            }
            """;
        ConfigTable table = read(text);
        assertTrue(table.isSection());
        ConfigTable general = table.get("general").asTable();
        assertTrue(general.isSection());
        assertEquals("General settings", table.getComment("general"));
        assertFalse(general.contains("comment"));
        assertTrue(general.get("enabled").asBoolean());
        assertEquals("Whether the thing is on", general.getComment("enabled"));
        assertEquals("C:\\Users\\steve", general.get("path").asString());
        assertEquals("The path\nAllowed values: anything", general.getComment("path"));
        assertEquals(3, general.get("list").asArray().size());
        assertTrue(general.get("list").asArray().get(0).isInteger());
        assertEquals(0.75, general.get("ratio").asDouble());
        assertEquals(12, table.get(new String[]{"general", "nested", "deep"}).asLong());
        assertEquals("Deep", general.get("nested").asTable().getComment("deep"));
        assertEquals("level", table.get("top").asString());
    }

    @Test
    public void readsTableValues() throws Exception{
        ConfigTable table = read("{\"a\": {\"value\": {\"x\": 1, \"y\": [{\"z\": true}]}}}");
        ConfigTable value = table.get("a").asTable();
        assertEquals(1, value.get("x").asLong());
        assertTrue(value.get("y").asArray().get(0).asTable().get("z").asBoolean());
    }

    @Test
    public void readsLeniently() throws Exception{
        ConfigTable table = read("{ a: { value: 'single' }, b: { value: 1 } }");
        assertEquals("single", table.get("a").asString());
        assertEquals(1, table.get("b").asLong());
    }

    @Test
    public void readsEmptyFiles() throws Exception{
        assertTrue(read("").isEmpty());
        assertTrue(read("  \n").isEmpty());
        assertTrue(read("{}").isEmpty());
    }

    @Test
    public void skipsNulls() throws Exception{
        ConfigTable table = read("{\"a\": null, \"b\": {\"value\": 2}}");
        assertFalse(table.contains("a"));
        assertEquals(2, table.get("b").asLong());
    }

    @Test
    public void largeIntegersStayIntegers() throws Exception{
        ConfigTable table = read("{\"a\": {\"value\": 9007199254740993}, \"b\": {\"value\": 1.0}, \"c\": {\"value\": 1e3}}");
        assertTrue(table.get("a").isInteger());
        assertEquals(9007199254740993L, table.get("a").asLong());
        assertTrue(table.get("b").isDecimal());
        assertTrue(table.get("c").isDecimal());
    }

    @Test
    public void invalidFilesFail(){
        assertThrows(ConfigParseException.class, () -> read("["));
        assertThrows(ConfigParseException.class, () -> read("[1, 2]"));
        assertThrows(ConfigParseException.class, () -> read("{\"a\": }"));
        assertThrows(ConfigParseException.class, () -> read("{\"a\": 1} trailing"));
        assertThrows(ConfigParseException.class, () -> read("{\"a\": {\"value\": 1"));
        ConfigParseException e = assertThrows(ConfigParseException.class, () -> read("{\n\n  \"a\": ,\n}"));
        assertEquals(3, e.getLine());
    }

    @Test
    public void deepNestingFailsCleanly(){
        String deep = "{\"a\":".repeat(5000) + "1" + "}".repeat(5000);
        assertThrows(ConfigParseException.class, () -> read(deep));
    }

    @Test
    public void writeRoundTrip() throws Exception{
        ConfigTable root = ConfigTable.section();
        root.put("name", ConfigElement.of("Steve"));
        root.setComment("name", "The name");
        root.put("count", ConfigElement.of(3));
        root.put("ratio", ConfigElement.of(2.5));
        ConfigArray list = new ConfigArray();
        list.add(ConfigElement.of("a"));
        list.add(ConfigElement.of(1));
        root.put("list", list);
        ConfigTable inline = ConfigTable.inline();
        inline.put("x", ConfigElement.of(true));
        root.put("point", inline);
        ConfigTable section = ConfigTable.section();
        section.put("inner", ConfigElement.of(5));
        section.setComment("inner", "Inner comment");
        ConfigTable deep = ConfigTable.section();
        deep.put("v", ConfigElement.of("deep"));
        section.put("deep", deep);
        section.setComment("deep", "Deep section");
        root.put("sec", section);
        root.setComment("sec", "The section");

        String text = JsonFormat.INSTANCE.write(root, "Ignored header");
        assertFalse(text.contains("Ignored header"));
        ConfigTable back = read(text);
        assertEquals(root, back);
        assertEquals("The name", back.getComment("name"));
        assertEquals("The section", back.getComment("sec"));
        assertEquals("Inner comment", back.get("sec").asTable().getComment("inner"));
        assertEquals("Deep section", back.get("sec").asTable().getComment("deep"));
        assertEquals(text, JsonFormat.INSTANCE.write(back, null));
    }

    @Test
    public void writesTheLegacyShape() throws Exception{
        ConfigTable root = ConfigTable.section();
        ConfigTable section = ConfigTable.section();
        section.put("a", ConfigElement.of(1));
        section.setComment("a", "About a");
        root.put("cat", section);
        String text = JsonFormat.INSTANCE.write(root, null);
        String expected = """
            {
              "cat": {
                "a": {
                  "comment": "About a",
                  "value": 1
                }
              }
            }
            """;
        assertEquals(expected, text.replace("\r", ""));
    }

    @Test
    public void keysNamedLikeLegacyMembersSurvive() throws Exception{
        ConfigTable root = ConfigTable.section();
        ConfigTable section = ConfigTable.section();
        section.put("value", ConfigElement.of(1));
        section.put("other", ConfigElement.of(2));
        root.put("cat", section);
        assertEquals(root, read(JsonFormat.INSTANCE.write(root, null)));
    }

    @Test
    public void stringsWithSpecialCharactersSurvive() throws Exception{
        ConfigTable root = ConfigTable.section();
        String nasty = "quote \" backslash \\ newline \n tab \t unicode \u00E9 \uD83D\uDE00 <html> & 'single'";
        root.put("s", ConfigElement.of(nasty));
        assertEquals(nasty, read(JsonFormat.INSTANCE.write(root, null)).get("s").asString());
    }
}
