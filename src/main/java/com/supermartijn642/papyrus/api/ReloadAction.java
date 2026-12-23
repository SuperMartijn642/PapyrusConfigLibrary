package com.supermartijn642.papyrus.api;

import java.util.Objects;

/**
 * Something that has to happen after a value changed, such as reloading resources. Each action runs once per batch of
 * changes, however many values ask for it. Actions with the same id are the same action.
 */
public final class ReloadAction {

    /**
     * Reloads resource packs on the client (models, textures, sounds).
     */
    public static final ReloadAction RESOURCES = new ReloadAction("papyrus:resources", null);
    /**
     * Re-renders the loaded chunks on the client.
     */
    public static final ReloadAction CHUNKS = new ReloadAction("papyrus:chunks", null);
    /**
     * Reloads data packs on the server (recipes, loot tables, tags), for values read by data conditions.
     */
    public static final ReloadAction DATAPACKS = new ReloadAction("papyrus:datapacks", null);

    private final String id;
    private final Runnable action;

    private ReloadAction(String id, Runnable action){
        this.id = id;
        this.action = action;
    }

    /**
     * An action of the mod's own. It runs on the main thread of the side where the value changed.
     *
     * @param id a unique id such as {@code mymod:rebuild_cache}
     */
    public static ReloadAction custom(String id, Runnable action){
        return new ReloadAction(Objects.requireNonNull(id), Objects.requireNonNull(action));
    }

    public String getId(){
        return this.id;
    }

    /**
     * The mod's code for a custom action, or null for the built-in ones.
     */
    public Runnable getAction(){
        return this.action;
    }

    public boolean isBuiltIn(){
        return this.action == null;
    }

    @Override
    public boolean equals(Object o){
        return this == o || (o instanceof ReloadAction action && this.id.equals(action.id));
    }

    @Override
    public int hashCode(){
        return this.id.hashCode();
    }

    @Override
    public String toString(){
        return this.id;
    }
}
