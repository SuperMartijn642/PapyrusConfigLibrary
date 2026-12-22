package com.supermartijn642.papyrus.core.builder;

import com.supermartijn642.papyrus.api.ApplyTiming;
import com.supermartijn642.papyrus.api.ConfigSide;
import com.supermartijn642.papyrus.api.builder.FloatValueBuilder;
import com.supermartijn642.papyrus.api.type.ValueType;
import com.supermartijn642.papyrus.api.type.ValueTypes;
import com.supermartijn642.papyrus.core.config.CategoryImpl;
import com.supermartijn642.papyrus.core.config.ValueImpl;

public class FloatValueImpl extends ValueImpl<Float,FloatValueBuilder> implements FloatValueBuilder {

    private boolean hasRange;
    private float min, max;

    public FloatValueImpl(String modid, String key, CategoryImpl category, ConfigSide side, ApplyTiming timing){
        super(modid, key, category, side, timing);
    }

    @Override
    public FloatValueBuilder range(float min, float max){
        this.checkNotFrozen();
        if(!(min <= max))
            throw new IllegalArgumentException("Minimum " + min + " of '" + this.getPath() + "' is larger than maximum " + max + "!");
        this.hasRange = true;
        this.min = min;
        this.max = max;
        return this;
    }

    @Override
    public FloatValueBuilder defaultValue(float value){
        return this.defaultValue(Float.valueOf(value));
    }

    @Override
    protected ValueType<Float> createType(){
        return this.hasRange ? ValueTypes.floatType(this.min, this.max) : ValueTypes.floatType();
    }
}
