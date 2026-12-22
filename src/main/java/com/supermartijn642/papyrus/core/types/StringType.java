package com.supermartijn642.papyrus.core.types;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.element.ConfigElement;
import com.supermartijn642.papyrus.api.type.InvalidValueException;
import com.supermartijn642.papyrus.api.type.PapyrusBuffer;
import com.supermartijn642.papyrus.api.type.ValueType;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

public final class StringType implements ValueType<String> {

    public static final StringType UNBOUNDED = new StringType(0, Integer.MAX_VALUE, null, null);

    private final int minLength;
    private final int maxLength;
    private final Pattern pattern;
    private final Message patternDescription;

    public StringType(int minLength, int maxLength, Pattern pattern, Message patternDescription){
        if(minLength < 0 || minLength > maxLength)
            throw new IllegalArgumentException("Invalid string length range " + minLength + " to " + maxLength + "!");
        this.minLength = minLength;
        this.maxLength = maxLength;
        this.pattern = pattern;
        this.patternDescription = patternDescription;
    }

    @Override
    public String getId(){
        return "papyrus:string";
    }

    public int getMinLength(){
        return this.minLength;
    }

    public int getMaxLength(){
        return this.maxLength;
    }

    @Override
    public ConfigElement write(String value){
        return ConfigElement.of(value);
    }

    @Override
    public String read(ConfigElement element) throws InvalidValueException{
        return Elements.readString(element);
    }

    @Override
    public void encode(String value, PapyrusBuffer buffer){
        buffer.writeString(value);
    }

    @Override
    public String decode(PapyrusBuffer buffer) throws InvalidValueException{
        return buffer.readString();
    }

    @Override
    public List<Message> validate(String value){
        List<Message> messages = new ArrayList<>();
        if(value.length() < this.minLength || value.length() > this.maxLength){
            if(this.minLength > 0 && this.maxLength < Integer.MAX_VALUE)
                messages.add(Message.translatable("papyrus.type.string.length", "Must be between %s and %s characters long", this.minLength, this.maxLength));
            else if(this.minLength > 0)
                messages.add(Message.translatable("papyrus.type.string.min_length", "Must be at least %s characters long", this.minLength));
            else
                messages.add(Message.translatable("papyrus.type.string.max_length", "Must be at most %s characters long", this.maxLength));
        }
        if(this.pattern != null && !this.pattern.matcher(value).matches())
            messages.add(this.patternDescription != null ? this.patternDescription : Message.translatable("papyrus.type.string.pattern", "Must match the pattern '%s'", this.pattern.pattern()));
        return messages;
    }

    @Override
    public String correct(String value){
        String corrected = value;
        if(value.length() > this.maxLength){
            int end = this.maxLength;
            // Don't cut a surrogate pair in half
            if(end > 0 && Character.isHighSurrogate(value.charAt(end - 1)))
                end--;
            corrected = value.substring(0, end);
        }
        return this.validate(corrected).isEmpty() ? corrected : null;
    }

    @Override
    public String toText(String value){
        return value;
    }

    @Override
    public String parseText(String text) throws InvalidValueException{
        return text;
    }

    @Override
    public String getHint(){
        List<String> parts = new ArrayList<>();
        if(this.minLength > 0 && this.maxLength < Integer.MAX_VALUE)
            parts.add("Length: " + this.minLength + " to " + this.maxLength);
        else if(this.minLength > 0)
            parts.add("Length: at least " + this.minLength);
        else if(this.maxLength < Integer.MAX_VALUE)
            parts.add("Length: at most " + this.maxLength);
        if(this.pattern != null)
            parts.add(this.patternDescription != null ? this.patternDescription.getText() : "Pattern: " + this.pattern.pattern());
        return parts.isEmpty() ? null : String.join(", ", parts);
    }
}
