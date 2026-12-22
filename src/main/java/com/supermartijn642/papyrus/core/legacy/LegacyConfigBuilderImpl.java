package com.supermartijn642.papyrus.core.legacy;

import com.supermartijn642.papyrus.api.ApplyTiming;
import com.supermartijn642.papyrus.api.ConfigSide;
import com.supermartijn642.papyrus.core.builder.AbstractConfigBuilder;
import com.supermartijn642.papyrus.core.config.ConfigFile;
import com.supermartijn642.papyrus.core.config.ConfigImpl;
import com.supermartijn642.papyrus.core.config.ConfigManager;
import com.supermartijn642.papyrus.core.config.ValueImpl;
import com.supermartijn642.papyrus.core.format.ConfigFormat;
import com.supermartijn642.papyrus.core.format.JsonFormat;
import com.supermartijn642.papyrus.core.format.TomlFormat;

import java.util.*;

/**
 * Builds the configs of a 1.1.x builder: the same file as 1.1.x, with a Papyrus config per side that has values.
 */
public class LegacyConfigBuilderImpl extends AbstractConfigBuilder implements LegacyConfigBuilder {

    private final String name;
    private final boolean createSubDirectory;
    private final boolean json;
    private ConfigSide valueSide = ConfigSide.COMMON;
    private String fileComment;

    public LegacyConfigBuilderImpl(String modid, String name, boolean createSubDirectory, boolean json){
        super(modid, ConfigSide.COMMON);
        this.name = name == null || name.isEmpty() ? null : name;
        this.createSubDirectory = createSubDirectory;
        this.json = json;
    }

    @Override
    public LegacyConfigBuilder valueSide(ConfigSide side){
        this.checkNotBuilt();
        this.valueSide = Objects.requireNonNull(side);
        return this;
    }

    @Override
    public LegacyConfigBuilder fileComment(String comment){
        this.checkNotBuilt();
        this.fileComment = comment;
        return this;
    }

    @Override
    protected ConfigSide getValueSide(){
        return this.valueSide;
    }

    @Override
    protected ApplyTiming getDefaultTiming(){
        return ApplyTiming.REJOIN;
    }

    /**
     * The path 1.1.x used, relative to the config folder.
     */
    public String getRelativePath(){
        String cleanModid = this.modid.replaceAll("[\\\\/:*?\"<>|]", "");
        String name = this.name;
        if(name == null){
            boolean clientOnly = true, serverOnly = true;
            for(ValueImpl<?,?> value : this.values){
                ConfigSide side = value.resolveSide(ConfigSide.COMMON);
                clientOnly &= side == ConfigSide.CLIENT;
                serverOnly &= side == ConfigSide.SERVER;
            }
            name = clientOnly ? "client" : serverOnly ? "server" : "common";
        }
        return cleanModid + (this.createSubDirectory ? "/" : "-") + name + "." + (this.json ? "json" : "toml");
    }

    @Override
    public void build(){
        this.startBuild();
        if(this.values.isEmpty())
            return;
        String relativePath = this.getRelativePath();
        ConfigFormat format = this.json ? JsonFormat.INSTANCE : TomlFormat.INSTANCE;
        ConfigFile file = new ConfigFile(this.modid, relativePath, format);
        file.setComment(this.fileComment);

        Map<ConfigSide,List<ValueImpl<?,?>>> valuesBySide = new EnumMap<>(ConfigSide.class);
        for(ValueImpl<?,?> value : this.values)
            valuesBySide.computeIfAbsent(value.resolveSide(ConfigSide.COMMON), side -> new ArrayList<>()).add(value);
        String stem = relativePath.substring(0, relativePath.lastIndexOf('.'));
        for(Map.Entry<ConfigSide,List<ValueImpl<?,?>>> entry : valuesBySide.entrySet()){
            ConfigSide side = entry.getKey();
            ConfigImpl config = new ConfigImpl(stem + ":" + side.getName(), this.modid, this.name, side, file, this.root, entry.getValue(), this.conditions, side == ConfigSide.COMMON ? this.collectChecks() : List.of());
            config.setListeners(this.listeners);
            config.finishBuild();
            file.addConfig(config);
        }
        ConfigManager.register(file);
    }
}
