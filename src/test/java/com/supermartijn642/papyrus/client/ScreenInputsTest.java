package com.supermartijn642.papyrus.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.supermartijn642.papyrus.api.screen.KeyInput;
import com.supermartijn642.papyrus.api.screen.Keys;
import com.supermartijn642.papyrus.api.screen.MouseInput;
import net.minecraft.client.input.InputQuirks;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import org.junit.jupiter.api.Test;
import org.lwjgl.sdl.SDLKeycode;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The translation of SDL's key and mouse button codes to the ones in {@link Keys}.
 */
class ScreenInputsTest {

    private static final int SCANCODE = 22;

    private static KeyInput key(int keycode, int modifiers){
        return ScreenInputs.key(new KeyEvent(SCANCODE, keycode, modifiers, false));
    }

    private static int code(int keycode){
        return key(keycode, 0).key();
    }

    private static MouseInput mouse(int button, int modifiers){
        return ScreenInputs.mouse(new MouseButtonEvent(1, 2, new MouseButtonInfo(button, modifiers)));
    }

    private static int button(int button){
        return mouse(button, 0).button();
    }

    @Test
    void letters(){
        for(int letter = 0; letter < 26; letter++)
            assertEquals(Keys.A + letter, code(InputConstants.KEYCODE_A + letter));
    }

    @Test
    void digits(){
        for(int digit = '0'; digit <= '9'; digit++)
            assertEquals(digit, code(digit));
    }

    @Test
    void namedKeys(){
        assertEquals(Keys.SPACE, code(' '));
        assertEquals(Keys.ESCAPE, code(SDLKeycode.SDLK_ESCAPE));
        assertEquals(Keys.ENTER, code(InputConstants.KEYCODE_RETURN));
        assertEquals(Keys.TAB, code(InputConstants.KEYCODE_TAB));
        assertEquals(Keys.BACKSPACE, code(InputConstants.KEYCODE_BACKSPACE));
        assertEquals(Keys.DELETE, code(InputConstants.KEYCODE_DELETE));
        assertEquals(Keys.RIGHT, code(InputConstants.KEYCODE_RIGHT));
        assertEquals(Keys.LEFT, code(InputConstants.KEYCODE_LEFT));
        assertEquals(Keys.DOWN, code(InputConstants.KEYCODE_DOWN));
        assertEquals(Keys.UP, code(InputConstants.KEYCODE_UP));
        assertEquals(Keys.PAGE_UP, code(InputConstants.KEYCODE_PAGEUP));
        assertEquals(Keys.PAGE_DOWN, code(InputConstants.KEYCODE_PAGEDOWN));
        assertEquals(Keys.HOME, code(InputConstants.KEYCODE_HOME));
        assertEquals(Keys.END, code(InputConstants.KEYCODE_END));
    }

    @Test
    void keypadEnter(){
        assertEquals(Keys.KEYPAD_ENTER, code(InputConstants.KEYCODE_NUMPADENTER));
    }

    @Test
    void unknownKey(){
        assertEquals(-1, code(InputConstants.KEYCODE_F5));
    }

    @Test
    void scancodeIsKept(){
        assertEquals(SCANCODE, key(InputConstants.KEYCODE_A, 0).scanCode());
    }

    @Test
    void mouseButtons(){
        assertEquals(Keys.MOUSE_LEFT, button(InputConstants.MOUSE_BUTTON_LEFT));
        assertEquals(Keys.MOUSE_RIGHT, button(InputConstants.MOUSE_BUTTON_RIGHT));
        assertEquals(Keys.MOUSE_MIDDLE, button(InputConstants.MOUSE_BUTTON_MIDDLE));
    }

    @Test
    void sideButtons(){
        assertEquals(3, button(4));
        assertEquals(4, button(5));
    }

    @Test
    void modifiers(){
        // The game's own shortcut key, which is Command on macOS
        int control = InputQuirks.EDIT_SHORTCUT_KEY_MODIFIER;
        assertEquals(0, key('s', 0).modifiers());
        assertEquals(Keys.MOD_SHIFT, key('s', InputConstants.MOD_SHIFT).modifiers());
        assertEquals(Keys.MOD_CONTROL, key('s', control).modifiers());
        assertEquals(Keys.MOD_ALT, key('s', InputConstants.MOD_ALT).modifiers());
        int all = InputConstants.MOD_SHIFT | control | InputConstants.MOD_ALT;
        assertEquals(Keys.MOD_SHIFT | Keys.MOD_CONTROL | Keys.MOD_ALT, key('s', all).modifiers());
        assertEquals(Keys.MOD_SHIFT | Keys.MOD_CONTROL | Keys.MOD_ALT, mouse(InputConstants.MOUSE_BUTTON_LEFT, all).modifiers());
    }
}
