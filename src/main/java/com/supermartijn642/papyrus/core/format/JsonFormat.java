package com.supermartijn642.papyrus.core.format;

import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.google.gson.stream.JsonWriter;
import com.supermartijn642.papyrus.api.element.ConfigArray;
import com.supermartijn642.papyrus.api.element.ConfigElement;
import com.supermartijn642.papyrus.api.element.ConfigTable;

import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The 1.1.x JSON form: categories are objects, and every value is an object {@code {"comment": "...", "value": ...}} (1.1.x
 * also wrote a "hint"). A category's own comment is a string member named "comment". The header is dropped, JSON has no
 * comments.
 */
public final class JsonFormat implements ConfigFormat {

    public static final JsonFormat INSTANCE = new JsonFormat();

    private static final int MAX_DEPTH = 128;
    private static final Pattern LOCATION = Pattern.compile("line (\\d+) column (\\d+)");

    private JsonFormat(){
    }

    @Override
    public String getExtension(){
        return "json";
    }

    @Override
    public ConfigTable read(String text) throws ConfigParseException{
        if(!text.isEmpty() && text.charAt(0) == 0xFEFF)
            text = text.substring(1);
        if(text.isBlank())
            return ConfigTable.section();

        JsonReader reader = new JsonReader(new StringReader(text));
        reader.setLenient(true);
        try{
            if(reader.peek() != JsonToken.BEGIN_OBJECT)
                throw error(reader, "The file must hold a JSON object");
            ConfigTable object = readObject(reader, 0);
            if(reader.peek() != JsonToken.END_DOCUMENT)
                throw error(reader, "Unexpected content after the JSON object");
            return toSection(object, false);
        }catch(IOException | IllegalStateException | NumberFormatException e){
            throw error(reader, e.getMessage() == null ? "Invalid JSON" : cleanMessage(e.getMessage()));
        }
    }

    private static String cleanMessage(String message){
        int index = message.indexOf(" at line ");
        if(index >= 0)
            message = message.substring(0, index);
        int see = message.indexOf("\nSee ");
        if(see >= 0)
            message = message.substring(0, see);
        return message;
    }

    private static ConfigParseException error(JsonReader reader, String message){
        int line = 1, column = 1;
        Matcher matcher = LOCATION.matcher(reader.toString());
        if(matcher.find()){
            line = Integer.parseInt(matcher.group(1));
            column = Integer.parseInt(matcher.group(2));
        }
        return new ConfigParseException(message, line, column);
    }

    private static ConfigTable readObject(JsonReader reader, int depth) throws IOException, ConfigParseException{
        if(depth > MAX_DEPTH)
            throw error(reader, "Objects and arrays are nested too deeply");
        ConfigTable table = ConfigTable.inline();
        reader.beginObject();
        while(reader.hasNext()){
            String key = reader.nextName();
            ConfigElement value = readValue(reader, depth + 1);
            if(value != null)
                table.put(key, value);
        }
        reader.endObject();
        return table;
    }

    private static ConfigElement readValue(JsonReader reader, int depth) throws IOException, ConfigParseException{
        JsonToken token = reader.peek();
        if(token == JsonToken.BEGIN_OBJECT)
            return readObject(reader, depth);
        if(token == JsonToken.BEGIN_ARRAY){
            if(depth > MAX_DEPTH)
                throw error(reader, "Objects and arrays are nested too deeply");
            ConfigArray array = new ConfigArray();
            reader.beginArray();
            while(reader.hasNext()){
                ConfigElement element = readValue(reader, depth + 1);
                if(element != null)
                    array.add(element);
            }
            reader.endArray();
            return array;
        }
        if(token == JsonToken.STRING)
            return ConfigElement.of(reader.nextString());
        if(token == JsonToken.NUMBER)
            return readNumber(reader.nextString());
        if(token == JsonToken.BOOLEAN)
            return ConfigElement.of(reader.nextBoolean());
        if(token == JsonToken.NULL){
            reader.nextNull();
            return null;
        }
        throw error(reader, "Unexpected JSON token");
    }

