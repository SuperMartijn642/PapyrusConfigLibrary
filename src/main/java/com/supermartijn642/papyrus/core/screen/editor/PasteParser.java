package com.supermartijn642.papyrus.core.screen.editor;

import java.util.ArrayList;
import java.util.List;

/**
 * Splits pasted text into entries for the list and filter editors. Entries are separated by commas and line breaks.
 * Commas inside double quotes, brackets and braces don't separate: {@code "a, b"} is one entry (the quotes are removed)
 * and so is {@code {x = 1, y = 2}}. Text in square brackets as a whole is read as a list: {@code [a, b]} is two entries.
 * Blank entries are dropped.
 */
public final class PasteParser {

    private PasteParser(){
    }

    public static List<String> parse(String text){
        String body = stripList(text.trim());
        List<String> items = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean itemQuote = false;
        boolean rawQuote = false;
        boolean quotedItem = false;
        int depth = 0;
        for(int i = 0; i < body.length(); i++){
            char c = body.charAt(i);
            if(itemQuote){
                if(c == '\\' && i + 1 < body.length())
                    current.append(body.charAt(++i));
                else if(c == '"')
                    itemQuote = false;
                else
                    current.append(c);
            }else if(rawQuote){
                current.append(c);
                if(c == '\\' && i + 1 < body.length())
                    current.append(body.charAt(++i));
                else if(c == '"')
                    rawQuote = false;
            }else if(c == '"'){
                if(depth == 0 && current.isEmpty() && !quotedItem){
                    itemQuote = true;
                    quotedItem = true;
                }else{
                    rawQuote = true;
                    current.append(c);
                }
            }else if(c == '[' || c == '{'){
                depth++;
                current.append(c);
            }else if(c == ']' || c == '}'){
                if(depth > 0)
                    depth--;
                current.append(c);
            }else if(depth == 0 && (c == ',' || c == '\n' || c == '\r')){
                flush(items, current, quotedItem);
                quotedItem = false;
            }else if(c == '\n' || c == '\r'){
                // A line break inside brackets is just a space
                if(!current.isEmpty() && current.charAt(current.length() - 1) != ' ')
                    current.append(' ');
            }else if(current.isEmpty() && Character.isWhitespace(c) && !quotedItem){
                // Leading spaces are not part of an entry
            }else if(quotedItem && depth == 0 && Character.isWhitespace(c)){
                // Spaces after a closing quote are not part of the entry
            }else
                current.append(c);
        }
        flush(items, current, quotedItem);
        return items;
    }

    /**
     * Whether pasting the text should add several entries at once rather than being typed into one.
     */
    public static boolean isMultiple(String text){
        return parse(text).size() > 1;
    }

    /**
     * Whether the text has no open quote or bracket, so a comma typed after it ends an entry.
     */
    public static boolean isComplete(String text){
        boolean quoted = false;
        int depth = 0;
        for(int i = 0; i < text.length(); i++){
            char c = text.charAt(i);
            if(quoted){
                if(c == '\\')
                    i++;
                else if(c == '"')
                    quoted = false;
            }else if(c == '"')
                quoted = true;
            else if(c == '[' || c == '{')
                depth++;
            else if(c == ']' || c == '}')
                depth = Math.max(0, depth - 1);
        }
        return !quoted && depth == 0;
    }

    private static void flush(List<String> items, StringBuilder current, boolean quotedItem){
        String item = quotedItem ? current.toString() : current.toString().trim();
        if(!item.isBlank())
            items.add(item);
        current.setLength(0);
    }

    /**
     * Removes one pair of square brackets that surrounds the whole text.
     */
    private static String stripList(String text){
        if(text.length() < 2 || text.charAt(0) != '[' || text.charAt(text.length() - 1) != ']')
            return text;
        int depth = 0;
        boolean quoted = false;
        for(int i = 0; i < text.length(); i++){
            char c = text.charAt(i);
            if(quoted){
                if(c == '\\')
                    i++;
                else if(c == '"')
                    quoted = false;
            }else if(c == '"')
                quoted = true;
            else if(c == '[' || c == '{')
                depth++;
            else if(c == ']' || c == '}'){
                depth--;
                // The first bracket closes before the end, so the brackets are not around the whole text
                if(depth == 0 && i < text.length() - 1)
                    return text;
            }
        }
        return depth == 0 && !quoted ? text.substring(1, text.length() - 1) : text;
    }
}
