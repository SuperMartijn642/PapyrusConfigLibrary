package com.supermartijn642.papyrus.core.types;

import com.supermartijn642.papyrus.api.element.ConfigElement;
import com.supermartijn642.papyrus.api.type.InvalidValueException;
import com.supermartijn642.papyrus.api.type.PapyrusBuffer;

public final class FloatType extends NumberType<Float> {

    public static final FloatType UNBOUNDED = new FloatType(-Float.MAX_VALUE, Float.MAX_VALUE);

    public FloatType(float min, float max){
        super("papyrus:float", min, max, min != -Float.MAX_VALUE || max != Float.MAX_VALUE);
        if(!(min <= max))
            throw new IllegalArgumentException("Minimum " + min + " is larger than maximum " + max + "!");
    }

    @Override
    protected int compare(Float a, Float b){
        // Not Float.compare, which orders -0.0 below 0.0 (NaN is handled by the caller)
        return a < b ? -1 : a > b ? 1 : 0;
    }

    @Override
    protected boolean isNaN(Float value){
        return value.isNaN();
    }

    @Override
    protected ConfigElement toElement(Float value){
        // Through the shortest decimal form, so 0.1f is written as 0.1
        return ConfigElement.of(Double.parseDouble(value.toString()));
    }

    @Override
    protected Float fromElement(ConfigElement element){
        // Adding 0.0 turns -0.0 into 0.0
        return (float)Elements.readDouble(element) + 0.0f;
    }

    @Override
    protected Float fromText(String text){
        return (float)Elements.parseDouble(text) + 0.0f;
    }

    @Override
    public void encode(Float value, PapyrusBuffer buffer){
        buffer.writeFloat(value);
    }

    @Override
    public Float decode(PapyrusBuffer buffer) throws InvalidValueException{
        return buffer.readFloat();
    }

    @Override
    public boolean areEqual(Float a, Float b){
        return a.floatValue() == b.floatValue() || (a.isNaN() && b.isNaN());
    }
}
