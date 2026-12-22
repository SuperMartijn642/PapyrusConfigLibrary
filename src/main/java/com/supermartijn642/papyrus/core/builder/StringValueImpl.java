package com.supermartijn642.papyrus.core.builder;

import com.supermartijn642.papyrus.api.ApplyTiming;
import com.supermartijn642.papyrus.api.ConfigSide;
import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.builder.StringValueBuilder;
import com.supermartijn642.papyrus.api.type.ValueType;
import com.supermartijn642.papyrus.api.type.ValueTypes;
import com.supermartijn642.papyrus.core.config.CategoryImpl;
import com.supermartijn642.papyrus.core.config.ValueImpl;

import java.util.Objects;
import java.util.regex.Pattern;

public class StringValueImpl extends ValueImpl<String,StringValueBuilder> implements StringValueBuilder {

    private int minLength = 0, maxLength = Integer.MAX_VALUE;
    private Pattern pattern;
    private Message patternDescription;

    public StringValueImpl(String modid, String key, CategoryImpl category, ConfigSide side, ApplyTiming timing){
        super(modid, key, category, side, timing);
    }

    @Override
    public StringValueBuilder length(int min, int max){
        this.checkNotFrozen();
        if(min < 0 || min > max)
            throw new IllegalArgumentException("Length range " + min + " to " + max + " of '" + this.getPath() + "' is invalid!");
        this.minLength = min;
        this.maxLength = max;
        return this;
    }

    @Override
    public StringValueBuilder maxLength(int max){
        return this.length(Math.min(this.minLength, max), max);
    }

    @Override
    public StringValueBuilder pattern(String regex, Message description){
        this.checkNotFrozen();
        this.pattern = Pattern.compile(regex);
        this.patternDescription = Objects.requireNonNull(description);
        return this;
    }

    @Override
    protected ValueType<String> createType(){
        return this.minLength == 0 && this.maxLength == Integer.MAX_VALUE && this.pattern == null ? ValueTypes.stringType() : ValueTypes.stringType(this.minLength, this.maxLength, this.pattern, this.patternDescription);
    }
}
