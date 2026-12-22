package com.supermartijn642.papyrus.client;

import com.supermartijn642.papyrus.api.screen.CharInput;
import com.supermartijn642.papyrus.api.screen.KeyInput;
import com.supermartijn642.papyrus.api.screen.Keys;
import com.supermartijn642.papyrus.api.screen.MouseInput;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;

/**
 * Converts the game's input records into Papyrus's. On macOS, Command sets {@code Keys.MOD_CONTROL} so shortcuts work
 * the same everywhere.
 */
public final class ScreenInputs {

    private ScreenInputs(){
    }

    public static KeyInput key(KeyEvent event){
        return new KeyInput(event.key(), event.scancode(), modifiers(event));
    }

    public static MouseInput mouse(MouseButtonEvent event){
        return new MouseInput(event.x(), event.y(), event.button(), modifiers(event));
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
