package com.supermartijn642.papyrus.api;

import java.util.Arrays;
import java.util.Objects;

/**
 * A short text for players: a validation problem ("Must be between 1 and 6"), a condition's reason ("Needs Create") and
 * the like. Holds a translation key with an English fallback, so the screen can translate it and the log can print it.
 * Arguments fill {@code %s} placeholders in both; arguments that are messages themselves are translated too.
 */
public final class Message {

    private final String translationKey;
    private final String fallback;
    private final Object[] arguments;

    private Message(String translationKey, String fallback, Object[] arguments){
        this.translationKey = translationKey;
        this.fallback = Objects.requireNonNull(fallback);
        this.arguments = arguments;
    }

    /**
     * A translatable message. The fallback is used when the key has no translation.
     */
    public static Message translatable(String translationKey, String fallback, Object... arguments){
        return new Message(Objects.requireNonNull(translationKey), fallback, arguments.clone());
    }

    /**
     * A message without translation.
     */
    public static Message literal(String text){
        return new Message(null, text, new Object[0]);
    }

    /**
     * The translation key, or null for a literal message.
     */
    public String getTranslationKey(){
        return this.translationKey;
    }

    public String getFallback(){
        return this.fallback;
    }

    public Object[] getArguments(){
        return this.arguments.clone();
    }

    /**
     * The English text, with the arguments filled in.
     */
    public String getText(){
        if(this.arguments.length == 0)
            return this.fallback;
        Object[] arguments = new Object[this.arguments.length];
        for(int i = 0; i < arguments.length; i++)
            arguments[i] = this.arguments[i] instanceof Message message ? message.getText() : this.arguments[i];
        return String.format(this.fallback, arguments);
    }

    @Override
    public boolean equals(Object o){
        return this == o || (o instanceof Message message && Objects.equals(this.translationKey, message.translationKey)
            && this.fallback.equals(message.fallback) && Arrays.equals(this.arguments, message.arguments));
    }

    @Override
    public int hashCode(){
        return Objects.hash(this.translationKey, this.fallback, Arrays.hashCode(this.arguments));
    }

    @Override
    public String toString(){
        return this.getText();
    }
}
