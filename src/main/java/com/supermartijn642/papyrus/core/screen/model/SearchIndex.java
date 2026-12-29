package com.supermartijn642.papyrus.core.screen.model;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.core.PapyrusCore;
import com.supermartijn642.papyrus.core.config.CategoryImpl;
import com.supermartijn642.papyrus.core.config.ValueImpl;
import com.supermartijn642.papyrus.core.screen.editor.ValueTexts;

import java.text.Normalizer;
import java.util.*;
import java.util.function.Function;
import java.util.regex.Pattern;

/**
 * Searches a session's values by translated name, key, path, description, section names and the edited value's text.
 * Case and accents don't matter; every word of the query must match somewhere.
 */
public final class SearchIndex {

    private static final Pattern MARKS = Pattern.compile("\\p{M}+");
    private static final Pattern SPACES = Pattern.compile("\\s+");
    private static final SearchResult.Field[] FIELDS = SearchResult.Field.values();
    // Per field, from NAME down to VALUE
    private static final int[] FIELD_SCORES = {500, 400, 300, 200, 100};
    private static final int PREFIX_BONUS = 50;
    private static final int WORD_PREFIX_BONUS = 25;
    private static final int EXACT_NAME_BONUS = 2000;
    private static final int NAME_PREFIX_BONUS = 1000;

    private final EditSession session;
    private final Function<Message,String> translator;
    private final Map<ValueEdit<?>,String[]> texts = new HashMap<>();

    /**
     * @param translator turns names and descriptions into text, normally {@code TextMetrics.translate}
     */
    public SearchIndex(EditSession session, Function<Message,String> translator){
        this.session = session;
        this.translator = translator;
    }

    /**
     * The matches in the tab, best first.
     *
     * @param advanced whether the Advanced toggle is on; when off, advanced matches come back with
     *                 {@code hiddenAdvanced} set
     */
    public List<SearchResult> search(String query, ConfigTab tab, boolean advanced){
        String[] words = words(query);
        if(words.length == 0)
            return List.of();
        String normalizedQuery = String.join(" ", words);
        List<SearchResult> results = new ArrayList<>();
        for(ValueEdit<?> edit : this.session.getEdits()){
            if(edit.getTab() != tab)
                continue;
            SearchResult result = this.match(edit, words, normalizedQuery, advanced);
            if(result != null)
                results.add(result);
        }
        results.sort(Comparator.comparingInt(SearchResult::score).reversed());
        return results;
    }

    /**
     * The number of shown matches per tab, for the tab badges while searching.
     */
    public Map<ConfigTab,Integer> countPerTab(String query, boolean advanced){
        Map<ConfigTab,Integer> counts = new EnumMap<>(ConfigTab.class);
        for(ConfigTab tab : this.session.getTabs()){
            int count = 0;
            for(SearchResult result : this.search(query, tab, advanced)){
                if(!result.hiddenAdvanced())
                    count++;
            }
            counts.put(tab, count);
        }
        return counts;
    }

    /**
     * Forgets cached text after edits change the values' text.
     */
    public void invalidate(){
        this.texts.clear();
    }

    private SearchResult match(ValueEdit<?> edit, String[] words, String normalizedQuery, boolean advanced){
        String[] texts = this.texts(edit);
        int score = 0;
        int bestField = -1;
        int bestFieldScore = -1;
        for(String word : words){
            int wordScore = -1;
            int wordField = -1;
            for(int field = 0; field < texts.length; field++){
                int fieldScore = scoreIn(texts[field], word, FIELD_SCORES[field]);
                if(fieldScore > wordScore){
                    wordScore = fieldScore;
                    wordField = field;
                }
            }
            if(wordScore < 0)
                return null;
            score += wordScore;
            if(wordScore > bestFieldScore){
                bestFieldScore = wordScore;
                bestField = wordField;
            }
        }
        String name = texts[SearchResult.Field.NAME.ordinal()];
        if(name.equals(normalizedQuery))
            score += EXACT_NAME_BONUS;
        else if(name.startsWith(normalizedQuery))
            score += NAME_PREFIX_BONUS;
        boolean hiddenAdvanced = !advanced && edit.getConfigValue().isAdvanced();
        return new SearchResult(edit, FIELDS[bestField], score, hiddenAdvanced);
    }

    /**
     * The score of the word in the text, or -1 when the text doesn't contain it.
     */
    private static int scoreIn(String text, String word, int fieldScore){
        int index = text.indexOf(word);
        if(index < 0)
            return -1;
        if(index == 0)
            return fieldScore + PREFIX_BONUS;
        // Starts a word somewhere else
        for(; index >= 0; index = text.indexOf(word, index + 1)){
            if(!Character.isLetterOrDigit(text.charAt(index - 1)))
                return fieldScore + WORD_PREFIX_BONUS;
        }
        return fieldScore;
    }

    /**
     * The normalized texts per field; the value's text is always fresh.
     */
    private String[] texts(ValueEdit<?> edit){
        String[] cached = this.texts.computeIfAbsent(edit, this::createTexts);
        String[] texts = cached.clone();
        texts[SearchResult.Field.VALUE.ordinal()] = normalize(valueText(edit));
        return texts;
    }

    private String[] createTexts(ValueEdit<?> edit){
        ValueImpl<?,?> value = edit.getConfigValue();
        String[] texts = new String[FIELDS.length];
        texts[SearchResult.Field.NAME.ordinal()] = normalize(this.translate(edit.getName()));
        texts[SearchResult.Field.KEY.ordinal()] = normalize(value.getKey() + " " + value.getPath());
        Message description = edit.getDescription();
        texts[SearchResult.Field.DESCRIPTION.ordinal()] = description == null ? "" : normalize(this.translate(description));
        StringBuilder sections = new StringBuilder();
        for(CategoryImpl category = value.getCategory(); category != null && !category.getPath().isEmpty(); category = category.getParent()){
            Message name = Message.translatable("config." + value.getModid() + "." + category.getPath(), PapyrusCore.displayName(category.getKey()));
            sections.append(sections.isEmpty() ? "" : " ").append(this.translate(name));
        }
        texts[SearchResult.Field.SECTION.ordinal()] = normalize(sections.toString());
        texts[SearchResult.Field.VALUE.ordinal()] = "";
        return texts;
    }

    private String translate(Message message){
        String text = this.translator == null ? null : this.translator.apply(message);
        return text == null ? message.getText() : text;
    }

    /**
     * The value as the file writes it, followed by the names the screen shows for it when those differ.
     */
    private <T> String valueText(ValueEdit<T> edit){
        if(edit.getInvalidText() != null)
            return edit.getInvalidText();
        if(edit.getEditability() == Editability.SERVER_ONLY)
            return "";
        try{
            String written = edit.getType().toText(edit.getValue());
            if(edit.getValue() instanceof Boolean)
                return written;
            String shown = this.translate(ValueTexts.shown(edit.getType(), edit.getValue()));
            return shown.equals(written) ? written : written + " " + shown;
        }catch(RuntimeException e){
            return "";
        }
    }

    private static String[] words(String query){
        if(query == null)
            return new String[0];
        String normalized = normalize(query).trim();
        return normalized.isEmpty() ? new String[0] : SPACES.split(normalized);
    }

    static String normalize(String text){
        return MARKS.matcher(Normalizer.normalize(text, Normalizer.Form.NFD)).replaceAll("").toLowerCase(Locale.ROOT);
    }
}
