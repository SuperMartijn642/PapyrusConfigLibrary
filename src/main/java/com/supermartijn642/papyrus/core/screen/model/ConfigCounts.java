package com.supermartijn642.papyrus.core.screen.model;

import com.supermartijn642.papyrus.core.config.ConfigImpl;
import com.supermartijn642.papyrus.core.config.ConfigManager;
import com.supermartijn642.papyrus.core.config.ValueImpl;

import java.util.ArrayList;
import java.util.List;

/**
 * Counts over a mod's stored values without opening a session, for the pause-menu list and the mod list.
 */
public final class ConfigCounts {

    private ConfigCounts(){
    }

    /**
     * The mod's present, not hidden values that differ from their defaults.
     */
    public static int countNotDefault(String modid){
        int count = 0;
        for(ValueImpl<?,?> value : shownValues(modid)){
            if(isNotDefault(value))
                count++;
        }
        return count;
    }

    private static <T> boolean isNotDefault(ValueImpl<T,?> value){
        return !value.getType().areEqual(value.fileTarget(), value.getDefault());
    }

    /**
     * The mod's values that wait for a restart or rejoin.
     */
    public static int countPending(String modid){
        int count = 0;
        for(ValueImpl<?,?> value : shownValues(modid)){
            if(value.getPending().isPresent())
                count++;
        }
        return count;
    }

    /**
     * The mod's present, not hidden values.
     */
    public static int countShown(String modid){
        return shownValues(modid).size();
    }

    private static List<ValueImpl<?,?>> shownValues(String modid){
        List<ValueImpl<?,?>> values = new ArrayList<>();
        for(ConfigImpl config : ConfigManager.getConfigs()){
            if(!config.getModid().equals(modid) || !config.isPresent())
                continue;
            for(ValueImpl<?,?> value : config.getValues()){
                if(value.isPresent() && !value.isHidden())
                    values.add(value);
            }
        }
        return values;
    }
}
