package com.supermartijn642.papyrus.core.screen.editor;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.element.ConfigElement;
import com.supermartijn642.papyrus.api.type.InvalidValueException;
import com.supermartijn642.papyrus.api.type.PapyrusBuffer;
import com.supermartijn642.papyrus.api.type.ValueType;
import com.supermartijn642.papyrus.core.types.FilterType;

/**
 * One entry of a filter (an id, a {@code #tag} or a {@code @modid}) as a value of its own, so the filter editor can use the
 * list rows. Never written to a file: the filter writes its entries.
 */
public class FilterEntryType implements ValueType<String> {

    private final FilterType<?> filterType;

    public FilterEntryType(FilterType<?> filterType){
        this.filterType = filterType;
    }

    @Override
    public String getId(){
        return "papyrus:filter_entry";
    }

    @Override
    public ConfigElement write(String value){
        return ConfigElement.of(value);
    }

    @Override
    public String read(ConfigElement element) throws InvalidValueException{
        if(!element.isString())
            throw new InvalidValueException(Message.literal("A filter entry is a string"));
        return element.asString();
    }

    @Override
    public void encode(String value, PapyrusBuffer buffer){
        buffer.writeString(value);
    }

    @Override
    public String decode(PapyrusBuffer buffer) throws InvalidValueException{
        return buffer.readString();
    }

    @Override
    public String toText(String value){
        return value;
    }

    @Override
    public String parseText(String text) throws InvalidValueException{
        return FilterEntries.normalize(this.filterType, text);
    }

    @Override
    public String getHint(){
        return "minecraft:stone, #c:ores or @create";
    }
}
