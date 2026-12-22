package com.supermartijn642.papyrus.core.remote;

import com.supermartijn642.papyrus.api.ValueLayer;
import com.supermartijn642.papyrus.core.config.FileLayer;
import com.supermartijn642.papyrus.core.config.ValueImpl;

/**
 * What an edit on the server changes: a value in its config file, or the open world's own value.
 */
public record RemoteTarget(ValueImpl<?,?> value, boolean world) {

    public FileLayer getFile(){
        return new FileLayer(this.value.getConfig().getFile(), this.world ? ValueLayer.WORLD_FILE : ValueLayer.CONFIG_FILE);
    }

    /**
     * What is stored now; for the world, null when it has no value of its own.
     */
    static <T> T getStored(ValueImpl<T,?> value, boolean world){
        return world ? value.getLayer(ValueLayer.WORLD_FILE) : value.fileTarget();
    }

    /**
     * Whether both are the same value, or both are missing.
     */
    static <T> boolean areEqual(ValueImpl<T,?> value, T first, T second){
        return first == null || second == null ? first == second : value.getType().areEqual(first, second);
    }
}
