package com.supermartijn642.papyrus.core.types;

import com.supermartijn642.papyrus.api.element.ConfigElement;
import com.supermartijn642.papyrus.api.type.InvalidValueException;
import com.supermartijn642.papyrus.api.type.PapyrusBuffer;
import com.supermartijn642.papyrus.api.type.ValueType;

import java.util.List;
import java.util.Locale;

/**
 * Enum constants, read in any case. Written in lowercase, or as {@code name()} for the old API's enums, which 1.1.x reads
 * case-sensitively.
 */
public final class EnumType<E extends Enum<E>> implements ValueType<E> {

    private final E[] constants;
    private final boolean keepCase;

    public EnumType(Class<E> enumClass, boolean keepCase){
        this.constants = enumClass.getEnumConstants();
        this.keepCase = keepCase;
        if(this.constants == null)
            throw new IllegalArgumentException("Class '" + enumClass.getName() + "' is not an enum!");
    }

    @Override
    public String getId(){
        return this.keepCase ? "papyrus:legacy_enum" : "papyrus:enum";
    }

    public List<E> getConstants(){
        return List.of(this.constants);
    }

    private String nameOf(E value){
        return this.keepCase ? value.name() : value.name().toLowerCase(Locale.ROOT);
    }

    private E find(String name){
        String trimmed = name.trim();
        for(E constant : this.constants){
            if(constant.name().equals(trimmed))
                return constant;
        }
        for(E constant : this.constants){
            if(constant.name().equalsIgnoreCase(trimmed))
                return constant;
        }
        return null;
    }

    private String options(){
        StringBuilder builder = new StringBuilder();
        for(E constant : this.constants){
            if(!builder.isEmpty())
                builder.append(", ");
            builder.append(this.nameOf(constant));
        }
        return builder.toString();
    }

    @Override
    public ConfigElement write(E value){
        return ConfigElement.of(this.nameOf(value));
    }

    @Override
    public E read(ConfigElement element) throws InvalidValueException{
        return this.parseText(Elements.readString(element));
    }

    @Override
    public void encode(E value, PapyrusBuffer buffer){
        buffer.writeString(value.name());
    }

    @Override
    public E decode(PapyrusBuffer buffer) throws InvalidValueException{
        return this.parseText(buffer.readString());
    }

    @Override
    public E correct(E value){
        return value;
    }

    @Override
    public String toText(E value){
        return this.nameOf(value);
    }

    @Override
    public E parseText(String text) throws InvalidValueException{
        E value = this.find(text);
        if(value == null)
            throw Elements.invalid("papyrus.type.enum.unknown", "'%s' is not one of: %s", text, this.options());
        return value;
    }

    @Override
    public String getHint(){
        return "Options: " + this.options();
    }
}
