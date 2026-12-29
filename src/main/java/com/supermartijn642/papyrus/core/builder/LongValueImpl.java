package com.supermartijn642.papyrus.core.builder;

import com.supermartijn642.papyrus.api.ApplyTiming;
import com.supermartijn642.papyrus.api.ConfigSide;
import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.builder.LongValueBuilder;
import com.supermartijn642.papyrus.api.type.ValueType;
import com.supermartijn642.papyrus.api.type.ValueTypes;
import com.supermartijn642.papyrus.core.config.CategoryImpl;
import com.supermartijn642.papyrus.core.config.ValueImpl;
import com.supermartijn642.papyrus.core.types.LongType;

import java.util.Objects;

public class LongValueImpl extends ValueImpl<Long,LongValueBuilder> implements LongValueBuilder {

    private long min = Long.MIN_VALUE, max = Long.MAX_VALUE;
    private Long special;
    private Message specialLabel;

    public LongValueImpl(String modid, String key, CategoryImpl category, ConfigSide side, ApplyTiming timing){
        super(modid, key, category, side, timing);
    }

    @Override
    public LongValueBuilder range(long min, long max){
        this.checkNotFrozen();
        if(min > max)
            throw new IllegalArgumentException("Minimum " + min + " of '" + this.getPath() + "' is larger than maximum " + max + "!");
        this.min = min;
        this.max = max;
        return this;
    }

    @Override
    public LongValueBuilder defaultValue(long value){
        return this.defaultValue(Long.valueOf(value));
    }

    @Override
    public LongValueBuilder specialValue(long value, Message label){
        this.checkNotFrozen();
        this.special = value;
        this.specialLabel = Objects.requireNonNull(label);
        return this;
    }

    @Override
    protected ValueType<Long> createType(){
        if(this.special != null)
            return new LongType(this.min, this.max).markSpecial(this.special, this.specialLabel);
        return this.min == Long.MIN_VALUE && this.max == Long.MAX_VALUE ? ValueTypes.longType() : ValueTypes.longType(this.min, this.max);
    }
}
