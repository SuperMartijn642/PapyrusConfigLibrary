package com.supermartijn642.papyrus.core.builder;

import com.supermartijn642.papyrus.api.ApplyTiming;
import com.supermartijn642.papyrus.api.ConfigSide;
import com.supermartijn642.papyrus.api.builder.ListValueBuilder;
import com.supermartijn642.papyrus.api.type.ValueType;
import com.supermartijn642.papyrus.api.type.ValueTypes;
import com.supermartijn642.papyrus.core.config.CategoryImpl;
import com.supermartijn642.papyrus.core.config.ValueImpl;

import java.util.List;

public class ListValueImpl<E> extends ValueImpl<List<E>,ListValueBuilder<E>> implements ListValueBuilder<E> {

    private final ValueType<E> elementType;
    private int minSize = 0, maxSize = Integer.MAX_VALUE;
    private boolean noDuplicates;

    public ListValueImpl(String modid, String key, CategoryImpl category, ConfigSide side, ApplyTiming timing, ValueType<E> elementType){
        super(modid, key, category, side, timing);
        this.elementType = elementType;
    }

    @Override
    public ListValueBuilder<E> defaultValue(List<E> value){
        return super.defaultValue(value == null ? null : List.copyOf(value));
    }

    @Override
    public ListValueBuilder<E> fallback(List<E> value){
        return super.fallback(value == null ? null : List.copyOf(value));
    }

    @Override
    public ListValueBuilder<E> size(int min, int max){
        this.checkNotFrozen();
        if(min < 0 || min > max)
            throw new IllegalArgumentException("Size range " + min + " to " + max + " of '" + this.getPath() + "' is invalid!");
        this.minSize = min;
        this.maxSize = max;
        return this;
    }

    @Override
    public ListValueBuilder<E> noDuplicates(){
        this.checkNotFrozen();
        this.noDuplicates = true;
        return this;
    }

    @Override
    protected ValueType<List<E>> createType(){
        return ValueTypes.listType(this.elementType, this.minSize, this.maxSize, this.noDuplicates);
    }
}
