package com.supermartijn642.papyrus.api.element;

/**
 * A node in the format-neutral tree that config files are read into and written from. TOML and JSON both map onto it:
 * tables, arrays and primitives (strings, booleans, whole numbers and decimals).
 */
public abstract sealed class ConfigElement permits ConfigTable, ConfigArray, ConfigPrimitive {

    public static ConfigPrimitive of(String value){
        return new ConfigPrimitive(value);
    }

    public static ConfigPrimitive of(boolean value){
        return new ConfigPrimitive(value);
    }

    public static ConfigPrimitive of(long value){
        return new ConfigPrimitive(value);
    }

    public static ConfigPrimitive of(double value){
        return new ConfigPrimitive(value);
    }

    public boolean isTable(){
        return false;
    }

    public boolean isArray(){
        return false;
    }

    public boolean isPrimitive(){
        return false;
    }

    public boolean isString(){
        return false;
    }

    public boolean isBoolean(){
        return false;
    }

    /**
     * Whether this is a whole number (a TOML integer, or a JSON number without fraction or exponent).
     */
    public boolean isInteger(){
        return false;
    }

    /**
     * Whether this is a number with a fraction or exponent.
     */
    public boolean isDecimal(){
        return false;
    }

    public boolean isNumber(){
        return this.isInteger() || this.isDecimal();
    }

    public ConfigTable asTable(){
        throw new IllegalStateException("Element is not a table: " + this);
    }

    public ConfigArray asArray(){
        throw new IllegalStateException("Element is not an array: " + this);
    }

    public String asString(){
        throw new IllegalStateException("Element is not a string: " + this);
    }

    public boolean asBoolean(){
        throw new IllegalStateException("Element is not a boolean: " + this);
    }

    /**
     * The value as a long. Decimals are not converted; check {@link #isInteger()} first.
     */
    public long asLong(){
        throw new IllegalStateException("Element is not a whole number: " + this);
    }

    /**
     * The value as a double, for whole numbers and decimals.
     */
    public double asDouble(){
        throw new IllegalStateException("Element is not a number: " + this);
    }

    /**
     * A deep copy of this element.
     */
    public abstract ConfigElement copy();

    /**
     * A short name for the kind of element, for messages: "table", "array", "string", "boolean", "whole number" or
     * "number".
     */
    public abstract String kind();
}
