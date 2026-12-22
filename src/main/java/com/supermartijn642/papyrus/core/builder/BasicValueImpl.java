package com.supermartijn642.papyrus.core.builder;

import com.supermartijn642.papyrus.api.ApplyTiming;
import com.supermartijn642.papyrus.api.ConfigSide;
import com.supermartijn642.papyrus.api.builder.BasicValueBuilder;
import com.supermartijn642.papyrus.api.type.ValueType;
import com.supermartijn642.papyrus.core.config.CategoryImpl;
import com.supermartijn642.papyrus.core.config.ValueImpl;

import java.util.function.Supplier;

public class BasicValueImpl<T> extends ValueImpl<T,BasicValueBuilder<T>> implements BasicValueBuilder<T> {

    private final Supplier<ValueType<T>> typeFactory;

    public BasicValueImpl(String modid, String key, CategoryImpl category, ConfigSide side, ApplyTiming timing, Supplier<ValueType<T>> typeFactory){
        super(modid, key, category, side, timing);
        this.typeFactory = typeFactory;
    }

    @Override
    protected ValueType<T> createType(){
        return this.typeFactory.get();
    }
}
