package com.supermartijn642.papyrus.api.element;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;

/**
 * An ordered list of elements. Elements may be of mixed kinds; value types decide what they accept.
 */
public final class ConfigArray extends ConfigElement implements Iterable<ConfigElement> {

    private final List<ConfigElement> elements = new ArrayList<>();

    public ConfigArray(){
    }

    public ConfigArray(List<? extends ConfigElement> elements){
        elements.forEach(this::add);
    }

    public void add(ConfigElement element){
        this.elements.add(Objects.requireNonNull(element));
    }

    public ConfigElement get(int index){
        return this.elements.get(index);
    }

    public int size(){
        return this.elements.size();
    }

    public boolean isEmpty(){
        return this.elements.isEmpty();
    }

    public List<ConfigElement> elements(){
        return Collections.unmodifiableList(this.elements);
    }

    @Override
    public Iterator<ConfigElement> iterator(){
        return this.elements().iterator();
    }

    @Override
    public boolean isArray(){
        return true;
    }

    @Override
    public ConfigArray asArray(){
        return this;
    }

    @Override
    public ConfigArray copy(){
        ConfigArray copy = new ConfigArray();
        for(ConfigElement element : this.elements)
            copy.elements.add(element.copy());
        return copy;
    }

    @Override
    public String kind(){
        return "array";
    }

    @Override
    public boolean equals(Object o){
        return this == o || (o instanceof ConfigArray array && this.elements.equals(array.elements));
    }

    @Override
    public int hashCode(){
        return this.elements.hashCode();
    }

    @Override
    public String toString(){
        return this.elements.toString();
    }
}
