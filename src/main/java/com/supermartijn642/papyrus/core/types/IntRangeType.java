package com.supermartijn642.papyrus.core.types;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.element.ConfigElement;
import com.supermartijn642.papyrus.api.element.ConfigTable;
import com.supermartijn642.papyrus.api.type.InvalidValueException;
import com.supermartijn642.papyrus.api.type.PapyrusBuffer;
import com.supermartijn642.papyrus.api.type.ValueType;
import com.supermartijn642.papyrus.api.value.IntRange;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A minimum and maximum, written as an inline table {@code {min = 1, max = 5}}. Both ends have to be within
 * {@code lowest} and {@code highest}.
 */
public final class IntRangeType implements ValueType<IntRange> {

    private static final Pattern TEXT = Pattern.compile("\\s*(-?\\d+)\\s*(?:\\.\\.|to|-)\\s*(-?\\d+)\\s*");

    private final int lowest;
    private final int highest;

    public IntRangeType(int lowest, int highest){
        if(lowest > highest)
            throw new IllegalArgumentException("Lowest " + lowest + " is larger than highest " + highest + "!");
        this.lowest = lowest;
        this.highest = highest;
    }

    @Override
    public String getId(){
        return "papyrus:int_range";
    }

    public int getLowest(){
        return this.lowest;
    }

    public int getHighest(){
        return this.highest;
    }

    private IntRange create(int min, int max){
        if(min > max)
            throw Elements.invalid("papyrus.type.range.order", "The minimum can't be larger than the maximum");
        return new IntRange(min, max);
    }

    @Override
    public ConfigElement write(IntRange value){
        ConfigTable table = ConfigTable.inline();
        table.put("min", ConfigElement.of(value.min()));
        table.put("max", ConfigElement.of(value.max()));
        return table;
    }

    @Override
    public IntRange read(ConfigElement element) throws InvalidValueException{
        if(element.isString())
            return this.parseText(element.asString());
        ConfigTable table = Elements.readTable(element);
        ConfigElement min = table.get("min");
        ConfigElement max = table.get("max");
        if(min == null)
            throw Elements.missingField("min");
        if(max == null)
            throw Elements.missingField("max");
        return this.create(Elements.readInt(min), Elements.readInt(max));
    }

    @Override
    public void encode(IntRange value, PapyrusBuffer buffer){
        buffer.writeInt(value.min());
        buffer.writeInt(value.max());
    }

    @Override
    public IntRange decode(PapyrusBuffer buffer) throws InvalidValueException{
        return this.create(buffer.readInt(), buffer.readInt());
    }

    @Override
    public List<Message> validate(IntRange value){
        if(value.min() < this.lowest || value.max() > this.highest)
            return List.of(Message.translatable("papyrus.type.range.bounds", "Both ends must be between %s and %s", this.lowest, this.highest));
        return List.of();
    }

    @Override
    public IntRange correct(IntRange value){
        return new IntRange(Math.max(this.lowest, Math.min(this.highest, value.min())), Math.max(this.lowest, Math.min(this.highest, value.max())));
    }

    @Override
    public String toText(IntRange value){
        return value.min() + ".." + value.max();
    }

    @Override
    public IntRange parseText(String text) throws InvalidValueException{
        Matcher matcher = TEXT.matcher(text);
        if(!matcher.matches())
            throw Elements.invalid("papyrus.type.range.invalid", "'%s' is not a range, use the form min..max", text);
        return this.create(Elements.parseInt(matcher.group(1)), Elements.parseInt(matcher.group(2)));
    }

    @Override
    public String getHint(){
        if(this.lowest == Integer.MIN_VALUE && this.highest == Integer.MAX_VALUE)
            return "Format: {min = 1, max = 5}, the minimum can't be larger than the maximum";
        return "Format: {min = 1, max = 5}, both between " + this.lowest + " and " + this.highest;
    }
}
