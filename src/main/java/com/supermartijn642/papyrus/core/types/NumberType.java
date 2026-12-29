package com.supermartijn642.papyrus.core.types;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.element.ConfigElement;
import com.supermartijn642.papyrus.api.type.InvalidValueException;
import com.supermartijn642.papyrus.api.type.ValueType;

import java.util.List;
import java.util.Objects;

/**
 * Numbers with an optional range. Reading never fails for numbers outside the range: {@link #validate} reports them and
 * {@link #correct} clamps them.
 */
public abstract class NumberType<N extends Number> implements ValueType<N> {

    private final String id;
    protected final N min;
    protected final N max;
    private final boolean bounded;
    private N special;
    private Message specialLabel;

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

    /**
     * Gives one number a meaning of its own: it's valid also outside the range, and the screen shows the label for it.
     * Only for a type that isn't shared yet.
     */
    public NumberType<N> markSpecial(N value, Message label){
        if(this.isNaN(Objects.requireNonNull(value)))
            throw new IllegalArgumentException("The special value can't be NaN!");
        this.special = value;
        this.specialLabel = Objects.requireNonNull(label);
        return this;
    }

    /**
     * The number with a meaning of its own, or null.
     */
    public N getSpecial(){
        return this.special;
    }

    /**
     * What the screen shows for the special number, or null without one.
     */
    public Message getSpecialLabel(){
        return this.specialLabel;
    }

    public boolean isSpecial(N value){
        return this.special != null && this.compare(value, this.special) == 0;
    }

    private boolean isSpecialInRange(){
        return this.compare(this.special, this.min) >= 0 && this.compare(this.special, this.max) <= 0;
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
        if(this.isSpecial(value))
            return List.of();
        if(this.isNaN(value) || this.compare(value, this.min) < 0 || this.compare(value, this.max) > 0){
            return List.of(this.special == null || this.isSpecialInRange() ? Message.translatable("papyrus.type.between", "Must be between %s and %s", this.min, this.max)
                : Message.translatable("papyrus.type.between_or", "Must be between %s and %s, or %s (%s)", this.min, this.max, this.special, this.specialLabel));
        }
        return List.of();
    }

    @Override
    public N correct(N value){
        if(this.isNaN(value))
            return null;
        if(this.isSpecial(value))
            return value;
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
        String range = this.bounded ? "Range: " + this.min + " to " + this.max : null;
        if(this.special == null)
            return range;
        String label = "'" + this.specialLabel.getText() + "'";
        if(range == null)
            return "Use " + this.special + " for " + label;
        return range + (this.isSpecialInRange() ? ", where " + this.special + " is " : ", or " + this.special + " for ") + label;
    }
}
