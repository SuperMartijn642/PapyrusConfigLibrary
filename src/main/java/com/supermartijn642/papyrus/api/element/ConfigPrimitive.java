package com.supermartijn642.papyrus.api.element;

import java.util.Objects;

/**
 * A string, boolean, whole number (long) or decimal (double).
 */
public final class ConfigPrimitive extends ConfigElement {

    private final Object value;

    ConfigPrimitive(String value){
        this.value = Objects.requireNonNull(value);
    }

    ConfigPrimitive(boolean value){
        this.value = value;
    }

    ConfigPrimitive(long value){
        this.value = value;
    }

    ConfigPrimitive(double value){
        this.value = value;
    }

    @Override
    public boolean isPrimitive(){
        return true;
    }

    @Override
    public boolean isString(){
        return this.value instanceof String;
    }

    @Override
    public boolean isBoolean(){
        return this.value instanceof Boolean;
    }

    @Override
    public boolean isInteger(){
        return this.value instanceof Long;
    }

    @Override
    public boolean isDecimal(){
        return this.value instanceof Double;
    }

    @Override
    public String asString(){
        if(this.value instanceof String s)
            return s;
        return super.asString();
    }

    @Override
    public boolean asBoolean(){
        if(this.value instanceof Boolean b)
            return b;
        return super.asBoolean();
    }

    @Override
    public long asLong(){
        if(this.value instanceof Long l)
            return l;
        return super.asLong();
    }

    @Override
    public double asDouble(){
        if(this.value instanceof Long l)
            return l;
        if(this.value instanceof Double d)
            return d;
        return super.asDouble();
    }

    /**
     * The raw value: a String, Boolean, Long or Double.
     */
    public Object value(){
        return this.value;
    }

    @Override
    public ConfigPrimitive copy(){
        return this;
    }

    @Override
    public String kind(){
        return this.isString() ? "string" : this.isBoolean() ? "boolean" : this.isInteger() ? "whole number" : "number";
    }

    @Override
    public boolean equals(Object o){
        return this == o || (o instanceof ConfigPrimitive primitive && this.value.equals(primitive.value));
    }

    @Override
    public int hashCode(){
        return this.value.hashCode();
    }

    @Override
    public String toString(){
        return this.value instanceof String ? '"' + (String)this.value + '"' : this.value.toString();
    }
}
