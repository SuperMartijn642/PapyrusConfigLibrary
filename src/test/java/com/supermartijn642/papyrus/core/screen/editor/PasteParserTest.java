package com.supermartijn642.papyrus.core.screen.editor;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PasteParserTest {

    @Test
    void splitsOnCommas(){
        assertEquals(List.of("a", "b", "c"), PasteParser.parse("a, b,c"));
    }

    @Test
    void splitsOnLines(){
        assertEquals(List.of("a", "b", "c"), PasteParser.parse("a\nb\r\nc\r"));
    }

    @Test
    void mixesCommasAndLines(){
        assertEquals(List.of("a", "b", "c", "d"), PasteParser.parse("a, b\nc,\nd"));
    }

    @Test
    void dropsBlankEntries(){
        assertEquals(List.of("a", "b"), PasteParser.parse(",a,, \n,b,\n\n"));
        assertEquals(List.of(), PasteParser.parse("  \n , "));
        assertEquals(List.of(), PasteParser.parse(""));
    }

    @Test
    void trimsEntries(){
        assertEquals(List.of("a b", "c"), PasteParser.parse("  a b  ,\tc "));
    }

    @Test
    void quotesKeepCommas(){
        assertEquals(List.of("a, b", "c"), PasteParser.parse("\"a, b\", c"));
    }

    @Test
    void quotesKeepSpacesAndLines(){
        assertEquals(List.of("  padded ", "x\ny"), PasteParser.parse("\"  padded \", \"x\ny\""));
    }

    @Test
    void escapedQuotesInsideQuotes(){
        assertEquals(List.of("say \"hi\"", "b"), PasteParser.parse("\"say \\\"hi\\\"\", b"));
    }

    @Test
    void quoteInTheMiddleOfAnEntryIsKept(){
        assertEquals(List.of("it\"s, fine\""), PasteParser.parse("it\"s, fine\""));
        assertEquals(List.of("a\"b"), PasteParser.parse("a\"b"));
    }

    @Test
    void bracketsOfTheWholeTextMakeAList(){
        assertEquals(List.of("a", "b", "c"), PasteParser.parse("[a, b, c]"));
        assertEquals(List.of("a", "b"), PasteParser.parse("  [a,\n b]  "));
        assertEquals(List.of("a, b"), PasteParser.parse("[\"a, b\"]"));
    }

    @Test
    void nestedBracketsKeepTheirCommas(){
        assertEquals(List.of("[1, 2]", "[3, 4]"), PasteParser.parse("[[1, 2], [3, 4]]"));
        assertEquals(List.of("[1, 2]", "x"), PasteParser.parse("[1, 2], x"));
    }

    @Test
    void bracketsInTheMiddleDontMakeAList(){
        assertEquals(List.of("[a, b]", "c"), PasteParser.parse("[a, b], c"));
        assertEquals(List.of("a", "[b, c]"), PasteParser.parse("a, [b, c]"));
    }

    @Test
    void bracesKeepTheirCommas(){
        assertEquals(List.of("{x = 1, y = 2}", "{x = 3, y = 4}"), PasteParser.parse("{x = 1, y = 2}, {x = 3, y = 4}"));
    }

    @Test
    void linesInsideBracketsBecomeSpaces(){
        assertEquals(List.of("{x = 1, y = 2}"), PasteParser.parse("{x = 1,\ny = 2}"));
    }

    @Test
    void unclosedBracketsKeepEverything(){
        assertEquals(List.of("[a, b"), PasteParser.parse("[a, b"));
    }

    @Test
    void singleEntries(){
        assertEquals(List.of("minecraft:stone"), PasteParser.parse("minecraft:stone"));
        assertEquals(List.of("#c:ores"), PasteParser.parse("#c:ores"));
        assertEquals(List.of("@create"), PasteParser.parse("@create"));
    }

    @Test
    void multipleDetection(){
        assertFalse(PasteParser.isMultiple("minecraft:stone"));
        assertFalse(PasteParser.isMultiple("  one entry  "));
        assertFalse(PasteParser.isMultiple("\"a, b\""));
        assertFalse(PasteParser.isMultiple("[a]"));
        assertFalse(PasteParser.isMultiple(""));
        assertFalse(PasteParser.isMultiple("a\n"));
        assertTrue(PasteParser.isMultiple("a, b"));
        assertTrue(PasteParser.isMultiple("a\nb"));
        assertTrue(PasteParser.isMultiple("[a, b]"));
    }

    @Test
    void completeDetection(){
        assertTrue(PasteParser.isComplete(""));
        assertTrue(PasteParser.isComplete("abc"));
        assertTrue(PasteParser.isComplete("\"a, b\""));
        assertTrue(PasteParser.isComplete("[a, b]"));
        assertTrue(PasteParser.isComplete("{x = [1, 2]}"));
        assertFalse(PasteParser.isComplete("\"a"));
        assertFalse(PasteParser.isComplete("[a"));
        assertFalse(PasteParser.isComplete("{x = [1, 2]"));
        assertTrue(PasteParser.isComplete("\"a\\\"\""));
        assertFalse(PasteParser.isComplete("\"a\\\""));
        assertTrue(PasteParser.isComplete("a]"));
    }
}
