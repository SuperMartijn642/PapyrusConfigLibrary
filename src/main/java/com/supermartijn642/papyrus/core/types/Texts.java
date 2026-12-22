package com.supermartijn642.papyrus.core.types;

import java.util.ArrayList;
import java.util.List;

/**
 * Helpers for the one-line text forms of lists and compound values: pieces separated by commas, with double quotes for
 * pieces that contain commas or unbalanced brackets.
 */
public final class Texts {

    private Texts(){
    }

    /**
     * Splits at the separator outside quotes and brackets. The pieces are trimmed and keep their quotes.
     */
    static List<String> split(String text, char separator){
        List<String> pieces = new ArrayList<>();
        scan(text, separator, pieces);
        return pieces;
    }

    /**
     * Whether quotes and brackets in the text are balanced.
     */
    static boolean isBalanced(String text){
        return scan(text, ',', null);
    }

    private static boolean scan(String text, char separator, List<String> pieces){
        boolean balanced = true;
        boolean quoted = false;
        int depth = 0;
        int start = 0;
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
                if(depth == 0)
                    balanced = false;
                else
                    depth--;
            }else if(c == separator && depth == 0){
                if(pieces != null)
                    pieces.add(text.substring(start, i).trim());
                start = i + 1;
            }
        }
        if(pieces != null)
            pieces.add(text.substring(start).trim());
        return balanced && !quoted && depth == 0;
    }

    static boolean needsQuotes(String text){
        if(text.isEmpty() || !text.equals(text.strip()) || text.charAt(0) == '"')
            return true;
        List<String> pieces = new ArrayList<>();
        boolean balanced = scan(text, ',', pieces);
        return !balanced || pieces.size() > 1;
    }

    public static String quoteIfNeeded(String text){
        if(!needsQuotes(text))
            return text;
        return '"' + text.replace("\\", "\\\\").replace("\"", "\\\"") + '"';
    }

    static String unquote(String text){
        if(text.length() < 2 || text.charAt(0) != '"' || text.charAt(text.length() - 1) != '"')
            return text;
        StringBuilder builder = new StringBuilder();
        for(int i = 1; i < text.length() - 1; i++){
            char c = text.charAt(i);
            if(c == '\\' && i + 1 < text.length() - 1)
                c = text.charAt(++i);
            builder.append(c);
        }
        return builder.toString();
    }

    /**
     * Removes one pair of surrounding brackets, when the text inside stays balanced.
     */
    static String stripBrackets(String text, char open, char close){
        String trimmed = text.trim();
        if(trimmed.length() >= 2 && trimmed.charAt(0) == open && trimmed.charAt(trimmed.length() - 1) == close){
            String inner = trimmed.substring(1, trimmed.length() - 1);
            if(isBalanced(inner))
                return inner;
        }
        return trimmed;
    }
}
