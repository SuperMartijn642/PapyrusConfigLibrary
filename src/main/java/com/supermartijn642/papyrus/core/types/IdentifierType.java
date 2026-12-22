package com.supermartijn642.papyrus.core.types;

import com.supermartijn642.papyrus.api.element.ConfigElement;
import com.supermartijn642.papyrus.api.type.InvalidValueException;
import com.supermartijn642.papyrus.api.type.PapyrusBuffer;
import com.supermartijn642.papyrus.api.type.ValueType;
import net.minecraft.resources.ResourceLocation;

/**
 * Identifiers written as {@code "namespace:path"}. A missing namespace means {@code minecraft}.
 */
public final class IdentifierType implements ValueType<ResourceLocation> {

    public static final IdentifierType INSTANCE = new IdentifierType();

    private IdentifierType(){
    }

    static ResourceLocation parse(String text){
        ResourceLocation identifier = ResourceLocation.tryParse(text.trim());
        if(identifier == null || identifier.getPath().isEmpty())
            throw Elements.invalid("papyrus.type.identifier.invalid", "'%s' is not a valid id, use namespace:path", text);
        return identifier;
    }

    @Override
    public String getId(){
        return "papyrus:identifier";
    }

    @Override
    public ConfigElement write(ResourceLocation value){
        return ConfigElement.of(value.toString());
    }

    @Override
    public ResourceLocation read(ConfigElement element) throws InvalidValueException{
        return parse(Elements.readString(element));
    }

    @Override
    public void encode(ResourceLocation value, PapyrusBuffer buffer){
        buffer.writeString(value.toString());
    }

    @Override
    public ResourceLocation decode(PapyrusBuffer buffer) throws InvalidValueException{
        return parse(buffer.readString());
    }

    @Override
    public ResourceLocation correct(ResourceLocation value){
        return value;
    }

    @Override
    public String toText(ResourceLocation value){
        return value.toString();
    }

    @Override
    public ResourceLocation parseText(String text) throws InvalidValueException{
        return parse(text);
    }

    @Override
    public String getHint(){
        return "Format: namespace:path";
    }
}
