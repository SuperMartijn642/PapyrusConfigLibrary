package com.supermartijn642.papyrus.core.types;

import com.supermartijn642.papyrus.api.element.ConfigElement;
import com.supermartijn642.papyrus.api.type.InvalidValueException;
import com.supermartijn642.papyrus.api.type.PapyrusBuffer;

public final class LongType extends NumberType<Long> {

    public static final LongType UNBOUNDED = new LongType(Long.MIN_VALUE, Long.MAX_VALUE);

    public LongType(long min, long max){
        super("papyrus:long", min, max, min != Long.MIN_VALUE || max != Long.MAX_VALUE);
        if(min > max)
            throw new IllegalArgumentException("Minimum " + min + " is larger than maximum " + max + "!");
    }

    @Override
    protected int compare(Long a, Long b){
        return Long.compare(a, b);
    }

    @Override
    protected ConfigElement toElement(Long value){
        return ConfigElement.of(value);
    }

    @Override
    protected Long fromElement(ConfigElement element){
        return Elements.readLong(element);
    }

    @Override
    protected Long fromText(String text){
        return Elements.parseLong(text);
    }

    @Override
    public void encode(Long value, PapyrusBuffer buffer){
        buffer.writeLong(value);
    }

    @Override
    public Long decode(PapyrusBuffer buffer) throws InvalidValueException{
        return buffer.readLong();
    }
}
