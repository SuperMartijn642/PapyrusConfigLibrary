package com.supermartijn642.papyrus.core.screen.editor;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.CharInput;
import com.supermartijn642.papyrus.api.screen.Keys;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MultiLineFieldTest {

    private final MultiLineField field = new MultiLineField(Message.literal("hint"));

    @Test
    void altGrCharactersType(){
        // Windows reports AltGr as Ctrl and Alt
        this.field.setFocused(true);
        assertTrue(this.field.charTyped(new CharInput('@', Keys.MOD_CONTROL | Keys.MOD_ALT)));
        assertEquals("@", this.field.getText());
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
}
