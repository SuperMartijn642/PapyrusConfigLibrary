package com.supermartijn642.papyrus.core.types;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.element.ConfigElement;
import com.supermartijn642.papyrus.api.element.ConfigTable;
import com.supermartijn642.papyrus.api.type.InvalidValueException;
import com.supermartijn642.papyrus.api.type.PapyrusBuffer;
import com.supermartijn642.papyrus.api.type.ValueType;
import com.supermartijn642.papyrus.api.value.DoubleRange;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A minimum and maximum, written as an inline table {@code {min = 0.5, max = 2.0}}. Both ends have to be within
 * {@code lowest} and {@code highest}.
 */
public final class DoubleRangeType implements ValueType<DoubleRange> {

    private static final String NUMBER = "(?:[+-]?(?:Infinity|inf)|[nN]a[nN]|-?\\d+(?:\\.\\d+)?(?:[eE][+-]?\\d+)?)";
    private static final Pattern TEXT = Pattern.compile("\\s*(" + NUMBER + ")\\s*(?:\\.\\.|to|-)\\s*(" + NUMBER + ")\\s*");

    private final double lowest;
    private final double highest;

    public DoubleRangeType(double lowest, double highest){
        if(!(lowest <= highest))
            throw new IllegalArgumentException("Lowest " + lowest + " is larger than highest " + highest + "!");
        this.lowest = lowest;
        this.highest = highest;
    }

    @Override
    public String getId(){
        return "papyrus:double_range";
    }

    public double getLowest(){
        return this.lowest;
    }

    public double getHighest(){
        return this.highest;
    }

    private DoubleRange create(double min, double max){
        if(Double.isNaN(min))
            throw Elements.invalid("papyrus.type.number.invalid", "'%s' is not a number", min);
        if(Double.isNaN(max))
            throw Elements.invalid("papyrus.type.number.invalid", "'%s' is not a number", max);
        if(!(min <= max))
            throw Elements.invalid("papyrus.type.range.order", "The minimum can't be larger than the maximum");
        return new DoubleRange(min, max);
    }

    @Override
    public ConfigElement write(DoubleRange value){
        ConfigTable table = ConfigTable.inline();
        table.put("min", ConfigElement.of(value.min()));
        table.put("max", ConfigElement.of(value.max()));
        return table;
    }

    @Override
    public DoubleRange read(ConfigElement element) throws InvalidValueException{
        if(element.isString())
            return this.parseText(element.asString());
        ConfigTable table = Elements.readTable(element);
        ConfigElement min = table.get("min");
        ConfigElement max = table.get("max");
        if(min == null)
            throw Elements.missingField("min");
        if(max == null)
            throw Elements.missingField("max");
        return this.create(Elements.readDouble(min), Elements.readDouble(max));
    }

    @Override
    public void encode(DoubleRange value, PapyrusBuffer buffer){
        buffer.writeDouble(value.min());
        buffer.writeDouble(value.max());
    }

    @Override
    public DoubleRange decode(PapyrusBuffer buffer) throws InvalidValueException{
        return this.create(buffer.readDouble(), buffer.readDouble());
    }

    @Override
    public List<Message> validate(DoubleRange value){
        if(value.min() < this.lowest || value.max() > this.highest)
            return List.of(Message.translatable("papyrus.type.range.bounds", "Both ends must be between %s and %s", this.lowest, this.highest));
        return List.of();
    }

    @Override
    public DoubleRange correct(DoubleRange value){
        return new DoubleRange(Math.max(this.lowest, Math.min(this.highest, value.min())), Math.max(this.lowest, Math.min(this.highest, value.max())));
    }

    @Override
    public String toText(DoubleRange value){
        return value.min() + ".." + value.max();
    }

    @Override
    public DoubleRange parseText(String text) throws InvalidValueException{
        Matcher matcher = TEXT.matcher(text);
        if(!matcher.matches())
            throw Elements.invalid("papyrus.type.range.invalid", "'%s' is not a range, use the form min..max", text);
        return this.create(Elements.parseDouble(matcher.group(1)), Elements.parseDouble(matcher.group(2)));
    }

    @Override
    public String getHint(){
        if(this.lowest == -Double.MAX_VALUE && this.highest == Double.MAX_VALUE)
            return "Format: {min = 0.5, max = 2.0}, the minimum can't be larger than the maximum";
        return "Format: {min = 0.5, max = 2.0}, both between " + this.lowest + " and " + this.highest;
    }
}
