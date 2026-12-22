package com.supermartijn642.papyrus.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.supermartijn642.papyrus.api.screen.CharInput;
import com.supermartijn642.papyrus.api.screen.KeyInput;
import com.supermartijn642.papyrus.api.screen.Keys;
import com.supermartijn642.papyrus.api.screen.MouseInput;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import org.lwjgl.sdl.SDLKeycode;

/**
 * Converts the game's input records into Papyrus's. From 26.3 the game reports SDL's codes, so keys and mouse buttons
 * are translated to the ones in {@link Keys}. On macOS, Command sets {@code Keys.MOD_CONTROL} so shortcuts work the
 * same everywhere.
 */
public final class ScreenInputs {

    private ScreenInputs(){
    }

    public static KeyInput key(KeyEvent event){
        return new KeyInput(keyCode(event.keycode()), event.key(), modifiers(event));
    }

    public static MouseInput mouse(MouseButtonEvent event){
        return new MouseInput(event.x(), event.y(), mouseButton(event.button()), modifiers(event));
    }

    public static CharInput character(CharacterEvent event){
        // Character events carry no modifiers, so the keys held right now say which are down
        Minecraft minecraft = Minecraft.getInstance();
        int modifiers = 0;
        if(minecraft.hasShiftDown())
            modifiers |= Keys.MOD_SHIFT;
        if(minecraft.hasControlDown())
            modifiers |= Keys.MOD_CONTROL;
        if(minecraft.hasAltDown())
            modifiers |= Keys.MOD_ALT;
        return new CharInput(event.codepoint(), modifiers);
    }

    /**
     * The key code follows the keyboard layout, as the game's own shortcuts do. Keys which {@link Keys} doesn't have
     * keep their character, or are unknown.
     */
    private static int keyCode(int keycode){
        if(keycode >= InputConstants.KEYCODE_A && keycode <= InputConstants.KEYCODE_Z)
            return keycode - InputConstants.KEYCODE_A + Keys.A;
        return switch(keycode){
            case SDLKeycode.SDLK_ESCAPE -> Keys.ESCAPE;
            case InputConstants.KEYCODE_RETURN -> Keys.ENTER;
            case InputConstants.KEYCODE_TAB -> Keys.TAB;
            case InputConstants.KEYCODE_BACKSPACE -> Keys.BACKSPACE;
            case InputConstants.KEYCODE_DELETE -> Keys.DELETE;
            case InputConstants.KEYCODE_RIGHT -> Keys.RIGHT;
            case InputConstants.KEYCODE_LEFT -> Keys.LEFT;
            case InputConstants.KEYCODE_DOWN -> Keys.DOWN;
            case InputConstants.KEYCODE_UP -> Keys.UP;
            case InputConstants.KEYCODE_PAGEUP -> Keys.PAGE_UP;
            case InputConstants.KEYCODE_PAGEDOWN -> Keys.PAGE_DOWN;
            case InputConstants.KEYCODE_HOME -> Keys.HOME;
            case InputConstants.KEYCODE_END -> Keys.END;
            case InputConstants.KEYCODE_NUMPADENTER -> Keys.KEYPAD_ENTER;
            default -> keycode < 128 ? keycode : -1;
        };
    }

    private static int mouseButton(int button){
        if(button == InputConstants.MOUSE_BUTTON_LEFT)
            return Keys.MOUSE_LEFT;
        if(button == InputConstants.MOUSE_BUTTON_RIGHT)
            return Keys.MOUSE_RIGHT;
        if(button == InputConstants.MOUSE_BUTTON_MIDDLE)
            return Keys.MOUSE_MIDDLE;
        // The side buttons count from four in SDL and from three in GLFW
        return button - 1;
    }

    private static int modifiers(InputWithModifiers event){
        int modifiers = 0;
        if(event.hasShiftDown())
            modifiers |= Keys.MOD_SHIFT;
        if(event.hasControlDownWithQuirk())
            modifiers |= Keys.MOD_CONTROL;
        if(event.hasAltDown())
            modifiers |= Keys.MOD_ALT;
        return modifiers;
    }
}
