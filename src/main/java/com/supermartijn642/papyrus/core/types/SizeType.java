package com.supermartijn642.papyrus.core.types;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.element.ConfigElement;
import com.supermartijn642.papyrus.api.element.ConfigTable;
import com.supermartijn642.papyrus.api.type.InvalidValueException;
import com.supermartijn642.papyrus.api.type.PapyrusBuffer;
import com.supermartijn642.papyrus.api.type.ValueType;
import com.supermartijn642.papyrus.api.value.Size;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Rows and columns, written as {@code "4x9"}. A table with {@code rows} and {@code columns} is read too.
 */
public final class SizeType implements ValueType<Size> {

    private static final Pattern TEXT = Pattern.compile("\\s*(\\d+)\\s*[xX\\u00D7]\\s*(\\d+)\\s*");

    private final int maxRows;
    private final int maxColumns;

    public SizeType(int maxRows, int maxColumns){
        if(maxRows < 1 || maxColumns < 1)
            throw new IllegalArgumentException("Maximum size " + maxRows + "x" + maxColumns + " must be at least 1x1!");
        this.maxRows = maxRows;
        this.maxColumns = maxColumns;
    }

    @Override
    public String getId(){
        return "papyrus:size";
    }

    public int getMaxRows(){
        return this.maxRows;
    }

    public int getMaxColumns(){
        return this.maxColumns;
    }

    private Size create(int rows, int columns){
        if(rows < 1 || columns < 1)
            throw Elements.invalid("papyrus.type.size.small", "Rows and columns must be at least 1");
        return new Size(rows, columns);
    }

    @Override
    public ConfigElement write(Size value){
        return ConfigElement.of(value.toString());
    }

    @Override
    public Size read(ConfigElement element) throws InvalidValueException{
        if(element.isString())
            return this.parseText(element.asString());
        if(element.isTable()){
            ConfigTable table = element.asTable();
            ConfigElement rows = table.get("rows");
            ConfigElement columns = table.get("columns");
            if(rows == null)
                throw Elements.missingField("rows");
            if(columns == null)
                throw Elements.missingField("columns");
            return this.create(Elements.readInt(rows), Elements.readInt(columns));
        }
        throw Elements.expected("a size such as \"4x9\"", element);
    }

    @Override
    public void encode(Size value, PapyrusBuffer buffer){
        buffer.writeVarInt(value.rows());
        buffer.writeVarInt(value.columns());
    }

    @Override
    public Size decode(PapyrusBuffer buffer) throws InvalidValueException{
        return this.create(buffer.readVarInt(), buffer.readVarInt());
    }

    @Override
    public List<Message> validate(Size value){
        List<Message> messages = new ArrayList<>();
        if(value.rows() > this.maxRows)
            messages.add(Message.translatable("papyrus.type.size.rows", "Rows must be between 1 and %s", this.maxRows));
        if(value.columns() > this.maxColumns)
            messages.add(Message.translatable("papyrus.type.size.columns", "Columns must be between 1 and %s", this.maxColumns));
        return messages;
    }

    @Override
    public Size correct(Size value){
        return new Size(Math.min(value.rows(), this.maxRows), Math.min(value.columns(), this.maxColumns));
    }

    @Override
    public String toText(Size value){
        return value.toString();
    }

    @Override
    public Size parseText(String text) throws InvalidValueException{
        Matcher matcher = TEXT.matcher(text);
        if(!matcher.matches())
            throw Elements.invalid("papyrus.type.size.invalid", "'%s' is not a size, use for example 3x9", text);
        return this.create(Elements.parseInt(matcher.group(1)), Elements.parseInt(matcher.group(2)));
    }

    @Override
    public String getHint(){
        if(this.maxRows == Integer.MAX_VALUE && this.maxColumns == Integer.MAX_VALUE)
            return "Format: <rows>x<columns>";
        return "Format: <rows>x<columns>, up to " + this.maxRows + " rows and " + this.maxColumns + " columns";
    }
}
