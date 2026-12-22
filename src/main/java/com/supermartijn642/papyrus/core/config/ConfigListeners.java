package com.supermartijn642.papyrus.core.config;

import com.supermartijn642.papyrus.api.ConfigChangeListener;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * The config listeners of one builder. A 1.1.x builder makes a config per side; they share one instance, so a change
 * to values on several sides reaches each listener once.
 */
public class ConfigListeners {

    private final List<ConfigChangeListener> listeners = new CopyOnWriteArrayList<>();

    public void add(ConfigChangeListener listener){
        this.listeners.add(listener);
    }

    public List<ConfigChangeListener> get(){
        return this.listeners;
    }

    public boolean isEmpty(){
        return this.listeners.isEmpty();
    }
}
