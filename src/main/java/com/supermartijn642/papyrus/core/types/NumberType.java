package com.supermartijn642.papyrus.core.types;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.element.ConfigElement;
import com.supermartijn642.papyrus.api.type.InvalidValueException;
import com.supermartijn642.papyrus.api.type.ValueType;

import java.util.List;

/**
 * Numbers with an optional range. Reading never fails for numbers outside the range: {@link #validate} reports them and
 * {@link #correct} clamps them.
 */
public abstract class NumberType<N extends Number> implements ValueType<N> {

    private final String id;
    protected final N min;
    protected final N max;
    private final boolean bounded;

    protected NumberType(String id, N min, N max, boolean bounded){
        this.id = id;
        this.min = min;
        this.max = max;
        this.bounded = bounded;
    }

    protected abstract int compare(N a, N b);

    protected abstract ConfigElement toElement(N value);

    protected abstract N fromElement(ConfigElement element);

    protected abstract N fromText(String text);

    protected boolean isNaN(N value){
        return false;
    }

    @Override
    public String getId(){
        return this.id;
    }

    public N getMin(){
        return this.min;
    }

    public N getMax(){
        return this.max;
    }

    /**
     * Whether the range is narrower than all numbers of the type.
     */
    public boolean isBounded(){
        return this.bounded;
    }

    @Override
    public ConfigElement write(N value){
        return this.toElement(value);
    }

    @Override
    public N read(ConfigElement element) throws InvalidValueException{
        return this.fromElement(element);
    }

    @Override
    public List<Message> validate(N value){
        if(this.isNaN(value) || this.compare(value, this.min) < 0 || this.compare(value, this.max) > 0)
            return List.of(Message.translatable("papyrus.type.between", "Must be between %s and %s", this.min, this.max));
        return List.of();
    }

    @Override
    public N correct(N value){
        if(this.isNaN(value))
            return null;
        if(this.compare(value, this.min) < 0)
            return this.min;
        if(this.compare(value, this.max) > 0)
            return this.max;
        return value;
    }

    @Override
    public String toText(N value){
        return value.toString();
    }

    @Override
    public N parseText(String text) throws InvalidValueException{
        return this.fromText(text);
    }

    @Override
    public String getHint(){
        return this.bounded ? "Range: " + this.min + " to " + this.max : null;
    }
}
