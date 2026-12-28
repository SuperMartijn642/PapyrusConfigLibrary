package com.supermartijn642.papyrus.core.builder;

import com.supermartijn642.papyrus.api.ApplyTiming;
import com.supermartijn642.papyrus.api.ConfigSide;
import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.builder.IntRangeWithDefaultBuilder;
import com.supermartijn642.papyrus.api.type.ValueType;
import com.supermartijn642.papyrus.api.value.IntRangeWithDefault;
import com.supermartijn642.papyrus.core.config.CategoryImpl;
import com.supermartijn642.papyrus.core.config.ValueImpl;
import com.supermartijn642.papyrus.core.types.IntRangeWithDefaultType;

import java.util.Objects;

public class IntRangeWithDefaultImpl extends ValueImpl<IntRangeWithDefault,IntRangeWithDefaultBuilder> implements IntRangeWithDefaultBuilder {

    private final int lowest, highest;
    private Message defaultName;

    public IntRangeWithDefaultImpl(String modid, String key, CategoryImpl category, ConfigSide side, ApplyTiming timing, int lowest, int highest){
        super(modid, key, category, side, timing);
        this.lowest = lowest;
        this.highest = highest;
    }

    @Override
    public IntRangeWithDefaultBuilder defaultName(Message name){
        this.checkNotFrozen();
        this.defaultName = Objects.requireNonNull(name);
        return this;
    }

    @Override
    protected ValueType<IntRangeWithDefault> createType(){
        return new IntRangeWithDefaultType(this.lowest, this.highest).withDefaultName(this.defaultName);
    }
}
