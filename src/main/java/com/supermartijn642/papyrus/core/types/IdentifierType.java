package com.supermartijn642.papyrus.core.types;

import com.supermartijn642.papyrus.api.element.ConfigElement;
import com.supermartijn642.papyrus.api.type.InvalidValueException;
import com.supermartijn642.papyrus.api.type.PapyrusBuffer;
import com.supermartijn642.papyrus.api.type.ValueType;
import net.minecraft.resources.Identifier;

/**
 * Identifiers written as {@code "namespace:path"}. A missing namespace means {@code minecraft}.
 */
public final class IdentifierType implements ValueType<Identifier> {

    public static final IdentifierType INSTANCE = new IdentifierType();

    private IdentifierType(){
    }

    static Identifier parse(String text){
        Identifier identifier = Identifier.tryParse(text.trim());
        if(identifier == null || identifier.getPath().isEmpty())
            throw Elements.invalid("papyrus.type.identifier.invalid", "'%s' is not a valid id, use namespace:path", text);
        return identifier;
    }

    @Override
    public String getId(){
        return "papyrus:identifier";
    }

    @Override
    public ConfigElement write(Identifier value){
        return ConfigElement.of(value.toString());
    }

    @Override
    public Identifier read(ConfigElement element) throws InvalidValueException{
        return parse(Elements.readString(element));
    }

    @Override
    public void encode(Identifier value, PapyrusBuffer buffer){
        buffer.writeString(value.toString());
    }

    @Override
    public Identifier decode(PapyrusBuffer buffer) throws InvalidValueException{
        return parse(buffer.readString());
    }

    @Override
    public Identifier correct(Identifier value){
        return value;
    }

    @Override
    public String toText(Identifier value){
        return value.toString();
    }

    @Override
    public Identifier parseText(String text) throws InvalidValueException{
        return parse(text);
    }

    @Override
    public String getHint(){
        return "Format: namespace:path";
    }
}
