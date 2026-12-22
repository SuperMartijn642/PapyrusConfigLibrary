package com.supermartijn642.papyrus.core.screen.editor;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LineBufferTest {

    private static LineBuffer buffer(String text){
        LineBuffer buffer = new LineBuffer();
        buffer.setText(text);
        return buffer;
    }

    @Test
    void settingTextPutsTheCursorAtTheEnd(){
        LineBuffer buffer = buffer("ab\ncd");
        assertEquals("ab\ncd", buffer.getText());
        assertEquals(5, buffer.getCursor());
        assertFalse(buffer.hasSelection());
    }

    @Test
    void lineBreaksAreNormalized(){
        assertEquals("a\nb\nc", buffer("a\r\nb\rc").getText());
    }

    @Test
    void lines(){
        assertEquals(List.of("ab", "cd", ""), buffer("ab\ncd\n").getLines());
        assertEquals(List.of(""), buffer("").getLines());
        assertEquals(3, buffer("ab\ncd\n").getLineCount());
        assertEquals(1, buffer("").getLineCount());
    }

    @Test
    void positions(){
        LineBuffer buffer = buffer("ab\ncde\nf");
        assertEquals(0, buffer.lineOf(0));
        assertEquals(0, buffer.lineOf(2));
        assertEquals(1, buffer.lineOf(3));
        assertEquals(2, buffer.lineOf(8));
        assertEquals(0, buffer.lineStart(0));
        assertEquals(3, buffer.lineStart(1));
        assertEquals(7, buffer.lineStart(2));
        assertEquals(2, buffer.lineEnd(0));
        assertEquals(6, buffer.lineEnd(1));
        assertEquals(8, buffer.lineEnd(2));
        assertEquals(2, buffer.columnOf(5));
        assertEquals(4, buffer.positionAt(1, 1));
        assertEquals(6, buffer.positionAt(1, 20));
        assertEquals(7, buffer.positionAt(10, 0));
    }

    @Test
    void movingByChars(){
        LineBuffer buffer = buffer("abc");
        buffer.moveCursor(1, false);
        buffer.moveByChars(1, false);
        assertEquals(2, buffer.getCursor());
        buffer.moveByChars(-10, false);
        assertEquals(0, buffer.getCursor());
        buffer.moveByChars(10, false);
        assertEquals(3, buffer.getCursor());
    }

    @Test
    void selecting(){
        LineBuffer buffer = buffer("abcdef");
        buffer.moveCursor(1, false);
        buffer.moveByChars(3, true);
        assertTrue(buffer.hasSelection());
        assertEquals("bcd", buffer.getSelectedText());
        // Moving without Shift collapses to the matching end of the selection
        buffer.moveByChars(-1, false);
        assertFalse(buffer.hasSelection());
        assertEquals(1, buffer.getCursor());
        buffer.selectAll();
        assertEquals("abcdef", buffer.getSelectedText());
    }

    @Test
    void movingByLinesKeepsTheColumn(){
        LineBuffer buffer = buffer("abcd\nef\nghij");
        buffer.moveCursor(3, false);
        buffer.moveByLines(1, false);
        assertEquals(7, buffer.getCursor());
        buffer.moveByLines(1, false);
        assertEquals(11, buffer.getCursor());
        buffer.moveByLines(-1, false);
        buffer.moveByLines(-1, false);
        assertEquals(3, buffer.getCursor());
    }

    @Test
    void movingPastTheFirstOrLastLine(){
        LineBuffer buffer = buffer("ab\ncd");
        buffer.moveCursor(1, false);
        buffer.moveByLines(-1, false);
        assertEquals(0, buffer.getCursor());
        buffer.moveByLines(5, false);
        assertEquals(5, buffer.getCursor());
    }

    @Test
    void lineStartAndEnd(){
        LineBuffer buffer = buffer("ab\ncde");
        buffer.moveCursor(4, false);
        buffer.moveToLineStart(false);
        assertEquals(3, buffer.getCursor());
        buffer.moveToLineEnd(false);
        assertEquals(6, buffer.getCursor());
        buffer.moveToLineStart(true);
        assertEquals("cde", buffer.getSelectedText());
    }

    @Test
    void inserting(){
        LineBuffer buffer = buffer("ac");
        buffer.moveCursor(1, false);
        assertTrue(buffer.insert("b", 10));
        assertEquals("abc", buffer.getText());
        assertEquals(2, buffer.getCursor());
        assertTrue(buffer.insert("x\r\ny", 10));
        assertEquals("abx\nyc", buffer.getText());
    }

    @Test
    void insertingReplacesTheSelection(){
        LineBuffer buffer = buffer("abcdef");
        buffer.moveCursor(1, false);
        buffer.moveByChars(3, true);
        assertTrue(buffer.insert("X", 10));
        assertEquals("aXef", buffer.getText());
        assertFalse(buffer.hasSelection());
    }

    @Test
    void insertingStopsAtTheMaximumLength(){
        LineBuffer buffer = buffer("abc");
        assertTrue(buffer.insert("defgh", 5));
        assertEquals("abcde", buffer.getText());
        assertFalse(buffer.insert("z", 5));
        assertEquals("abcde", buffer.getText());
    }

    @Test
    void deleting(){
        LineBuffer buffer = buffer("abcd");
        buffer.moveCursor(2, false);
        assertTrue(buffer.delete(-1));
        assertEquals("acd", buffer.getText());
        assertEquals(1, buffer.getCursor());
        assertTrue(buffer.delete(1));
        assertEquals("ad", buffer.getText());
        buffer.moveCursor(0, false);
        assertFalse(buffer.delete(-1));
        buffer.moveCursor(2, false);
        assertFalse(buffer.delete(1));
    }

    @Test
    void deletingTheSelection(){
        LineBuffer buffer = buffer("abcdef");
        buffer.moveCursor(1, false);
        buffer.moveByChars(2, true);
        assertTrue(buffer.delete(-1));
        assertEquals("adef", buffer.getText());
        assertEquals(1, buffer.getCursor());
    }
}
