package com.supermartijn642.papyrus.core.screen.editor;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.type.InvalidValueException;
import com.supermartijn642.papyrus.api.value.Filter;
import com.supermartijn642.papyrus.core.types.FilterType;

import java.util.ArrayList;
import java.util.List;

/**
 * Reading and sorting the entries of a filter: ids, {@code #tags} and {@code @modids}, with a first {@code !} making a
 * blacklist.
 */
public final class FilterEntries {

    private FilterEntries(){
    }

    public enum Kind {
        ID, TAG, MODID
    }

    /**
     * The entries found in pasted or typed text.
     *
     * @param blacklist whether the text started with {@code !}
     * @param entries   the entries, without the {@code !}
     */
    public record Pasted(boolean blacklist, List<String> entries) {
    }

    public static Kind kindOf(String entry){
        String trimmed = entry.trim();
        if(trimmed.startsWith("#"))
            return Kind.TAG;
        if(trimmed.startsWith("@"))
            return Kind.MODID;
        return Kind.ID;
    }

    /**
     * Splits text into entries with the {@link PasteParser}. A first entry {@code !}, or {@code !} in front of the first
     * entry, marks a blacklist.
     */
    public static Pasted parsePaste(String text){
        List<String> pieces = new ArrayList<>(PasteParser.parse(text));
        boolean blacklist = false;
        if(!pieces.isEmpty() && pieces.get(0).startsWith("!")){
            blacklist = true;
            String rest = pieces.get(0).substring(1).trim();
            if(rest.isEmpty())
                pieces.remove(0);
            else
                pieces.set(0, rest);
        }
        return new Pasted(blacklist, pieces);
    }

    /**
     * The entry as a filter writes it, such as {@code minecraft:stone} for {@code stone}.
     *
     * @throws InvalidValueException when the entry isn't an id, tag or mod id
     */
    public static String normalize(FilterType<?> type, String entry) throws InvalidValueException{
        Filter<?> filter = type.parseText(entry.trim());
        List<String> entries = filter.getEntries();
        if(entries.isEmpty())
            throw new InvalidValueException(Message.translatable("papyrus.editor.filter.empty", "The entry is empty"));
        if(entries.size() != 1)
            throw new InvalidValueException(Message.translatable("papyrus.editor.filter.single", "'%s' is not a single entry", entry));
        return entries.get(0);
    }
}
