package com.supermartijn642.papyrus.api.element;

import java.util.*;

/**
 * An ordered table of named elements. A table is either a section (written as a {@code [header]} in TOML, used for
 * categories) or an inline table (written as {@code {a = 1, b = 2}}, used for values such as ranges). Keys can carry a
 * comment, which the TOML writer puts above the entry.
 */
public final class ConfigTable extends ConfigElement {

    private final LinkedHashMap<String,ConfigElement> entries = new LinkedHashMap<>();
    private final Map<String,String> comments = new HashMap<>();
    private boolean section;

    /**
     * An inline table.
     */
    public ConfigTable(){
        this(false);
    }

    public ConfigTable(boolean section){
        this.section = section;
    }

    public static ConfigTable section(){
        return new ConfigTable(true);
    }

    public static ConfigTable inline(){
        return new ConfigTable(false);
    }

    public boolean isSection(){
        return this.section;
    }

    public void setSection(boolean section){
        this.section = section;
    }

    public ConfigElement get(String key){
        return this.entries.get(key);
    }

    /**
     * Follows the keys through nested tables. Returns null when any part is missing or not a table.
     */
    public ConfigElement get(String[] path){
        ConfigTable table = this;
        for(int i = 0; i < path.length - 1; i++){
            ConfigElement element = table.entries.get(path[i]);
            if(element == null || !element.isTable())
                return null;
            table = element.asTable();
        }
        return path.length == 0 ? this : table.entries.get(path[path.length - 1]);
    }

    public void put(String key, ConfigElement element){
        this.entries.put(Objects.requireNonNull(key), Objects.requireNonNull(element));
    }

    /**
     * Puts the element at the path, creating section tables for missing parents.
     */
    public void put(String[] path, ConfigElement element){
        this.getOrCreateSection(Arrays.copyOf(path, path.length - 1)).put(path[path.length - 1], element);
    }

    /**
     * The section table at the path, created (as sections) where missing. Replaces non-table elements on the way.
     */
    public ConfigTable getOrCreateSection(String[] path){
        ConfigTable table = this;
        for(String key : path){
            ConfigElement element = table.entries.get(key);
            if(element == null || !element.isTable()){
                ConfigTable newTable = ConfigTable.section();
                table.entries.put(key, newTable);
                table = newTable;
            }else
                table = element.asTable();
        }
        return table;
    }

    public ConfigElement remove(String key){
        this.comments.remove(key);
        return this.entries.remove(key);
    }

    public boolean contains(String key){
        return this.entries.containsKey(key);
    }

    public Set<String> keys(){
        return Collections.unmodifiableSet(this.entries.keySet());
    }

    public Set<Map.Entry<String,ConfigElement>> entries(){
        return Collections.unmodifiableSet(this.entries.entrySet());
    }

    public int size(){
        return this.entries.size();
    }

    public boolean isEmpty(){
        return this.entries.isEmpty();
    }

    /**
     * Sets the comment for a key. Lines are separated by '\n'. Null removes it.
     */
    public void setComment(String key, String comment){
        if(comment == null)
            this.comments.remove(key);
        else
            this.comments.put(key, comment);
    }

    public String getComment(String key){
        return this.comments.get(key);
    }

    @Override
    public boolean isTable(){
        return true;
    }

    @Override
    public ConfigTable asTable(){
        return this;
    }

    @Override
    public ConfigTable copy(){
        ConfigTable copy = new ConfigTable(this.section);
        for(Map.Entry<String,ConfigElement> entry : this.entries.entrySet())
            copy.entries.put(entry.getKey(), entry.getValue().copy());
        copy.comments.putAll(this.comments);
        return copy;
    }

    @Override
    public String kind(){
        return "table";
    }

    @Override
    public boolean equals(Object o){
        return this == o || (o instanceof ConfigTable table && this.entries.equals(table.entries));
    }

    @Override
    public int hashCode(){
        return this.entries.hashCode();
    }

    @Override
    public String toString(){
        return this.entries.toString();
    }
}
