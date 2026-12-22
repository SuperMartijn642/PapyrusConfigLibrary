package com.supermartijn642.papyrus.core.format;

import com.supermartijn642.papyrus.api.element.ConfigArray;
import com.supermartijn642.papyrus.api.element.ConfigElement;
import com.supermartijn642.papyrus.api.element.ConfigPrimitive;
import com.supermartijn642.papyrus.api.element.ConfigTable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

final class TomlWriter {

    private static final int MAX_INLINE_ARRAY_LENGTH = 80;

    private final StringBuilder out = new StringBuilder();

    static String write(ConfigTable root, String header){
        TomlWriter writer = new TomlWriter();
        if(header != null && !header.isEmpty()){
            writer.writeComment(header, 0);
            writer.out.append('\n');
        }
        writer.writeSectionContents(root, new ArrayList<>(), 0);
        int length = writer.out.length();
        while(length > 0 && writer.out.charAt(length - 1) == '\n')
            length--;
        writer.out.setLength(length);
        if(length > 0)
            writer.out.append('\n');
        return writer.out.toString();
    }

    private static boolean isSection(ConfigElement element){
        return element.isTable() && element.asTable().isSection();
    }

    private void indent(int depth){
        this.out.append("    ".repeat(depth));
    }

    private void writeComment(String comment, int depth){
        // A lone \r or other control characters would make the file unparseable
        String normalized = comment.replace("\r\n", "\n").replace('\r', '\n');
        StringBuilder cleaned = new StringBuilder(normalized.length());
        for(int i = 0; i < normalized.length(); i++){
            char c = normalized.charAt(i);
            cleaned.append(c != '\n' && c != '\t' && (c < 0x20 || c == 0x7F) ? ' ' : c);
        }
        for(String line : cleaned.toString().split("\n", -1)){
            this.indent(depth);
            if(line.isEmpty())
                this.out.append("#\n");
            else
                this.out.append("# ").append(line).append('\n');
        }
    }

    private void writeSectionContents(ConfigTable table, List<String> path, int depth){
        for(Map.Entry<String,ConfigElement> entry : table.entries()){
            if(isSection(entry.getValue()))
                continue;
            String comment = table.getComment(entry.getKey());
            if(comment != null)
                this.writeComment(comment, depth);
            this.indent(depth);
            this.out.append(formatKey(entry.getKey())).append(" = ").append(this.formatValue(entry.getValue(), depth)).append("\n\n");
        }
        for(Map.Entry<String,ConfigElement> entry : table.entries()){
            if(!isSection(entry.getValue()))
                continue;
            String comment = table.getComment(entry.getKey());
            if(comment != null)
                this.writeComment(comment, depth);
            List<String> childPath = new ArrayList<>(path);
            childPath.add(entry.getKey());
            this.indent(depth);
            this.out.append('[');
            for(int i = 0; i < childPath.size(); i++){
                if(i > 0)
                    this.out.append('.');
                this.out.append(formatKey(childPath.get(i)));
            }
            this.out.append("]\n");
            ConfigTable child = entry.getValue().asTable();
            this.writeSectionContents(child, childPath, depth + 1);
            if(child.isEmpty())
                this.out.append('\n');
        }
    }

    private String formatValue(ConfigElement element, int depth){
        if(!element.isArray())
            return formatInline(element);
        ConfigArray array = element.asArray();
        String inline = formatInline(array);
        if(array.isEmpty() || (inline.length() <= MAX_INLINE_ARRAY_LENGTH && !holdsTable(array)))
            return inline;
        StringBuilder builder = new StringBuilder("[\n");
        for(int i = 0; i < array.size(); i++){
            builder.append("    ".repeat(depth + 1)).append(this.formatValue(array.get(i), depth + 1));
            if(i < array.size() - 1)
                builder.append(',');
            builder.append('\n');
        }
        return builder.append("    ".repeat(depth)).append(']').toString();
    }

    private static boolean holdsTable(ConfigArray array){
        for(ConfigElement element : array)
            if(element.isTable() || (element.isArray() && holdsTable(element.asArray())))
                return true;
        return false;
    }

    private static String formatInline(ConfigElement element){
        if(element.isPrimitive())
            return formatPrimitive((ConfigPrimitive)element);
        if(element.isArray()){
            StringBuilder builder = new StringBuilder("[");
            ConfigArray array = element.asArray();
            for(int i = 0; i < array.size(); i++){
                if(i > 0)
                    builder.append(", ");
                builder.append(formatInline(array.get(i)));
            }
            return builder.append(']').toString();
        }
        ConfigTable table = element.asTable();
        if(table.isEmpty())
            return "{}";
        StringBuilder builder = new StringBuilder("{ ");
        boolean first = true;
        for(Map.Entry<String,ConfigElement> entry : table.entries()){
            if(!first)
                builder.append(", ");
            first = false;
            builder.append(formatKey(entry.getKey())).append(" = ").append(formatInline(entry.getValue()));
        }
        return builder.append(" }").toString();
    }

    private static String formatPrimitive(ConfigPrimitive primitive){
        if(primitive.isString())
            return formatString(primitive.asString());
        if(primitive.isBoolean())
            return Boolean.toString(primitive.asBoolean());
        if(primitive.isInteger())
            return Long.toString(primitive.asLong());
        double value = primitive.asDouble();
        if(Double.isNaN(value))
            return "nan";
        if(Double.isInfinite(value))
            return value > 0 ? "inf" : "-inf";
        return Double.toString(value);
    }

    static String formatKey(String key){
        if(!key.isEmpty()){
            boolean bare = true;
            for(int i = 0; i < key.length(); i++){
                char c = key.charAt(i);
                if(!((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') || c == '_' || c == '-')){
                    bare = false;
                    break;
                }
            }
            if(bare)
                return key;
        }
        return formatString(key);
    }

    static String formatString(String string){
        StringBuilder builder = new StringBuilder("\"");
        for(int i = 0; i < string.length();){
            int codePoint = string.codePointAt(i);
            i += Character.charCount(codePoint);
            switch(codePoint){
                case '"' -> builder.append("\\\"");
                case '\\' -> builder.append("\\\\");
                case '\b' -> builder.append("\\b");
                case '\t' -> builder.append("\\t");
                case '\n' -> builder.append("\\n");
                case '\f' -> builder.append("\\f");
                case '\r' -> builder.append("\\r");
                default -> {
                    if(codePoint < 0x20 || codePoint == 0x7F){
                        String hex = Integer.toHexString(codePoint).toUpperCase();
                        builder.append("\\u").append("0000".substring(hex.length())).append(hex);
                    }else if(codePoint >= 0xD800 && codePoint <= 0xDFFF)
                        builder.append("\\uFFFD");
                    else
                        builder.appendCodePoint(codePoint);
                }
            }
        }
        return builder.append('"').toString();
    }
}
