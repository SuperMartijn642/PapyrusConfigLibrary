package com.supermartijn642.papyrus.core.types;

import com.supermartijn642.papyrus.api.element.ConfigElement;
import com.supermartijn642.papyrus.api.type.InvalidValueException;
import com.supermartijn642.papyrus.api.type.PapyrusBuffer;

public final class DoubleType extends NumberType<Double> {

    public static final DoubleType UNBOUNDED = new DoubleType(-Double.MAX_VALUE, Double.MAX_VALUE);

    public DoubleType(double min, double max){
        super("papyrus:double", min, max, min != -Double.MAX_VALUE || max != Double.MAX_VALUE);
        if(!(min <= max))
            throw new IllegalArgumentException("Minimum " + min + " is larger than maximum " + max + "!");
    }

    @Override
    protected int compare(Double a, Double b){
        // Not Double.compare, which orders -0.0 below 0.0 (NaN is handled by the caller)
        return a < b ? -1 : a > b ? 1 : 0;
    }

    @Override
    protected boolean isNaN(Double value){
        return value.isNaN();
    }

    @Override
    protected ConfigElement toElement(Double value){
        return ConfigElement.of(value.doubleValue());
    }

    @Override
    protected Double fromElement(ConfigElement element){
        // Adding 0.0 turns -0.0 into 0.0
        return Elements.readDouble(element) + 0.0;
    }

    @Override
    protected Double fromText(String text){
        return Elements.parseDouble(text) + 0.0;
    }

    @Override
    public void encode(Double value, PapyrusBuffer buffer){
        buffer.writeDouble(value);
    }

    @Override
    public Double decode(PapyrusBuffer buffer) throws InvalidValueException{
        return buffer.readDouble();
    }

    @Override
    public boolean areEqual(Double a, Double b){
        return a.doubleValue() == b.doubleValue() || (a.isNaN() && b.isNaN());
    }
}
