package com.supermartijn642.papyrus.core;

import com.supermartijn642.papyrus.api.ConfigSide;
import com.supermartijn642.papyrus.api.ConfigValue;
import com.supermartijn642.papyrus.api.Papyrus;
import com.supermartijn642.papyrus.api.builder.ConfigBuilder;
import com.supermartijn642.papyrus.api.type.PapyrusBuffer;
import com.supermartijn642.papyrus.core.builder.ConfigBuilderImpl;
import com.supermartijn642.papyrus.core.config.ConfigManager;
import com.supermartijn642.papyrus.core.config.ValueImpl;
import com.supermartijn642.papyrus.core.remote.RemoteActor;
import com.supermartijn642.papyrus.core.remote.RemoteClient;
import com.supermartijn642.papyrus.core.remote.RemoteEditing;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.ServiceLoader;
import java.util.UUID;

/**
 * The loader-independent core. The loader module calls the lifecycle and network methods; the API calls the rest.
 */
public final class PapyrusCore {

    public static final Logger LOGGER = LoggerFactory.getLogger("papyrus");

    private static volatile PapyrusPlatform platform;
    private static volatile boolean platformSet;

    private PapyrusCore(){
    }

    /**
     * Called from the loader's mod constructor: makes sure the platform exists and builds Papyrus's own config.
     */
    public static void init(){
        getPlatform();
        Papyrus.register(PapyrusConfig.class);
        // Not asked through a method of ShowcaseConfig, as loading that class already builds the config
        if(Boolean.getBoolean(ShowcaseConfig.PROPERTY))
            Papyrus.register(ShowcaseConfig.class);
    }

    /**
     * The loader's platform. It is found through {@link ServiceLoader} on first use, which can be before the loader's
     * mod constructor ran (mods are constructed in parallel and a config can be built from any of them), and that
     * first use starts the file watcher. Null only after {@code setPlatform(null)} (in unit tests).
     *
     * @throws IllegalStateException when the loader provides no platform
     */
    public static PapyrusPlatform getPlatform(){
        if(!platformSet)
            loadPlatform();
        return platform;
    }

    private static synchronized void loadPlatform(){
        if(platformSet)
            return;
        PapyrusPlatform found = ServiceLoader.load(PapyrusPlatform.class, PapyrusCore.class.getClassLoader()).findFirst()
            .orElseThrow(() -> new IllegalStateException("No platform found for Papyrus, the loader module is missing!"));
        platform = found;
        // The watcher only takes its own lock, so this can't deadlock with the config manager's
        ConfigManager.init(true);
        platformSet = true;
    }

    /**
     * Sets the platform, for tests. Doesn't build Papyrus's own config or start the file watcher. A null platform stays
     * null: it isn't loaded again.
     */
    public static synchronized void setPlatform(PapyrusPlatform platform){
        PapyrusCore.platform = platform;
        platformSet = true;
    }

    /**
     * Called when mod initialization is over. Configs built with the API after this are refused (D37).
     */
    public static void closeRegistration(){
        ConfigManager.closeRegistration();
    }

    public static ConfigBuilder createBuilder(String modid, String name, ConfigSide side){
        return new ConfigBuilderImpl(modid, name, side);
    }

    public static boolean isModLoaded(String modid){
        PapyrusPlatform platform = getPlatform();
        return platform != null && platform.isModLoaded(modid);
    }

    public static String modName(String modid){
        PapyrusPlatform platform = getPlatform();
        return platform == null ? modid : platform.getModName(modid);
    }

    /**
     * {@code config.<modid>.<path>}.
     */
    public static String translationKey(ConfigValue<?> value){
        return "config." + value.getModid() + "." + value.getPath();
    }

    /**
     * The value's key split into words: "maxLoadedChunksPerPlayer" becomes "Max loaded chunks per player".
     */
    public static String displayName(ConfigValue<?> value){
        String path = value.getPath();
        return displayName(path.substring(path.lastIndexOf('.') + 1));
    }

