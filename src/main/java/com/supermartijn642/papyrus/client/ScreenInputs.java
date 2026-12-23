package com.supermartijn642.papyrus.client;

import com.supermartijn642.papyrus.api.screen.CharInput;
import com.supermartijn642.papyrus.api.screen.KeyInput;
import com.supermartijn642.papyrus.api.screen.Keys;
import com.supermartijn642.papyrus.api.screen.MouseInput;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.lwjgl.glfw.GLFW;

/**
 * Converts the game's input values into Papyrus's records. On macOS, Command sets {@code Keys.MOD_CONTROL} so shortcuts
 * work the same everywhere.
 */
public final class ScreenInputs {

    private ScreenInputs(){
    }

    public static KeyInput key(int key, int scanCode, int modifiers){
        boolean control = (modifiers & (Minecraft.ON_OSX ? GLFW.GLFW_MOD_SUPER : GLFW.GLFW_MOD_CONTROL)) != 0;
        return new KeyInput(key, scanCode, modifiers((modifiers & GLFW.GLFW_MOD_SHIFT) != 0, control, (modifiers & GLFW.GLFW_MOD_ALT) != 0));
    }

    public static MouseInput mouse(double x, double y, int button){
        // The game doesn't pass the modifiers of a click, so they are the keys held right now
        return new MouseInput(x, y, button, modifiers(Screen.hasShiftDown(), Screen.hasControlDown(), Screen.hasAltDown()));
    }

    public static CharInput character(int codePoint, int modifiers){
        return new CharInput(codePoint, modifiers & (Keys.MOD_SHIFT | Keys.MOD_CONTROL | Keys.MOD_ALT));
    }

    private static int modifiers(boolean shift, boolean control, boolean alt){
        int modifiers = 0;
        if(shift)
            modifiers |= Keys.MOD_SHIFT;
        if(control)
            modifiers |= Keys.MOD_CONTROL;
        if(alt)
            modifiers |= Keys.MOD_ALT;
        return modifiers;
    }
}
