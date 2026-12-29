package com.supermartijn642.papyrus.core.types;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.element.ConfigElement;
import com.supermartijn642.papyrus.api.element.ConfigTable;
import com.supermartijn642.papyrus.api.type.InvalidValueException;
import com.supermartijn642.papyrus.api.type.PapyrusBuffer;
import com.supermartijn642.papyrus.api.type.ValueType;
import com.supermartijn642.papyrus.api.value.IntRangeWithDefault;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A minimum, maximum and default, written as an inline table {@code {min = 3, max = 11, default = 8}}. The ends have to
 * be within {@code lowest} and {@code highest}, the default between the ends.
 */
public final class IntRangeWithDefaultType implements ValueType<IntRangeWithDefault> {

    private static final Pattern TEXT = Pattern.compile(
        "\\s*(-?\\d+)\\s*(?:\\.\\.|to|-)\\s*(-?\\d+)\\s*(?:,\\s*(?:default\\s*)?|default\\s*)(-?\\d+)\\s*");

    private final int lowest;
    private final int highest;
    private final Message defaultName;

    public IntRangeWithDefaultType(int lowest, int highest){
        this(lowest, highest, null);
    }

    private IntRangeWithDefaultType(int lowest, int highest, Message defaultName){
        if(lowest > highest)
            throw new IllegalArgumentException("Lowest " + lowest + " is larger than highest " + highest + "!");
        this.lowest = lowest;
        this.highest = highest;
        this.defaultName = defaultName;
    }

    /**
     * This type with a name for the default, such as "Usual size".
     */
    public IntRangeWithDefaultType withDefaultName(Message defaultName){
        return new IntRangeWithDefaultType(this.lowest, this.highest, defaultName);
    }

    /**
     * What the mod calls the default, or null.
     */
    public Message getDefaultName(){
        return this.defaultName;
    }

    @Override
    public String getId(){
        return "papyrus:int_range_with_default";
    }

    public int getLowest(){
        return this.lowest;
    }

    public int getHighest(){
        return this.highest;
    }

    private IntRangeWithDefault create(int min, int max, int defaultValue){
        if(min > max)
            throw Elements.invalid("papyrus.type.range.order", "The minimum can't be larger than the maximum");
        return new IntRangeWithDefault(min, max, defaultValue);
    }

    @Override
    public ConfigElement write(IntRangeWithDefault value){
        ConfigTable table = ConfigTable.inline();
        table.put("min", ConfigElement.of(value.min()));
        table.put("max", ConfigElement.of(value.max()));
        table.put("default", ConfigElement.of(value.defaultValue()));
        return table;
    }

    @Override
    public IntRangeWithDefault read(ConfigElement element) throws InvalidValueException{
        if(element.isString())
            return this.parseText(element.asString());
        ConfigTable table = Elements.readTable(element);
        ConfigElement min = table.get("min");
        ConfigElement max = table.get("max");
        ConfigElement defaultValue = table.get("default");
        if(min == null)
            throw Elements.missingField("min");
        if(max == null)
            throw Elements.missingField("max");
        if(defaultValue == null)
            throw Elements.missingField("default");
        return this.create(Elements.readInt(min), Elements.readInt(max), Elements.readInt(defaultValue));
    }

    @Override
    public void encode(IntRangeWithDefault value, PapyrusBuffer buffer){
        buffer.writeInt(value.min());
        buffer.writeInt(value.max());
        buffer.writeInt(value.defaultValue());
    }

    @Override
    public IntRangeWithDefault decode(PapyrusBuffer buffer) throws InvalidValueException{
        return this.create(buffer.readInt(), buffer.readInt(), buffer.readInt());
    }

    @Override
    public List<Message> validate(IntRangeWithDefault value){
        List<Message> problems = new ArrayList<>(2);
        if(value.min() < this.lowest || value.max() > this.highest)
            problems.add(Message.translatable("papyrus.type.range.bounds", "Both ends must be between %s and %s", this.lowest, this.highest));
        if(!value.contains(value.defaultValue()))
            problems.add(Message.translatable("papyrus.type.range.default", "The default must be between %s and %s", value.min(), value.max()));
        return problems;
    }

    @Override
    public IntRangeWithDefault correct(IntRangeWithDefault value){
        int min = Math.max(this.lowest, Math.min(this.highest, value.min()));
        int max = Math.max(this.lowest, Math.min(this.highest, value.max()));
        return new IntRangeWithDefault(min, max, Math.max(min, Math.min(max, value.defaultValue())));
    }

    @Override
    public String toText(IntRangeWithDefault value){
        return value.min() + ".." + value.max() + ", default " + value.defaultValue();
    }

    @Override
    public IntRangeWithDefault parseText(String text) throws InvalidValueException{
        Matcher matcher = TEXT.matcher(text);
        if(!matcher.matches())
            throw Elements.invalid("papyrus.type.range.invalid_default", "'%s' is not a range with a default, use the form min..max, default number", text);
        return this.create(Elements.parseInt(matcher.group(1)), Elements.parseInt(matcher.group(2)), Elements.parseInt(matcher.group(3)));
    }

    private boolean contains(int value){
        return value >= this.lowest && value <= this.highest;
    }

    @Override
    public String getHint(){
        // The example has to be one the setting accepts
        boolean usual = this.contains(3) && this.contains(8) && this.contains(11);
        int min = usual ? 3 : this.lowest, max = usual ? 11 : this.highest;
        int example = usual ? 8 : (int)(((long)min + max) / 2);
        String format = "Format: {min = " + min + ", max = " + max + ", default = " + example + "}, the default from the minimum to the maximum";
        if(this.lowest == Integer.MIN_VALUE && this.highest == Integer.MAX_VALUE)
            return format;
        return format + ", both ends between " + this.lowest + " and " + this.highest;
    }
}
