package com.supermartijn642.papyrus.core.screen.widget;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.CharInput;
import com.supermartijn642.papyrus.api.screen.KeyInput;
import com.supermartijn642.papyrus.api.screen.Keys;
import com.supermartijn642.papyrus.api.screen.MouseInput;
import com.supermartijn642.papyrus.api.screen.Rect;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TextFieldTest {

    private final FakeScreenContext context = new FakeScreenContext();
    private final List<String> changes = new ArrayList<>();
    private final List<Boolean> focus = new ArrayList<>();
    private final TextField field = new TextField(Message.literal("hint"));

    TextFieldTest(){
        this.field.responder(this.changes::add).focusListener(this.focus::add);
        this.field.attach(this.context);
        this.field.setBounds(new Rect(0, 0, 100, 20));
        this.context.setFocus(this.field);
    }

    private boolean type(String text){
        boolean used = false;
        for(int i = 0; i < text.length(); i++)
            used |= this.field.charTyped(new CharInput(text.charAt(i), 0));
        return used;
    }

    private boolean press(int key, int modifiers){
        return this.field.keyPressed(new KeyInput(key, 0, modifiers));
    }

    private boolean press(int key){
        return this.press(key, 0);
    }

    @Test
    void typingInsertsAndReports(){
        assertTrue(this.type("abc"));
        assertEquals("abc", this.field.getText());
        assertEquals(List.of("a", "ab", "abc"), this.changes);
    }

    @Test
    void settingTheTextDoesNotReport(){
        this.field.setText("hello");
        assertEquals("hello", this.field.getText());
        assertTrue(this.changes.isEmpty());
        assertEquals(5, this.field.getModel().getCursor());
    }

    @Test
    void theFocusListenerFollowsFocus(){
        assertEquals(List.of(true), this.focus);
        this.context.setFocus(null);
        assertEquals(List.of(true, false), this.focus);
        this.context.setFocus(this.field);
        this.field.detach();
        assertEquals(List.of(true, false, true, false), this.focus);
        assertFalse(this.field.isFocused());
    }

    @Test
    void settingTheSameFocusAgainIsQuiet(){
        this.field.setFocused(true);
        this.field.setFocused(true);
        assertEquals(List.of(true), this.focus);
    }

    @Test
    void anUnfocusedFieldIgnoresInput(){
        this.context.setFocus(null);
        assertFalse(this.type("x"));
        assertFalse(this.press(Keys.BACKSPACE));
        assertFalse(this.press(Keys.A, Keys.MOD_CONTROL));
        assertEquals("", this.field.getText());
    }

    @Test
    void backspaceAndDelete(){
        this.field.setText("hello");
        assertTrue(this.press(Keys.BACKSPACE));
        assertEquals("hell", this.field.getText());
        this.press(Keys.HOME);
        assertTrue(this.press(Keys.DELETE));
        assertEquals("ell", this.field.getText());
        assertEquals(List.of("hell", "ell"), this.changes);
    }

    @Test
    void deletingNothingStillUsesTheKeyButStaysQuiet(){
        assertTrue(this.press(Keys.BACKSPACE));
        assertTrue(this.press(Keys.DELETE));
        assertTrue(this.changes.isEmpty());
    }

    @Test
    void controlBackspaceDeletesAWord(){
        this.field.setText("hello big world");
        assertTrue(this.press(Keys.BACKSPACE, Keys.MOD_CONTROL));
        assertEquals("hello big ", this.field.getText());
        this.press(Keys.HOME);
        assertTrue(this.press(Keys.DELETE, Keys.MOD_CONTROL));
        assertEquals("big ", this.field.getText());
    }

    @Test
    void arrowsMoveAndShiftSelects(){
        this.field.setText("hello");
        this.press(Keys.LEFT);
        assertEquals(4, this.field.getModel().getCursor());
        this.press(Keys.LEFT, Keys.MOD_SHIFT);
        this.press(Keys.LEFT, Keys.MOD_SHIFT);
        assertEquals("ll", this.field.getModel().getSelectedText());
        this.press(Keys.RIGHT);
        assertFalse(this.field.getModel().hasSelection());
        assertEquals(4, this.field.getModel().getCursor());
    }

    @Test
    void controlArrowsJumpWords(){
        this.field.setText("hello big world");
        this.press(Keys.LEFT, Keys.MOD_CONTROL);
        assertEquals(10, this.field.getModel().getCursor());
        this.press(Keys.LEFT, Keys.MOD_CONTROL | Keys.MOD_SHIFT);
        assertEquals("big ", this.field.getModel().getSelectedText());
        this.press(Keys.HOME);
        this.press(Keys.RIGHT, Keys.MOD_CONTROL);
        assertEquals(6, this.field.getModel().getCursor());
    }

    @Test
    void homeAndEndWithShift(){
        this.field.setText("hello");
        this.press(Keys.HOME, Keys.MOD_SHIFT);
        assertEquals("hello", this.field.getModel().getSelectedText());
        this.press(Keys.END);
        assertEquals(5, this.field.getModel().getCursor());
        assertFalse(this.field.getModel().hasSelection());
    }

    @Test
    void clipboardCopyCutAndPaste(){
        this.field.setText("hello world");
        assertTrue(this.press(Keys.A, Keys.MOD_CONTROL));
        assertTrue(this.press(Keys.C, Keys.MOD_CONTROL));
        assertEquals("hello world", this.context.clipboard);
        assertTrue(this.changes.isEmpty());

        this.press(Keys.HOME);
        this.press(Keys.RIGHT, Keys.MOD_CONTROL | Keys.MOD_SHIFT);
        assertTrue(this.press(Keys.X, Keys.MOD_CONTROL));
        assertEquals("hello ", this.context.clipboard);
        assertEquals("world", this.field.getText());
        assertEquals(List.of("world"), this.changes);

        this.context.clipboard = "big ";
        assertTrue(this.press(Keys.V, Keys.MOD_CONTROL));
        assertEquals("big world", this.field.getText());
        assertEquals("big world", this.changes.get(this.changes.size() - 1));
    }

    @Test
    void copyWithoutASelectionKeepsTheClipboard(){
        this.context.clipboard = "keep";
        this.field.setText("hello");
        assertTrue(this.press(Keys.C, Keys.MOD_CONTROL));
        assertEquals("keep", this.context.clipboard);
    }

    @Test
    void pasteReplacesTheSelectionAndDropsLineBreaks(){
        this.field.setText("hello");
        this.press(Keys.A, Keys.MOD_CONTROL);
        this.context.clipboard = "a\nb";
        this.press(Keys.V, Keys.MOD_CONTROL);
        assertEquals("ab", this.field.getText());
    }

    @Test
    void altGrCharactersType(){
        // Windows reports AltGr as Ctrl and Alt
        assertTrue(this.field.charTyped(new CharInput('@', Keys.MOD_CONTROL | Keys.MOD_ALT)));
        assertTrue(this.field.charTyped(new CharInput('{', Keys.MOD_CONTROL | Keys.MOD_ALT)));
        assertEquals("@{", this.field.getText());
    }

    @Test
    void onlyAnEditableFieldTakesText(){
        assertTrue(this.field.takesText());
        this.field.setEditable(false);
        assertFalse(this.field.takesText());
        this.field.setEditable(true);
        this.field.setEnabled(false);
        assertFalse(this.field.takesText());
    }

    @Test
    void unusedKeysAreLeftToTheParents(){
        this.field.setText("abc");
        assertFalse(this.press(Keys.Z, Keys.MOD_CONTROL), "undo belongs to the screen");
        assertFalse(this.press(Keys.ESCAPE));
        assertFalse(this.press(Keys.TAB));
        assertFalse(this.press(Keys.UP));
        assertFalse(this.press(Keys.DOWN));
        assertFalse(this.press(Keys.ENTER), "no submit listener");
        assertEquals("abc", this.field.getText());
    }

    @Test
    void enterRunsTheSubmitListener(){
        int[] submitted = {0};
        this.field.submitListener(() -> submitted[0]++);
        assertTrue(this.press(Keys.ENTER));
        assertTrue(this.press(Keys.KEYPAD_ENTER));
        assertEquals(2, submitted[0]);
    }

    @Test
    void theFilterAndMaximumLengthApply(){
        this.field.filter(text -> text.matches("\\d*")).maxLength(3);
        this.type("1a2b3456");
        assertEquals("123", this.field.getText());
        assertEquals(List.of("1", "12", "123"), this.changes);
    }

    @Test
    void aReadOnlyFieldStillSelectsAndCopies(){
        this.field.setText("hello");
        this.field.setEditable(false);
        assertFalse(this.type("x"));
        assertFalse(this.press(Keys.BACKSPACE));
        this.context.clipboard = "paste";
        assertTrue(this.press(Keys.V, Keys.MOD_CONTROL));
        assertTrue(this.press(Keys.A, Keys.MOD_CONTROL));
        assertTrue(this.press(Keys.C, Keys.MOD_CONTROL));
        assertTrue(this.press(Keys.X, Keys.MOD_CONTROL));
        assertEquals("hello", this.context.clipboard);
        assertEquals("hello", this.field.getText());
        assertTrue(this.changes.isEmpty());
    }

    @Test
    void aDisabledFieldIgnoresInputAndFocus(){
        this.field.setEnabled(false);
        assertFalse(this.field.isFocusable());
        assertFalse(this.type("x"));
        assertFalse(this.press(Keys.LEFT));
        assertTrue(this.field.mouseClicked(new MouseInput(20, 10, Keys.MOUSE_LEFT, 0), false), "clicks are swallowed");
    }

    @Test
    void invalidIsJustAFlag(){
        assertFalse(this.field.isInvalid());
        this.field.setInvalid(true);
        assertTrue(this.field.isInvalid());
    }

    @Test
    void clickPlacesTheCursorOnTheNearestBoundary(){
        this.field.setText("hello world");
        this.context.setFocus(null);
        assertTrue(this.field.mouseClicked(new MouseInput(34, 10, Keys.MOUSE_LEFT, 0), false));
        assertSame(this.field, this.context.focus);
        assertEquals(5, this.field.getModel().getCursor());
        this.field.mouseClicked(new MouseInput(36, 10, Keys.MOUSE_LEFT, 0), false);
        assertEquals(5, this.field.getModel().getCursor(), "32 px in is nearer to the boundary at 30 than the one at 36");
        this.field.mouseClicked(new MouseInput(2, 10, Keys.MOUSE_LEFT, 0), false);
        assertEquals(0, this.field.getModel().getCursor());
        this.field.mouseClicked(new MouseInput(95, 10, Keys.MOUSE_LEFT, 0), false);
        assertEquals(11, this.field.getModel().getCursor());
    }

    @Test
    void shiftClickExtendsTheSelection(){
        this.field.setText("hello world");
        this.field.mouseClicked(new MouseInput(4, 10, Keys.MOUSE_LEFT, 0), false);
        this.field.mouseReleased(new MouseInput(4, 10, Keys.MOUSE_LEFT, 0));
        this.field.mouseClicked(new MouseInput(34, 10, Keys.MOUSE_LEFT, Keys.MOD_SHIFT), false);
        assertEquals("hello", this.field.getModel().getSelectedText());
    }

    @Test
    void doubleClickSelectsAWord(){
        this.field.setText("hello world");
        assertTrue(this.field.mouseClicked(new MouseInput(22, 10, Keys.MOUSE_LEFT, 0), true));
        assertEquals("hello", this.field.getModel().getSelectedText());
    }

    @Test
    void draggingExtendsTheSelection(){
        this.field.setText("hello world");
        this.field.mouseClicked(new MouseInput(4, 10, Keys.MOUSE_LEFT, 0), false);
        assertTrue(this.field.mouseDragged(new MouseInput(34, 10, Keys.MOUSE_LEFT, 0), 30, 0));
        assertEquals("hello", this.field.getModel().getSelectedText());
        assertTrue(this.field.mouseReleased(new MouseInput(34, 10, Keys.MOUSE_LEFT, 0)));
        assertFalse(this.field.mouseDragged(new MouseInput(60, 10, Keys.MOUSE_LEFT, 0), 20, 0));
        assertEquals("hello", this.field.getModel().getSelectedText());
    }

    @Test
    void clicksOutsideOrWithOtherButtonsAreIgnored(){
        this.field.setText("hello");
        assertFalse(this.field.mouseClicked(new MouseInput(200, 10, Keys.MOUSE_LEFT, 0), false));
        assertFalse(this.field.mouseClicked(new MouseInput(20, 10, Keys.MOUSE_RIGHT, 0), false));
    }
}
