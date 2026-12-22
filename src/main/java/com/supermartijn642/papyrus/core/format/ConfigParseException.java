package com.supermartijn642.papyrus.core.format;

public class ConfigParseException extends Exception {

    private final int line;
    private final int column;

    public ConfigParseException(String message, int line, int column){
        super(message + " (line " + line + ", column " + column + ")");
        this.line = line;
        this.column = column;
    }

    public int getLine(){
        return this.line;
    }

    public int getColumn(){
        return this.column;
    }
}