    private static ConfigElement readNumber(String text){
        if(text.indexOf('.') < 0 && text.indexOf('e') < 0 && text.indexOf('E') < 0){
            try{
                return ConfigElement.of(Long.parseLong(text));
            }catch(NumberFormatException ignore){
            }
        }
        return ConfigElement.of(Double.parseDouble(text));
    }

    private static boolean isLeaf(ConfigTable table){
        ConfigElement value = table.get("value");
        if(value == null)
            return false;
        for(Map.Entry<String,ConfigElement> entry : table.entries()){
            String key = entry.getKey();
            if(key.equals("value"))
                continue;
            if(!(key.equals("comment") || key.equals("hint")) || !entry.getValue().isString())
                return false;
        }
        return !(value.isTable() && isLeaf(value.asTable()));
    }

    private static String leafComment(ConfigTable leaf){
        ConfigElement comment = leaf.get("comment");
        ConfigElement hint = leaf.get("hint");
        if(comment != null && hint != null)
            return comment.asString() + "\n" + hint.asString();
        if(comment != null)
            return comment.asString();
        return hint == null ? null : hint.asString();
    }

    private static ConfigTable toSection(ConfigTable object, boolean category){
        ConfigTable section = ConfigTable.section();
        for(Map.Entry<String,ConfigElement> entry : object.entries()){
            String key = entry.getKey();
            ConfigElement element = entry.getValue();
            if(element.isTable() && isLeaf(element.asTable())){
                ConfigTable leaf = element.asTable();
                section.put(key, leaf.get("value"));
                String comment = leafComment(leaf);
                if(comment != null)
                    section.setComment(key, comment);
            }else if(element.isTable()){
                section.put(key, toSection(element.asTable(), true));
                ConfigElement comment = element.asTable().get("comment");
                if(comment != null && comment.isString())
                    section.setComment(key, comment.asString());
            }else if(!(category && key.equals("comment") && element.isString()))
                section.put(key, element);
        }
        return section;
    }

    @Override
    public String write(ConfigTable table, String header){
        StringWriter string = new StringWriter();
        JsonWriter writer = new JsonWriter(string);
        writer.setIndent("  ");
        writer.setLenient(true);
        try{
            writeSection(writer, table, null);
            writer.flush();
        }catch(IOException e){
            throw new IllegalStateException("Failed to write JSON to memory!", e);
        }
        return string.toString() + "\n";
    }

    private static void writeSection(JsonWriter writer, ConfigTable section, String comment) throws IOException{
        writer.beginObject();
        if(comment != null)
            writer.name("comment").value(comment);
        for(Map.Entry<String,ConfigElement> entry : section.entries()){
            String key = entry.getKey();
            ConfigElement element = entry.getValue();
            writer.name(key);
            if(element.isTable() && element.asTable().isSection())
                writeSection(writer, element.asTable(), section.getComment(key));
            else{
                writer.beginObject();
                String valueComment = section.getComment(key);
                if(valueComment != null)
                    writer.name("comment").value(valueComment);
                writer.name("value");
                writePlain(writer, element);
                writer.endObject();
            }
        }
        writer.endObject();
    }

    private static void writePlain(JsonWriter writer, ConfigElement element) throws IOException{
        if(element.isTable()){
            writer.beginObject();
            for(Map.Entry<String,ConfigElement> entry : element.asTable().entries()){
                writer.name(entry.getKey());
                writePlain(writer, entry.getValue());
            }
            writer.endObject();
        }else if(element.isArray()){
            writer.beginArray();
            for(ConfigElement child : element.asArray())
                writePlain(writer, child);
            writer.endArray();
        }else{
            if(element.isString())
                writer.value(element.asString());
            else if(element.isBoolean())
                writer.value(element.asBoolean());
            else if(element.isInteger())
                writer.value(element.asLong());
            else
                writer.value(element.asDouble());
        }
    }
}
