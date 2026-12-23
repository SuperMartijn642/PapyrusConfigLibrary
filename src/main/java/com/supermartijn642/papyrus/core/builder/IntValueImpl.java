package com.supermartijn642.papyrus.core.builder;

import com.supermartijn642.papyrus.api.ApplyTiming;
import com.supermartijn642.papyrus.api.ConfigSide;
import com.supermartijn642.papyrus.api.builder.IntValueBuilder;
import com.supermartijn642.papyrus.api.type.ValueType;
import com.supermartijn642.papyrus.api.type.ValueTypes;
import com.supermartijn642.papyrus.core.config.CategoryImpl;
import com.supermartijn642.papyrus.core.config.ValueImpl;

public class IntValueImpl extends ValueImpl<Integer,IntValueBuilder> implements IntValueBuilder {

    private int min = Integer.MIN_VALUE, max = Integer.MAX_VALUE;

    public IntValueImpl(String modid, String key, CategoryImpl category, ConfigSide side, ApplyTiming timing){
        super(modid, key, category, side, timing);
    }

    @Override
    public IntValueBuilder range(int min, int max){
        this.checkNotFrozen();
        if(min > max)
            throw new IllegalArgumentException("Minimum " + min + " of '" + this.getPath() + "' is larger than maximum " + max + "!");
        this.min = min;
        this.max = max;
        return this;
    }

    @Override
    protected ValueType<Integer> createType(){
        return this.min == Integer.MIN_VALUE && this.max == Integer.MAX_VALUE ? ValueTypes.intType() : ValueTypes.intType(this.min, this.max);
    }
}
