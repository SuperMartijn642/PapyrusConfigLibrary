package com.supermartijn642.papyrus.core.types;

import com.supermartijn642.papyrus.api.element.ConfigElement;
import com.supermartijn642.papyrus.api.type.InvalidValueException;
import com.supermartijn642.papyrus.api.type.PapyrusBuffer;
import com.supermartijn642.papyrus.api.type.ValueType;

/**
 * ARGB colours as Integers. Files use {@code "#RRGGBB"}, or {@code "#AARRGGBB"} for types with alpha. Values without
 * alpha come out opaque (alpha 255). Integers in files are read as ARGB for types with alpha, and for types without
 * alpha as RGB up to {@code 0xFFFFFF} and as ARGB above, with the alpha dropped.
 */
public final class ColourType implements ValueType<Integer> {

    public static final ColourType RGB = new ColourType(false);
    public static final ColourType ARGB = new ColourType(true);

    private final boolean alpha;

    private ColourType(boolean alpha){
        this.alpha = alpha;
    }

    @Override
    public String getId(){
        return "papyrus:colour";
    }

    public boolean hasAlpha(){
        return this.alpha;
    }

    private int normalize(int colour){
        return this.alpha ? colour : colour | 0xFF000000;
    }

    private InvalidValueException invalidColour(String text){
        return this.alpha
            ? Elements.invalid("papyrus.type.colour.invalid_alpha", "'%s' is not a colour, use #RRGGBB or #AARRGGBB", text)
            : Elements.invalid("papyrus.type.colour.invalid", "'%s' is not a colour, use #RRGGBB", text);
    }

    @Override
    public ConfigElement write(Integer value){
        return ConfigElement.of(this.toText(value));
    }

    @Override
    public Integer read(ConfigElement element) throws InvalidValueException{
        if(element.isString())
            return this.parseText(element.asString());
        if(element.isInteger()){
            long number = element.asLong();
            // With alpha an integer is ARGB as it is, so 0x00FF0000 stays transparent
            if(!this.alpha && number >= 0 && number <= 0xFFFFFFL)
                return 0xFF000000 | (int)number;
            if(number >= Integer.MIN_VALUE && number <= 0xFFFFFFFFL)
                return this.normalize((int)number);
            throw this.invalidColour(Long.toString(number));
        }
        throw Elements.expected(this.alpha ? "a colour such as \"#AARRGGBB\"" : "a colour such as \"#RRGGBB\"", element);
    }

    @Override
    public void encode(Integer value, PapyrusBuffer buffer){
        buffer.writeInt(value);
    }

    @Override
    public Integer decode(PapyrusBuffer buffer) throws InvalidValueException{
        return this.normalize(buffer.readInt());
    }

    @Override
    public Integer correct(Integer value){
        return this.normalize(value);
    }

    @Override
    public String toText(Integer value){
        return this.alpha ? String.format("#%08X", value) : String.format("#%06X", value & 0xFFFFFF);
    }

    @Override
    public Integer parseText(String text) throws InvalidValueException{
        String digits = text.trim();
        if(digits.startsWith("#"))
            digits = digits.substring(1);
        else if(digits.startsWith("0x") || digits.startsWith("0X"))
            digits = digits.substring(2);
        if(digits.length() != 6 && digits.length() != 8)
            throw this.invalidColour(text);
        if(digits.length() == 8 && !this.alpha)
            throw this.invalidColour(text);
        for(int i = 0; i < digits.length(); i++){
            if(Character.digit(digits.charAt(i), 16) < 0)
                throw this.invalidColour(text);
        }
        int colour = (int)Long.parseLong(digits, 16);
        return digits.length() == 6 ? 0xFF000000 | colour : colour;
    }

    @Override
    public String getHint(){
        return this.alpha ? "Format: #AARRGGBB or #RRGGBB" : "Format: #RRGGBB";
    }

    @Override
    public boolean areEqual(Integer a, Integer b){
        return this.alpha ? a.equals(b) : (a & 0xFFFFFF) == (b & 0xFFFFFF);
    }
}
