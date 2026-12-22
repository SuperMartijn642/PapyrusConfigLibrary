package com.supermartijn642.papyrus.core.types;

import com.supermartijn642.papyrus.api.element.ConfigElement;
import com.supermartijn642.papyrus.api.type.InvalidValueException;
import com.supermartijn642.papyrus.api.type.PapyrusBuffer;
import com.supermartijn642.papyrus.api.type.ValueType;

public final class BooleanType implements ValueType<Boolean> {

    public static final BooleanType INSTANCE = new BooleanType();

    private BooleanType(){
    }

    @Override
    public String getId(){
        return "papyrus:boolean";
    }

    @Override
    public ConfigElement write(Boolean value){
        return ConfigElement.of(value);
    }

    @Override
    public Boolean read(ConfigElement element) throws InvalidValueException{
        if(element.isBoolean())
            return element.asBoolean();
        throw Elements.expected("true or false", element);
    }

    @Override
    public void encode(Boolean value, PapyrusBuffer buffer){
        buffer.writeBoolean(value);
    }

    @Override
    public Boolean decode(PapyrusBuffer buffer) throws InvalidValueException{
        return buffer.readBoolean();
    }

    @Override
    public Boolean correct(Boolean value){
        return value;
    }

    @Override
    public String toText(Boolean value){
        return value.toString();
    }

    @Override
    public Boolean parseText(String text) throws InvalidValueException{
        String trimmed = text.trim();
        if(trimmed.equalsIgnoreCase("true"))
            return true;
        if(trimmed.equalsIgnoreCase("false"))
            return false;
        throw Elements.invalid("papyrus.type.boolean.invalid", "'%s' is not true or false", text);
    }
}
