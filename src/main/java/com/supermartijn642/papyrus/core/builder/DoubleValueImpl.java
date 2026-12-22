package com.supermartijn642.papyrus.core.builder;

import com.supermartijn642.papyrus.api.ApplyTiming;
import com.supermartijn642.papyrus.api.ConfigSide;
import com.supermartijn642.papyrus.api.builder.DoubleValueBuilder;
import com.supermartijn642.papyrus.api.type.ValueType;
import com.supermartijn642.papyrus.api.type.ValueTypes;
import com.supermartijn642.papyrus.core.config.CategoryImpl;
import com.supermartijn642.papyrus.core.config.ValueImpl;

public class DoubleValueImpl extends ValueImpl<Double,DoubleValueBuilder> implements DoubleValueBuilder {

    private boolean hasRange;
    private double min, max;

    public DoubleValueImpl(String modid, String key, CategoryImpl category, ConfigSide side, ApplyTiming timing){
        super(modid, key, category, side, timing);
    }

    @Override
    public DoubleValueBuilder range(double min, double max){
        this.checkNotFrozen();
        if(!(min <= max))
            throw new IllegalArgumentException("Minimum " + min + " of '" + this.getPath() + "' is larger than maximum " + max + "!");
        this.hasRange = true;
        this.min = min;
        this.max = max;
        return this;
    }

    @Override
    public DoubleValueBuilder defaultValue(double value){
        return this.defaultValue(Double.valueOf(value));
    }

    @Override
    protected ValueType<Double> createType(){
        return this.hasRange ? ValueTypes.doubleType(this.min, this.max) : ValueTypes.doubleType();
    }
}
