package com.supermartijn642.papyrus.core.types;

import com.supermartijn642.papyrus.api.element.ConfigElement;
import com.supermartijn642.papyrus.api.type.InvalidValueException;
import com.supermartijn642.papyrus.api.type.PapyrusBuffer;

public final class IntType extends NumberType<Integer> {

    public static final IntType UNBOUNDED = new IntType(Integer.MIN_VALUE, Integer.MAX_VALUE);

    public IntType(int min, int max){
        super("papyrus:int", min, max, min != Integer.MIN_VALUE || max != Integer.MAX_VALUE);
        if(min > max)
            throw new IllegalArgumentException("Minimum " + min + " is larger than maximum " + max + "!");
    }

    @Override
    protected int compare(Integer a, Integer b){
        return Integer.compare(a, b);
    }

    @Override
    protected ConfigElement toElement(Integer value){
        return ConfigElement.of(value);
    }

    @Override
    protected Integer fromElement(ConfigElement element){
        return Elements.readInt(element);
    }

    @Override
    protected Integer fromText(String text){
        return Elements.parseInt(text);
    }

    @Override
    public void encode(Integer value, PapyrusBuffer buffer){
        buffer.writeInt(value);
    }

    @Override
    public Integer decode(PapyrusBuffer buffer) throws InvalidValueException{
        return buffer.readInt();
    }
}
