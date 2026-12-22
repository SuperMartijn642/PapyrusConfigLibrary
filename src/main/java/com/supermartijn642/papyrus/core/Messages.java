package com.supermartijn642.papyrus.core;

import com.supermartijn642.papyrus.api.Message;
import net.minecraft.network.chat.Component;

/**
 * Turns messages into the game's text components: a translatable component with the message's English fallback, its
 * arguments converted too.
 */
public final class Messages {

    private Messages(){
    }

    public static Component toComponent(Message message){
        if(message.getTranslationKey() == null)
            return Component.literal(message.getText());
        Object[] arguments = message.getArguments();
        for(int i = 0; i < arguments.length; i++){
            if(arguments[i] instanceof Message argument)
                arguments[i] = toComponent(argument);
        }
        return Component.translatableWithFallback(message.getTranslationKey(), message.getFallback(), arguments);
    }
}
