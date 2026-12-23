package com.supermartijn642.papyrus.core.screen.widget;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TextModelTest {

    private static TextModel model(String text){
        TextModel model = new TextModel();
        model.setText(text);
        return model;
    }

    @Test
    void insertAtTheCursor(){
        TextModel model = new TextModel();
        assertTrue(model.insert("hello"));
        assertEquals("hello", model.getText());
        assertEquals(5, model.getCursor());
        model.moveCursor(2, false);
        assertTrue(model.insert("XY"));
        assertEquals("heXYllo", model.getText());
        assertEquals(4, model.getCursor());
        assertFalse(model.hasSelection());
    }

    @Test
    void insertReplacesTheSelection(){
        TextModel model = model("hello world");
        model.selectAll();
        assertTrue(model.insert("x"));
        assertEquals("x", model.getText());
        assertEquals(1, model.getCursor());
    }

    @Test
    void insertDropsControlCharacters(){
        TextModel model = new TextModel();
        assertTrue(model.insert("a\nb\tc\r"));
        assertEquals("abc", model.getText());
        assertFalse(model.insert("\n"), "only control characters change nothing");
        assertEquals("abc", model.getText());
        assertFalse(model.insert(""));
    }

    @Test
    void deleteByCharacters(){
        TextModel model = model("abc");
        assertTrue(model.delete(-1, false));
        assertEquals("ab", model.getText());
        assertFalse(model.delete(1, false), "nothing after the cursor");
        model.moveCursor(0, false);
        assertFalse(model.delete(-1, false), "nothing before the cursor");
        assertTrue(model.delete(1, false));
        assertEquals("b", model.getText());
        assertEquals(0, model.getCursor());
    }

    @Test
    void deleteRemovesTheSelectionFirst(){
        TextModel model = model("hello");
        model.moveCursor(1, false);
        model.moveCursor(4, true);
        assertEquals("ell", model.getSelectedText());
        assertTrue(model.delete(-1, false));
        assertEquals("ho", model.getText());
        assertEquals(1, model.getCursor());
        assertFalse(model.hasSelection());
    }

    @Test
    void deleteByWords(){
        TextModel model = model("hello big world");
        assertTrue(model.delete(-1, true));
        assertEquals("hello big ", model.getText());
        assertTrue(model.delete(-1, true));
        assertEquals("hello ", model.getText());
        model.moveCursor(0, false);
        assertTrue(model.delete(1, true));
        assertEquals("", model.getText());
    }

    @Test
    void moveByWords(){
        TextModel model = model("hello big world");
        model.moveCursor(0, false);
        model.moveByWords(1, false);
        assertEquals(6, model.getCursor());
        model.moveByWords(1, false);
        assertEquals(10, model.getCursor());
        model.moveByWords(1, false);
        assertEquals(15, model.getCursor());
        model.moveByWords(1, false);
        assertEquals(15, model.getCursor(), "stays at the end");
        model.moveByWords(-1, false);
        assertEquals(10, model.getCursor());
        model.moveByWords(-2, false);
        assertEquals(0, model.getCursor());
    }

    @Test
    void punctuationIsAWordOfItsOwn(){
        TextModel model = model("a.b");
        model.moveCursor(0, false);
        model.moveByWords(1, false);
        assertEquals(1, model.getCursor());
        model.moveByWords(1, false);
        assertEquals(2, model.getCursor());
        model.moveByWords(1, false);
        assertEquals(3, model.getCursor());
    }

    @Test
    void selectingByWords(){
        TextModel model = model("hello big world");
        model.moveCursor(0, false);
        model.moveByWords(1, true);
        assertEquals(0, model.getAnchor());
        assertEquals(6, model.getCursor());
        assertEquals("hello ", model.getSelectedText());
        model.moveByWords(-1, true);
        assertFalse(model.hasSelection());
    }

    @Test
    void selectWordAtAPosition(){
        TextModel model = model("hello big world");
        model.selectWord(7);
        assertEquals("big", model.getSelectedText());
        model.selectWord(0);
        assertEquals("hello", model.getSelectedText());
        model.selectWord(5);
        assertEquals(" ", model.getSelectedText());
        model.selectWord(15);
        assertEquals("world", model.getSelectedText(), "at the end the last word counts");
        TextModel punctuation = model("a.b");
        punctuation.selectWord(1);
        assertEquals(".", punctuation.getSelectedText());
        new TextModel().selectWord(0);
    }

    @Test
    void movingCollapsesTheSelection(){
        TextModel model = model("hello");
        model.moveCursor(1, false);
        model.moveCursor(3, true);
        assertTrue(model.hasSelection());
        assertEquals(1, model.getSelectionStart());
        assertEquals(3, model.getSelectionEnd());
        model.moveByChars(-1, false);
        assertEquals(1, model.getCursor());
        assertFalse(model.hasSelection());

        model.moveCursor(3, true);
        model.moveByChars(1, false);
        assertEquals(3, model.getCursor());
        assertFalse(model.hasSelection());

        model.moveByChars(-1, true);
        model.moveByChars(-1, true);
        assertEquals("el", model.getSelectedText());
    }

    @Test
    void cursorStaysInsideTheText(){
        TextModel model = model("abc");
        model.moveCursor(10, false);
        assertEquals(3, model.getCursor());
        model.moveCursor(-4, false);
        assertEquals(0, model.getCursor());
        model.moveByChars(-1, false);
        assertEquals(0, model.getCursor());
    }

    @Test
    void filterRejectsEdits(){
        TextModel model = new TextModel();
        model.setFilter(text -> text.matches("\\d*"));
        assertTrue(model.insert("12"));
        assertFalse(model.insert("a"));
        assertEquals("12", model.getText());
        assertEquals(2, model.getCursor());
        assertTrue(model.delete(-1, false));
        assertEquals("1", model.getText());
        model.setText("abc");
        assertEquals("abc", model.getText(), "setting the text from outside isn't filtered");
        model.setFilter(text -> false);
        assertFalse(model.delete(-1, false), "an edit whose result fails the filter is dropped");
        assertEquals("abc", model.getText());
        model.setFilter(null);
        assertTrue(model.delete(-1, false));
    }

    @Test
    void maximumLength(){
        TextModel model = new TextModel();
        model.setMaxLength(5);
        assertTrue(model.insert("abcdefgh"));
        assertEquals("abcde", model.getText());
        assertFalse(model.insert("x"), "no room");
        model.setText("1234567");
        assertEquals("12345", model.getText());
        model.selectAll();
        assertTrue(model.insert("xyzxyz"));
        assertEquals("xyzxy", model.getText(), "the selection makes room");
        model.setMaxLength(3);
        assertEquals("xyz", model.getText());
        assertTrue(model.getCursor() <= 3);
        assertEquals(3, model.getMaxLength());
    }

    @Test
    void surrogatePairsMoveAsOne(){
        String emoji = new String(Character.toChars(0x1F600));
        TextModel model = model("a" + emoji + "b");
        assertEquals(4, model.getText().length());
        model.moveCursor(2, false);
        assertEquals(1, model.getCursor(), "not between the halves of the pair");
        model.moveByChars(1, false);
        assertEquals(3, model.getCursor());
        assertTrue(model.delete(-1, false));
        assertEquals("ab", model.getText());

        TextModel limited = new TextModel();
        limited.setMaxLength(2);
        assertTrue(limited.insert(emoji + emoji));
        assertEquals(emoji, limited.getText());
        limited.setMaxLength(1);
        assertEquals("", limited.getText(), "a pair isn't cut in half");
        assertFalse(limited.insert(emoji));
    }

    @Test
    void settingTextPutsTheCursorAtTheEnd(){
        TextModel model = model("hello");
        model.selectAll();
        model.setText("hi");
        assertEquals(2, model.getCursor());
        assertFalse(model.hasSelection());
        model.setText(null);
        assertEquals("", model.getText());
    }
}