    /**
     * The key split into words: at capitals, digits, underscores, dashes and spaces. The first word is capitalized, the
     * others lowercase; acronyms keep their capitals.
     */
    public static String displayName(String key){
        List<String> words = new ArrayList<>();
        StringBuilder word = new StringBuilder();
        for(int i = 0; i < key.length(); i++){
            char c = key.charAt(i);
            if(c == '_' || c == '-' || Character.isWhitespace(c)){
                flushWord(words, word);
                continue;
            }
            if(!word.isEmpty()){
                char previous = word.charAt(word.length() - 1);
                boolean nextLower = i + 1 < key.length() && Character.isLowerCase(key.charAt(i + 1));
                boolean split = (Character.isUpperCase(c) && (!Character.isUpperCase(previous) || nextLower)) || Character.isDigit(c) != Character.isDigit(previous);
                if(split)
                    flushWord(words, word);
            }
            word.append(c);
        }
        flushWord(words, word);
        StringBuilder name = new StringBuilder();
        for(int i = 0; i < words.size(); i++){
            String part = words.get(i);
            boolean acronym = part.length() > 1 && part.equals(part.toUpperCase(Locale.ROOT)) && !part.equals(part.toLowerCase(Locale.ROOT));
            if(!acronym){
                part = part.toLowerCase(Locale.ROOT);
                if(i == 0)
                    part = Character.toUpperCase(part.charAt(0)) + part.substring(1);
            }
            name.append(i == 0 ? "" : " ").append(part);
        }
        return name.toString();
    }

    private static void flushWord(List<String> words, StringBuilder word){
        if(!word.isEmpty())
            words.add(word.toString());
        word.setLength(0);
    }

    /**
     * A world's folder opens for loading, before its datapacks load.
     */
    public static void onWorldOpening(Path worldDirectory){
        try{
            ConfigManager.onWorldOpening(worldDirectory);
        }catch(Exception e){
            LOGGER.error("Failed to read the config files of world '" + worldDirectory + "'!", e);
        }
    }

    /**
     * A world's folder closed.
     */
    public static void onWorldClosed(Path worldDirectory){
        try{
            ConfigManager.onWorldClosed(worldDirectory);
        }catch(Exception e){
            LOGGER.error("Failed to drop the config files of world '" + worldDirectory + "'!", e);
        }
    }

    /**
     * Called when a server starts (dedicated or integrated), before worlds load.
     *
     * @param worldDirectory the world's folder, which holds {@code serverconfig}
     */
    public static void onServerStarting(Path worldDirectory){
        ConfigManager.onServerStarting(worldDirectory);
    }

    public static void onServerStopped(){
        RemoteEditing.reset();
        ConfigManager.onServerStopped();
    }

    /**
     * Called on the client when it joined a world (a server, LAN or singleplayer), after the configuration phase.
     */
    public static void onClientJoined(){
        ConfigManager.onClientJoined();
    }

    /**
     * Called on the client when it left a world.
     */
    public static void onClientLeft(){
        RemoteClient.onClientLeft();
        ConfigManager.onClientLeft();
    }

    /**
     * Called on the server when a player left.
     */
    public static void onPlayerLeft(UUID player){
        RemoteEditing.onPlayerLeft(player);
        ConfigManager.onPlayerLeft(player);
    }

    /**
     * Server side: answers a request of a player's config screen. Runs on the server thread.
     *
     * @return the response to send back
     */
    public static byte[] handleRemoteRequest(UUID player, String playerName, byte[] data){
        return RemoteEditing.handleRequest(new RemoteActor(player, playerName), data);
    }

    /**
     * Client side: takes the server's answer to a request. Runs on the client thread.
     */
    public static void handleRemoteResponse(byte[] data){
        RemoteClient.handleResponse(data);
    }

    /**
     * The ids of the configs with values the server sends to its players.
     */
    public static List<String> getSyncedConfigIds(){
        return ConfigManager.getSyncedConfigIds();
    }

    /**
     * Server side: writes the config's synced values.
     */
    public static void writeSync(String configId, PapyrusBuffer buffer){
        ConfigManager.writeSync(configId, buffer);
    }

    /**
     * Client side: reads values sent by the server. Unknown configs and values are skipped.
     */
    public static void readSync(String configId, PapyrusBuffer buffer){
        ConfigManager.readSync(configId, buffer);
    }

    /**
     * Client side: whether any loaded config has values to send to the server.
     */
    public static boolean hasClientValues(){
        return ConfigManager.hasClientValues();
    }

    /**
     * Client side: writes the values marked to be sent to the server.
     */
    public static void writeClientValues(PapyrusBuffer buffer){
        ConfigManager.writeClientValues(buffer);
    }

    /**
     * Server side: reads a player's client values. Unknown values are skipped.
     */
    public static void readClientValues(UUID player, PapyrusBuffer buffer){
        ConfigManager.readClientValues(player, buffer);
    }

    /**
     * Finds a value by mod id and path, for data conditions. Looks in the mod's common, server and client configs, in
     * that order. Null when there is none.
     */
    public static ConfigValue<?> findValue(String modid, String path){
        return ConfigManager.findValue(modid, path);
    }

    /**
     * Marks a value as read by a data condition, so changing it reloads data packs.
     */
    public static void markUsedByDataCondition(ConfigValue<?> value){
        if(value instanceof ValueImpl<?,?> impl)
            impl.markUsedByDataCondition();
    }
}
