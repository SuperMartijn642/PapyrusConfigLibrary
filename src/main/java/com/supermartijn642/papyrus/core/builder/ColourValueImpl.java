package com.supermartijn642.papyrus.core.builder;

import com.supermartijn642.papyrus.api.ApplyTiming;
import com.supermartijn642.papyrus.api.ConfigSide;
import com.supermartijn642.papyrus.api.builder.ColourValueBuilder;
import com.supermartijn642.papyrus.api.type.ValueType;
import com.supermartijn642.papyrus.api.type.ValueTypes;
import com.supermartijn642.papyrus.core.config.CategoryImpl;
import com.supermartijn642.papyrus.core.config.ValueImpl;

public class ColourValueImpl extends ValueImpl<Integer,ColourValueBuilder> implements ColourValueBuilder {

    private boolean alpha;

    public ColourValueImpl(String modid, String key, CategoryImpl category, ConfigSide side, ApplyTiming timing){
        super(modid, key, category, side, timing);
    }

    @Override
    public ColourValueBuilder withAlpha(){
        this.checkNotFrozen();
        this.alpha = true;
        return this;
    }

    @Override
    protected ValueType<Integer> createType(){
        return ValueTypes.colourType(this.alpha);
    }
}
