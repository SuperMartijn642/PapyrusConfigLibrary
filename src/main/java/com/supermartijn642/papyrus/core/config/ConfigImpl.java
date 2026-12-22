package com.supermartijn642.papyrus.core.config;

import com.supermartijn642.papyrus.api.ConfigSide;
import com.supermartijn642.papyrus.api.condition.Condition;

import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * One config: the values of one side of a mod (or of one 1.1.x builder) and the file they're stored in.
 */
public class ConfigImpl {

    private final String id;
    private final String modid;
    private final String name;
    private final ConfigSide side;
    private final ConfigFile file;
    private final CategoryImpl root;
    private final List<ValueImpl<?,?>> values;
    private final Map<String,ValueImpl<?,?>> valuesByPath = new HashMap<>();
    private final List<Condition> conditions;
    private final List<CrossCheck> checks;
    private boolean synced;
    private boolean hasSentToServer;
    private ConfigListeners listeners = new ConfigListeners();

    public ConfigImpl(String id, String modid, String name, ConfigSide side, ConfigFile file, CategoryImpl root, List<ValueImpl<?,?>> values, List<Condition> conditions, List<CrossCheck> checks){
        this.id = id;
        this.modid = modid;
        this.name = name;
        this.side = side;
        this.file = file;
        this.root = root;
        this.values = List.copyOf(values);
        this.conditions = List.copyOf(conditions);
        this.checks = List.copyOf(checks);
        for(ValueImpl<?,?> value : values)
            this.valuesByPath.put(value.getPath(), value);
    }

    /**
     * Finishes every value with this config and works out the config's flags. Called once by the builder.
     */
    public void finishBuild(){
        for(ValueImpl<?,?> value : this.values)
            value.finishBuild(this, value.resolveSide(this.side));
        boolean synced = false, hasSentToServer = false;
        for(ValueImpl<?,?> value : this.values){
            synced |= value.isSynced();
            hasSentToServer |= value.isSentToServer();
        }
        if(hasSentToServer && this.id.getBytes(StandardCharsets.UTF_8).length > ConfigManager.MAX_CONFIG_ID_BYTES)
            throw new IllegalArgumentException("Config id '" + this.id + "' of mod '" + this.modid + "' is longer than " + ConfigManager.MAX_CONFIG_ID_BYTES + " bytes, which is the most a config with values sent to the server can have!");
        this.synced = synced;
        this.hasSentToServer = hasSentToServer;
    }

    public String getId(){
        return this.id;
    }

    public String getModid(){
        return this.modid;
    }

    /**
     * The name given to the builder, or null.
     */
    public String getName(){
        return this.name;
    }

    public ConfigSide getSide(){
        return this.side;
    }

    public ConfigFile getFile(){
        return this.file;
    }

    public CategoryImpl getRoot(){
        return this.root;
    }

    public List<ValueImpl<?,?>> getValues(){
        return this.values;
    }

    public ValueImpl<?,?> getValue(String path){
        return this.valuesByPath.get(path);
    }

    public List<Condition> getConditions(){
        return this.conditions;
    }

    public List<CrossCheck> getChecks(){
        return this.checks;
    }

    /**
     * The config listeners, shared by the configs of one builder.
     */
    public ConfigListeners getListeners(){
        return this.listeners;
    }

    public void setListeners(ConfigListeners listeners){
        this.listeners = Objects.requireNonNull(listeners);
    }

    /**
     * Whether the config exists on this physical side: client configs only on the client.
     */
    public boolean isPresent(){
        return this.side != ConfigSide.CLIENT || ConfigManager.isPhysicalClient();
    }

    /**
     * Whether any value is sent from the server to its players.
     */
    public boolean isSynced(){
        return this.synced;
    }

    public boolean hasSentToServer(){
        return this.hasSentToServer;
    }

    @Override
    public String toString(){
        return this.id;
    }
}
