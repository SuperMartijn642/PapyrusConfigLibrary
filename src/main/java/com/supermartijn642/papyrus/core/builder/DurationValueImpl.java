package com.supermartijn642.papyrus.core.builder;

import com.supermartijn642.papyrus.api.ApplyTiming;
import com.supermartijn642.papyrus.api.ConfigSide;
import com.supermartijn642.papyrus.api.builder.DurationValueBuilder;
import com.supermartijn642.papyrus.api.type.ValueType;
import com.supermartijn642.papyrus.api.type.ValueTypes;
import com.supermartijn642.papyrus.api.value.DurationUnit;
import com.supermartijn642.papyrus.core.config.CategoryImpl;
import com.supermartijn642.papyrus.core.config.ValueImpl;

public class DurationValueImpl extends ValueImpl<Long,DurationValueBuilder> implements DurationValueBuilder {

    private final DurationUnit unit;
    private long min = 0, max = Long.MAX_VALUE;

    public DurationValueImpl(String modid, String key, CategoryImpl category, ConfigSide side, ApplyTiming timing, DurationUnit unit){
        super(modid, key, category, side, timing);
        this.unit = unit;
    }

    @Override
    public DurationValueBuilder range(long min, long max){
        this.checkNotFrozen();
        if(min > max)
            throw new IllegalArgumentException("Minimum " + min + " of '" + this.getPath() + "' is larger than maximum " + max + "!");
        this.min = min;
        this.max = max;
        return this;
    }

    @Override
    public DurationValueBuilder defaultValue(long value){
        return this.defaultValue(Long.valueOf(value));
    }

    @Override
    protected ValueType<Long> createType(){
        return ValueTypes.durationType(this.unit, this.min, this.max);
    }
}
