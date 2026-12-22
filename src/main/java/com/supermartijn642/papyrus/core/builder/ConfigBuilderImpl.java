package com.supermartijn642.papyrus.core.builder;

import com.supermartijn642.papyrus.api.ApplyTiming;
import com.supermartijn642.papyrus.api.ConfigSide;
import com.supermartijn642.papyrus.core.PapyrusCore;
import com.supermartijn642.papyrus.core.PapyrusPlatform;
import com.supermartijn642.papyrus.core.config.ConfigFile;
import com.supermartijn642.papyrus.core.config.ConfigImpl;
import com.supermartijn642.papyrus.core.config.ConfigManager;
import com.supermartijn642.papyrus.core.config.ValueImpl;
import com.supermartijn642.papyrus.core.format.TomlFormat;

/**
 * Builds a config made with {@link com.supermartijn642.papyrus.api.Papyrus#builder}: the file
 * {@code <modid>-<side>.toml} or {@code <modid>-<name>-<side>.toml}.
 */
public class ConfigBuilderImpl extends AbstractConfigBuilder {

    private static final String INVALID_NAME_CHARACTERS = "[\\\\/:*?\"<>|.\\s]";

    private final String name;

    public ConfigBuilderImpl(String modid, String name, ConfigSide side){
        super(modid, side);
        if(modid.matches(".*" + INVALID_NAME_CHARACTERS + ".*"))
            throw new IllegalArgumentException("Mod id '" + modid + "' must not contain spaces, dots or characters that can't be in file names!");
        if(name != null && (name.isEmpty() || name.matches(".*" + INVALID_NAME_CHARACTERS + ".*")))
            throw new IllegalArgumentException("Config name '" + name + "' of mod '" + modid + "' must not be empty or contain spaces, dots or characters that can't be in file names!");
        this.name = name;
        String fileName = getFileStem(modid, name, side) + ".toml";
        if(ConfigManager.isTaken(getFileStem(modid, name, side), fileName))
            throw new IllegalStateException("Mod '" + modid + "' already has a config '" + fileName + "'!");
    }

    /**
     * The config's id and file name without extension.
     */
    public static String getFileStem(String modid, String name, ConfigSide side){
        return name == null ? modid + "-" + side.getName() : modid + "-" + name + "-" + side.getName();
    }

    @Override
    protected ConfigSide getValueSide(){
        return null;
    }

    @Override
    protected ApplyTiming getDefaultTiming(){
        return ApplyTiming.REJOIN;
    }

    @Override
    public void build(){
        this.startBuild();
        String id = getFileStem(this.modid, this.name, this.side);
        ConfigFile file = new ConfigFile(this.modid, id + ".toml", TomlFormat.INSTANCE);
        ConfigImpl config = new ConfigImpl(id, this.modid, this.name, this.side, file, this.root, this.values, this.conditions, this.collectChecks());
        config.setListeners(this.listeners);
        config.finishBuild();

        // D37: configs must be built while mods initialize
        if(ConfigManager.isRegistrationClosed()){
            String caller = findCaller();
            String message = "Config '" + file.getRelativePath() + "' of mod '" + this.modid + "' was built by '" + caller + "' after mods finished loading! Configs must be built while mods initialize.";
            PapyrusPlatform platform = PapyrusCore.getPlatform();
            if(platform != null && platform.isDevelopmentEnvironment())
                throw new IllegalStateException(message);
            PapyrusCore.LOGGER.error(message + " The config keeps its defaults and isn't registered!");
            for(ValueImpl<?,?> value : this.values)
                value.markInitialized();
            return;
        }

        file.addConfig(config);
        ConfigManager.register(file);
    }

    /**
     * The first class on the stack outside Papyrus.
     */
    private static String findCaller(){
        for(StackTraceElement element : new Throwable().getStackTrace()){
            String className = element.getClassName();
            if(!className.startsWith("com.supermartijn642.papyrus.") && !className.startsWith("java.") && !className.startsWith("jdk."))
                return className;
        }
        return "unknown";
    }
}
