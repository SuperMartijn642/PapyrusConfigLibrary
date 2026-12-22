package com.supermartijn642.papyrus.core.format;

import com.supermartijn642.papyrus.api.element.ConfigTable;

public final class TomlFormat implements ConfigFormat {

    public static final TomlFormat INSTANCE = new TomlFormat();

    private TomlFormat(){
    }

    @Override
    public String getExtension(){
        return "toml";
    }

    @Override
    public ConfigTable read(String text) throws ConfigParseException{
        TomlParser parser = new TomlParser(text, false);
        try{
            return parser.parse();
        }catch(ConfigParseException e){
            if(!parser.hadEscapeProblem())
                throw e;
            // 1.1.x wrote strings without escaping them, so a backslash in a value can be a stray one
            try{
                return new TomlParser(text, true).parse();
            }catch(ConfigParseException ignore){
                throw e;
            }
        }
    }

    @Override
    public String write(ConfigTable table, String header){
        return TomlWriter.write(table, header);
    }
}
