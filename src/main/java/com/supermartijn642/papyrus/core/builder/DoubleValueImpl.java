package com.supermartijn642.papyrus.core.builder;

import com.supermartijn642.papyrus.api.ApplyTiming;
import com.supermartijn642.papyrus.api.ConfigSide;
import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.builder.DoubleValueBuilder;
import com.supermartijn642.papyrus.api.type.ValueType;
import com.supermartijn642.papyrus.api.type.ValueTypes;
import com.supermartijn642.papyrus.core.config.CategoryImpl;
import com.supermartijn642.papyrus.core.config.ValueImpl;
import com.supermartijn642.papyrus.core.types.DoubleType;

import java.util.Objects;

public class DoubleValueImpl extends ValueImpl<Double,DoubleValueBuilder> implements DoubleValueBuilder {

    private boolean hasRange;
    private double min, max;
    private Double special;
    private Message specialLabel;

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
    public DoubleValueBuilder specialValue(double value, Message label){
        this.checkNotFrozen();
        this.special = value;
        this.specialLabel = Objects.requireNonNull(label);
        return this;
    }

    @Override
    protected ValueType<Double> createType(){
        if(this.special != null){
            DoubleType type = this.hasRange ? new DoubleType(this.min, this.max) : new DoubleType(-Double.MAX_VALUE, Double.MAX_VALUE);
            return type.markSpecial(this.special, this.specialLabel);
        }
        return this.hasRange ? ValueTypes.doubleType(this.min, this.max) : ValueTypes.doubleType();
    }
}
