package com.supermartijn642.papyrus.core.config;

import com.supermartijn642.papyrus.api.ConfigSide;
import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.ValueLayer;
import com.supermartijn642.papyrus.api.element.ConfigElement;
import com.supermartijn642.papyrus.api.type.PapyrusBuffer;
import com.supermartijn642.papyrus.core.PapyrusCore;
import com.supermartijn642.papyrus.core.PapyrusPlatform;
import com.supermartijn642.papyrus.core.file.FileWatcher;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Holds every registered config and runs loading, the lifecycle, syncing and client values.
 */
public final class ConfigManager {

    public static final int MAX_CONFIG_ID_BYTES = 1024;
    public static final int MAX_PATH_BYTES = 1024;
    private static final int MAX_SYNC_VALUE_BYTES = 8 * 1024 * 1024;
    private static final int MAX_CLIENT_VALUES = 1024;
    private static final int MAX_CLIENT_VALUE_BYTES = 64 * 1024;

    private static final List<ConfigImpl> CONFIGS = new CopyOnWriteArrayList<>();
    private static final Map<String,ConfigImpl> CONFIGS_BY_ID = new ConcurrentHashMap<>();
    private static final Map<String,ConfigFile> FILES = new ConcurrentHashMap<>();
    private static final Object WATCHER_LOCK = new Object();
    private static volatile FileWatcher watcher;
    private static volatile boolean registrationClosed;
    private static volatile boolean serverRunning;
    private static volatile boolean clientJoined;
    private static volatile Path worldDirectory;

    private ConfigManager(){
    }

    /**
     * Starts the file watcher. Called when the platform is first loaded, which can be while another thread holds this
     * class's lock for a registration, so it takes a lock of its own.
     */
    public static void init(boolean watchFiles){
        synchronized(WATCHER_LOCK){
            if(watchFiles && watcher == null)
                watcher = new FileWatcher();
        }
    }

    /**
     * Forgets every config and stops the watcher, for tests.
     */
    public static synchronized void reset(){
        if(watcher != null)
            watcher.close();
        watcher = null;
        CONFIGS.clear();
        CONFIGS_BY_ID.clear();
        FILES.clear();
        registrationClosed = false;
        serverRunning = false;
        clientJoined = false;
        worldDirectory = null;
        CodeEdits.reset();
    }

    static Collection<ConfigFile> getFiles(){
        return FILES.values();
    }

    public static FileWatcher getWatcher(){
        return watcher;
    }

    public static boolean isPhysicalClient(){
        PapyrusPlatform platform = PapyrusCore.getPlatform();
        return platform == null || platform.isPhysicalClient();
    }

    public static Path getConfigDirectory(){
        return PapyrusCore.getPlatform().getConfigDirectory();
    }

    public static Path getGameDirectory(){
        return PapyrusCore.getPlatform().getGameDirectory();
    }

    public static boolean isWorldLoaded(){
        return serverRunning || clientJoined;
    }

    public static boolean isServerRunning(){
        return serverRunning;
    }

    public static boolean isClientJoined(){
        return clientJoined;
    }

    public static void closeRegistration(){
        registrationClosed = true;
    }

    public static boolean isRegistrationClosed(){
        return registrationClosed;
    }

    public static List<ConfigImpl> getConfigs(){
        return Collections.unmodifiableList(CONFIGS);
    }

    public static ConfigImpl getConfig(String id){
        return CONFIGS_BY_ID.get(id);
    }

    /**
     * Whether a config with the id or a file with the path is registered.
     */
    public static boolean isTaken(String configId, String relativePath){
        return CONFIGS_BY_ID.containsKey(configId) || FILES.containsKey(normalize(relativePath));
    }

    private static String normalize(String relativePath){
        return relativePath.toLowerCase(Locale.ROOT);
    }

    /**
     * The path without its extension, in lower case.
     */
    private static String stem(String relativePath){
        String path = normalize(relativePath);
        int dot = path.lastIndexOf('.');
        return dot > path.lastIndexOf('/') ? path.substring(0, dot) : path;
    }

    /**
     * Registers the configs stored in the file, loads the file and applies the values.
     */
    public static synchronized void register(ConfigFile file){
        String fileKey = normalize(file.getRelativePath());
        if(FILES.containsKey(fileKey))
            throw new IllegalStateException("Config file '" + file.getRelativePath() + "' is already used by another config!");
        // Files that only differ in their extension would share a record of defaults
        String stem = stem(file.getRelativePath());
        for(ConfigFile other : FILES.values()){
            if(stem(other.getRelativePath()).equals(stem))
                throw new IllegalStateException("Config file '" + file.getRelativePath() + "' has the same name as config file '" + other.getRelativePath() + "', which is already used by another config!");
        }
        for(ConfigImpl config : file.getConfigs()){
            if(CONFIGS_BY_ID.containsKey(config.getId()))
                throw new IllegalStateException("Config '" + config.getId() + "' of mod '" + config.getModid() + "' is already registered!");
        }
        FILES.put(fileKey, file);
        for(ConfigImpl config : file.getConfigs()){
            CONFIGS_BY_ID.put(config.getId(), config);
            CONFIGS.add(config);
        }

        if(PapyrusCore.getPlatform() != null && !file.getPresentValues().isEmpty()){
            file.load();
            FileWatcher watcher = ConfigManager.watcher;
            if(watcher != null)
                watcher.watch(file.getPath(), () -> runOnMainThread(isServerSide(file), () -> reloadFile(file)));
            if(ConfigManager.worldDirectory != null && file.hasPerWorldValues())
                loadWorldFile(file, ConfigManager.worldDirectory);
        }
        ApplyBatch batch = new ApplyBatch(ChangeSource.FILE);
        refreshAll(batch, false);
        batch.finish();
    }

    /**
     * Runs the task on the thread its changes are applied on, see {@link PapyrusPlatform#executeOnMainThread}.
     *
     * @param serverSide whether the task changes COMMON or SERVER values, as opposed to CLIENT values
     */
    public static void runOnMainThread(boolean serverSide, Runnable task){
        PapyrusPlatform platform = PapyrusCore.getPlatform();
        if(platform == null)
            task.run();
        else
            platform.executeOnMainThread(serverSide, task);
    }

    /**
     * Whether changes from the file are server side: false when every config in the file is a CLIENT config.
     */
    public static boolean isServerSide(ConfigFile file){
        for(ConfigImpl config : file.getConfigs()){
            if(config.getSide() != ConfigSide.CLIENT)
                return true;
        }
        return false;
    }

    /**
     * Reads the file again after it changed on disk, and applies the changes. Runs on the main thread.
     */
    public static synchronized void reloadFile(ConfigFile file){
        file.reload();
        ApplyBatch batch = new ApplyBatch(ChangeSource.FILE);
        refreshAll(batch, false);
        batch.finish();
    }

    /**
     * Reads the files that changed on disk again, and applies the changes. The watcher does that a moment later or not at
     * all, while a save must not undo them. Runs on the main thread.
     *
     * The open world's files with overrides are read again as well.
     *
     * @return the files that have mistakes or can't be read, so they can't be saved either
     */
    public static synchronized Set<FileLayer> refreshFiles(Collection<ConfigFile> files){
        Set<FileLayer> unreadable = new LinkedHashSet<>();
        boolean reloaded = false;
        for(ConfigFile file : files){
            ConfigFile.RefreshResult result = file.refresh();
            if(result == ConfigFile.RefreshResult.UNREADABLE)
                unreadable.add(FileLayer.global(file));
            ConfigFile.RefreshResult worldResult = file.refreshWorld();
            if(worldResult == ConfigFile.RefreshResult.UNREADABLE)
                unreadable.add(FileLayer.world(file));
            // A world file that just broke lost its overrides
            reloaded |= result == ConfigFile.RefreshResult.RELOADED || worldResult != ConfigFile.RefreshResult.UNCHANGED;
        }
        if(reloaded){
            ApplyBatch batch = new ApplyBatch(ChangeSource.FILE);
            refreshAll(batch, false);
            batch.finish();
        }
        return unreadable;
    }

    /**
     * Saves the config screen's edits: sets each value's CONFIG_FILE layer (null when the new value equals the default) or
     * WORLD_FILE layer, writes each changed file once and applies what the timing allows in one batch with
     * {@link ChangeSource#SCREEN}.
     * Edits of server-side files run on the server thread, the others on the client thread
     * ({@link #runOnMainThread}); the future completes after both.
     *
     * @return the files that couldn't be written, empty when everything was saved
     */
    public static CompletableFuture<List<FileLayer>> applyScreenEdits(List<ScreenEdit<?>> edits){
        // Per file, server-side files and client files apart
        Map<FileLayer,List<ScreenEdit<?>>> serverFiles = new LinkedHashMap<>();
        Map<FileLayer,List<ScreenEdit<?>>> clientFiles = new LinkedHashMap<>();
        for(ScreenEdit<?> edit : edits){
            ConfigImpl config = edit.value().getConfig();
            if(config == null){
                PapyrusCore.LOGGER.warn("Value '" + edit.value().getPath() + "' of mod '" + edit.value().getModid() + "' has no config, ignoring its edit!");
                continue;
            }
            (isServerSide(config.getFile()) ? serverFiles : clientFiles).computeIfAbsent(FileLayer.of(edit), f -> new ArrayList<>()).add(edit);
        }
        CompletableFuture<List<FileLayer>> result = new CompletableFuture<>();
        if(serverFiles.isEmpty() && clientFiles.isEmpty()){
            result.complete(List.of());
            return result;
        }
        List<FileLayer> failed = new CopyOnWriteArrayList<>();
        int groups = (serverFiles.isEmpty() ? 0 : 1) + (clientFiles.isEmpty() ? 0 : 1);
        AtomicInteger remaining = new AtomicInteger(groups);
        Runnable groupDone = () -> {
            if(remaining.decrementAndGet() == 0)
                runOnMainThread(false, () -> result.complete(List.copyOf(failed)));
        };
        if(!serverFiles.isEmpty())
            runOnMainThread(true, () -> applyEditGroup(serverFiles, failed, groupDone));
        if(!clientFiles.isEmpty())
            runOnMainThread(false, () -> applyEditGroup(clientFiles, failed, groupDone));
        return result;
    }

    private static void applyEditGroup(Map<FileLayer,List<ScreenEdit<?>>> files, List<FileLayer> failed, Runnable done){
        try{
            synchronized(ConfigManager.class){
                for(Map.Entry<FileLayer,List<ScreenEdit<?>>> entry : files.entrySet()){
                    if(writeEdits(entry.getKey(), entry.getValue()) == null)
                        failed.add(entry.getKey());
                }
                retryIgnoredWorldValues(files.keySet());
                ApplyBatch batch = new ApplyBatch(ChangeSource.SCREEN);
                refreshAll(batch, false);
                batch.finish();
            }
        }catch(RuntimeException e){
            PapyrusCore.LOGGER.error("Failed to apply the config screen's changes!", e);
            for(FileLayer file : files.keySet()){
                if(!failed.contains(file))
                    failed.add(file);
            }
        }finally{
            done.run();
        }
    }

    /**
     * Sets the file's layer of the values and writes the file.
     *
     * @return what the file had before the edits, or null when the file couldn't be written, so its values stay as they
     * were
     */
    private static OldFile writeEdits(FileLayer file, List<ScreenEdit<?>> edits){
        if(file.getPath() == null){
            PapyrusCore.LOGGER.error("Not saving config file '" + file.getName() + "', since there is no world open!");
            return null;
        }
        // Values that mods set just before this aren't part of these edits
        CodeEdits.save(file.file(), true);
        if(refreshFiles(List.of(file.file())).contains(file)){
            PapyrusCore.LOGGER.error("Not saving config file '" + file.getName() + "', since that would lose what is in it now, which can't be read!");
            return null;
        }
        // As it was, to restore when the file can't be written
        OldFile old = new OldFile(file, new LinkedHashMap<>(), file.file().getIgnoredWorldValues(), Files.exists(file.getPath()));
        for(ScreenEdit<?> edit : edits){
            if(!old.layers().containsKey(edit.value()))
                old.layers().put(edit.value(), edit.value().getLayer(file.layer()));
            applyScreenEdit(edit);
        }
        try{
            file.writeChecked();
            return old;
        }catch(IOException | RuntimeException e){
            PapyrusCore.LOGGER.error("Failed to save config file '" + file.getName() + "', keeping its values as they were!", e);
            old.restoreValues();
            return null;
        }
    }

    /**
     * A file's values from before edits.
     *
     * @param layers  the file's layer of the edited values
     * @param ignored the world file's ignored entries
     * @param existed whether there was a file
     */
    private record OldFile(FileLayer file, Map<ValueImpl<?,?>,Object> layers, Map<ValueImpl<?,?>,ConfigElement> ignored, boolean existed) {

        void restoreValues(){
            this.layers.forEach((value, layer) -> setLayerUnchecked(value, this.file.layer(), layer));
            if(this.file.isWorld())
                this.file.file().setIgnoredWorldValues(this.ignored);
        }

        /**
         * Undoes edits that were written.
         */
        void restore() throws IOException{
            this.restoreValues();
            if(this.file.isWorld() && !this.existed)
                this.file.file().deleteWorldFile();
            else
                this.file.writeChecked();
        }
    }

    /**
     * Uses the ignored entries of the world's files that the saved values allow again.
     */
    private static void retryIgnoredWorldValues(Collection<FileLayer> saved){
        saved.stream().map(FileLayer::file).distinct().forEach(ConfigFile::retryIgnoredWorldValues);
    }

    /**
     * Applies checked changes a player or command made on the server: like {@link #applyScreenEdits}, but at once, and
     * when one of the files can't be written, none of them changes. Runs on the server thread.
     *
     * @param actor who made the changes, for the log
     */
    public static synchronized ServerEditResult applyServerEdits(List<ScreenEdit<?>> edits, ChangeSource source, String actor){
        Map<FileLayer,List<ScreenEdit<?>>> files = new LinkedHashMap<>();
        for(ScreenEdit<?> edit : edits)
            files.computeIfAbsent(FileLayer.of(edit), f -> new ArrayList<>()).add(edit);
        Set<FileLayer> failed = new LinkedHashSet<>();
        List<OldFile> written = new ArrayList<>();
        for(Map.Entry<FileLayer,List<ScreenEdit<?>>> entry : files.entrySet()){
            OldFile old = writeEdits(entry.getKey(), entry.getValue());
            if(old == null){
                failed.add(entry.getKey());
                break;
            }
            written.add(old);
        }
        if(!failed.isEmpty()){
            for(OldFile old : written){
                try{
                    old.restore();
                }catch(IOException | RuntimeException e){
                    PapyrusCore.LOGGER.error("Failed to undo the changes to config file '" + old.file().getName() + "' after another file could not be saved!", e);
                }
            }
        }
        retryIgnoredWorldValues(files.keySet());
        ApplyBatch batch = new ApplyBatch(source, actor);
        refreshAll(batch, false);
        batch.finish();
        Set<ValueImpl<?,?>> applied = new HashSet<>();
        for(ApplyBatch.Change<?> change : batch.getChanges())
            applied.add(change.value());
        return new ServerEditResult(failed, applied);
    }

    /**
     * @param failedFiles the files that couldn't be written; when there are any, nothing was saved
     * @param applied     the values that changed in the game right away
     */
    public record ServerEditResult(Set<FileLayer> failedFiles, Set<ValueImpl<?,?>> applied) {
    }

    /**
     * Sets the edit's layer of the value to the edit; an invalid value is corrected when its type can, else skipped.
     *
     * @return false when the value was invalid and couldn't be corrected, so it wasn't set
     */
    private static <T> boolean applyScreenEdit(ScreenEdit<T> edit){
        ValueImpl<T,?> value = edit.value();
        T newValue = edit.newValue();
        boolean world = edit.layer() == ValueLayer.WORLD_FILE;
        if(world && !value.isWorldValue()){
            PapyrusCore.LOGGER.warn("Value '" + value.getPath() + "' of config '" + value.getConfig().getId() + "' can't differ per world, not saving it for this world!");
            return false;
        }
        if(world && newValue == null){
            value.getConfig().getFile().forgetIgnoredWorldValue(value);
            value.setLayer(ValueLayer.WORLD_FILE, null);
            return true;
        }
        Message problem = value.checkRemote(newValue);
        if(problem != null){
            T corrected = newValue == null ? null : value.getType().correct(newValue);
            if(corrected == null || value.checkRemote(corrected) != null){
                PapyrusCore.LOGGER.warn("Edited value '" + value.getPath() + "' of config '" + value.getConfig().getId() + "' is invalid (" + problem.getText() + "), not saving it!");
                return false;
            }
            PapyrusCore.LOGGER.warn("Edited value '" + value.getPath() + "' of config '" + value.getConfig().getId() + "' was '" + value.getType().toText(newValue) + "' (" + problem.getText() + "), corrected it to '" + value.getType().toText(corrected) + "'!");
            newValue = corrected;
        }
        if(world)
            value.getConfig().getFile().forgetIgnoredWorldValue(value);
        // A world's value stays set when it equals the default, so it doesn't change along with the config file
        value.setLayer(edit.layer(), !world && value.getType().areEqual(newValue, value.getDefault()) ? null : newValue);
        return true;
    }

    /**
     * Applies every value whose timing allows it.
     */
    public static void refreshAll(ApplyBatch batch, boolean applyRejoin){
        for(ConfigImpl config : CONFIGS){
            for(ValueImpl<?,?> value : config.getValues())
                value.refresh(batch, applyRejoin);
        }
    }

    // Lifecycle

    /**
     * Reads the world's files when its folder opens, before its datapacks and worldgen load, so data conditions see the
     * world's values. Nothing happens when the folder's files are already read or a server runs.
     */
    public static synchronized void onWorldOpening(Path worldDirectory){
        if(serverRunning || !switchWorldFiles(worldDirectory))
            return;
        ApplyBatch batch = new ApplyBatch(ChangeSource.WORLD);
        refreshAll(batch, true);
        batch.finish();
    }

    /**
     * Drops the world's files when its folder closes without a server having started, such as when opening it failed
     * or was cancelled. A running server drops them when it stops.
     */
    public static synchronized void onWorldClosed(Path worldDirectory){
        if(serverRunning || ConfigManager.worldDirectory == null || !ConfigManager.worldDirectory.equals(normalize(worldDirectory)))
            return;
        clearWorldFiles();
        ApplyBatch batch = new ApplyBatch(ChangeSource.WORLD);
        refreshAll(batch, false);
        batch.finish();
    }

    /**
     * Reads the world files of the folder, after dropping those of another folder.
     *
     * @return whether anything changed
     */
    private static boolean switchWorldFiles(Path worldDirectory){
        Path directory = normalize(worldDirectory);
        if(directory.equals(ConfigManager.worldDirectory))
            return false;
        if(ConfigManager.worldDirectory != null)
            clearWorldFiles();
        ConfigManager.worldDirectory = directory;
        if(PapyrusCore.getPlatform() != null){
            for(ConfigFile file : FILES.values()){
                if(file.hasPerWorldValues())
                    loadWorldFile(file, directory);
            }
        }
        return true;
    }

    private static void clearWorldFiles(){
        FileWatcher watcher = ConfigManager.watcher;
        for(ConfigFile file : FILES.values()){
            CodeEdits.save(file, false);
            if(file.getWorldFile() != null && watcher != null)
                watcher.unwatch(file.getWorldFile());
            file.clearWorld();
        }
        worldDirectory = null;
    }

    private static Path normalize(Path path){
        return path.toAbsolutePath().normalize();
    }

    public static synchronized void onServerStarting(Path worldDirectory){
        serverRunning = true;
        switchWorldFiles(worldDirectory);
        ApplyBatch batch = new ApplyBatch(ChangeSource.WORLD);
        refreshAll(batch, true);
        batch.finish();

        // Ids that aren't loaded, once per server start
        for(ConfigImpl config : CONFIGS){
            if(!config.isPresent() || config.getSide() == ConfigSide.CLIENT)
                continue;
            for(ValueImpl<?,?> value : config.getValues()){
                if(value.isPresent())
                    checkLoaded(value);
            }
        }
    }

    private static void loadWorldFile(ConfigFile file, Path worldDirectory){
        file.loadWorld(worldDirectory);
        FileWatcher watcher = ConfigManager.watcher;
        if(watcher != null){
            watcher.watch(file.getWorldFile(), () -> runOnMainThread(true, () -> {
                synchronized(ConfigManager.class){
                    if(file.getWorldFile() == null)
                        return;
                    file.reloadWorld();
                    ApplyBatch batch = new ApplyBatch(ChangeSource.FILE);
                    refreshAll(batch, false);
                    batch.finish();
                }
            }));
        }
    }

    private static <T> void checkLoaded(ValueImpl<T,?> value){
        try{
            for(Message message : value.getType().checkLoaded(value.get()))
                PapyrusCore.LOGGER.warn("Value '" + value.getPath() + "' of config '" + value.getConfig().getId() + "': " + message.getText() + "!");
        }catch(Exception e){
            PapyrusCore.LOGGER.error("Failed to check value '" + value.getPath() + "' of config '" + value.getConfig().getId() + "'!", e);
        }
    }

    public static synchronized void onServerStopped(){
        clearWorldFiles();
        serverRunning = false;
        for(ConfigImpl config : CONFIGS){
            for(ValueImpl<?,?> value : config.getValues())
                value.clearPlayerValues();
        }
        ApplyBatch batch = new ApplyBatch(ChangeSource.WORLD);
        refreshAll(batch, false);
        batch.finish();
    }

    public static synchronized void onClientJoined(){
        clientJoined = true;
        ApplyBatch batch = new ApplyBatch(ChangeSource.CONNECTION);
        refreshAll(batch, true);
        batch.finish();
    }

    public static synchronized void onClientLeft(){
        clientJoined = false;
        for(ConfigImpl config : CONFIGS){
            for(ValueImpl<?,?> value : config.getValues())
                value.setLayer(ValueLayer.SERVER, null);
        }
        ApplyBatch batch = new ApplyBatch(ChangeSource.CONNECTION);
        refreshAll(batch, false);
        batch.finish();
    }

    public static void onPlayerLeft(UUID player){
        for(ConfigImpl config : CONFIGS){
            for(ValueImpl<?,?> value : config.getValues())
                value.clearPlayerValue(player);
        }
    }

    // Sync, server to client

    /**
     * Safe to call from a network thread: reads only fixed config data and each value's applied value.
     */
    public static List<String> getSyncedConfigIds(){
        List<String> ids = new ArrayList<>();
        for(ConfigImpl config : CONFIGS){
            if(config.isPresent() && config.isSynced())
                ids.add(config.getId());
        }
        return ids;
    }

    /**
     * Per value its path and a length-prefixed blob, so the client skips values it doesn't know. Safe to call from a
     * network thread.
     */
    public static void writeSync(String configId, PapyrusBuffer buffer){
        ConfigImpl config = CONFIGS_BY_ID.get(configId);
        List<ValueImpl<?,?>> values = new ArrayList<>();
        if(config != null){
            for(ValueImpl<?,?> value : config.getValues()){
                if(value.isSynced())
                    values.add(value);
            }
        }
        buffer.writeVarInt(values.size());
        for(ValueImpl<?,?> value : values){
            buffer.writeString(value.getPath());
            buffer.writeBytes(encode(value));
        }
    }

    private static <T> byte[] encode(ValueImpl<T,?> value){
        PapyrusBuffer blob = new PapyrusBuffer();
        value.getType().encode(value.get(), blob);
        return blob.toByteArray();
    }

    public static synchronized void readSync(String configId, PapyrusBuffer buffer){
        // The host of a singleplayer or LAN world has the values already
        if(serverRunning)
            return;
        ConfigImpl config = CONFIGS_BY_ID.get(configId);
        if(config == null){
            PapyrusCore.LOGGER.warn("Server sent values for unknown config '" + configId + "', ignoring them!");
            return;
        }
        int count = buffer.readVarInt();
        if(count < 0)
            throw new IllegalStateException("Negative value count " + count + "!");
        Map<ValueImpl<?,?>,Object> received = new HashMap<>();
        for(int i = 0; i < count; i++){
            String path = buffer.readString(MAX_PATH_BYTES);
            byte[] bytes = buffer.readBytes(MAX_SYNC_VALUE_BYTES);
            ValueImpl<?,?> value = config.getValue(path);
            if(value == null || !value.isSynced())
                continue;
            Object decoded = decode(value, bytes, "server");
            if(decoded != null)
                received.put(value, decoded);
        }
        for(ValueImpl<?,?> value : config.getValues()){
            if(value.isSynced())
                setLayerUnchecked(value, ValueLayer.SERVER, received.get(value));
        }
        ApplyBatch batch = new ApplyBatch(ChangeSource.SYNC);
        refreshAll(batch, false);
        batch.finish();
    }

    /**
     * Decodes and checks a value from the other side. Null with a warning when it's unusable.
     */
    private static <T> T decode(ValueImpl<T,?> value, byte[] bytes, String sender){
        T decoded;
        try{
            PapyrusBuffer blob = PapyrusBuffer.wrap(bytes);
            decoded = value.getType().decode(blob);
        }catch(RuntimeException e){
            PapyrusCore.LOGGER.warn("Could not read value '" + value.getPath() + "' of config '" + value.getConfig().getId() + "' sent by " + sender + ": " + e.getMessage() + "!");
            return null;
        }
        Message problem = value.checkRemote(decoded);
        if(problem != null){
            PapyrusCore.LOGGER.warn("Value '" + value.getPath() + "' of config '" + value.getConfig().getId() + "' sent by " + sender + " is invalid: " + problem.getText() + "!");
            return null;
        }
        return decoded;
    }

    @SuppressWarnings("unchecked")
    static <T> void setLayerUnchecked(ValueImpl<T,?> value, ValueLayer layer, Object object){
        value.setLayer(layer, (T)object);
    }

    @SuppressWarnings("unchecked")
    private static <T> void setPlayerValueUnchecked(ValueImpl<T,?> value, UUID player, Object object){
        value.setPlayerValue(player, (T)object);
    }

    // Client values, client to server

    public static boolean hasClientValues(){
        for(ConfigImpl config : CONFIGS){
            if(config.isPresent() && config.hasSentToServer())
                return true;
        }
        return false;
    }

    public static void writeClientValues(PapyrusBuffer buffer){
        List<ValueImpl<?,?>> values = new ArrayList<>();
        for(ConfigImpl config : CONFIGS){
            if(!config.isPresent())
                continue;
            for(ValueImpl<?,?> value : config.getValues()){
                if(value.isSentToServer())
                    values.add(value);
            }
        }
        buffer.writeVarInt(values.size());
        for(ValueImpl<?,?> value : values){
            buffer.writeString(value.getConfig().getId());
            buffer.writeString(value.getPath());
            buffer.writeBytes(encode(value));
        }
    }

    /**
     * Reads a player's client values as untrusted input: unknown values are skipped, unreadable or invalid ones are
     * dropped with a warning, and the number and size of values is capped.
     */
    public static void readClientValues(UUID player, PapyrusBuffer buffer){
        int count = buffer.readVarInt();
        if(count < 0 || count > MAX_CLIENT_VALUES){
            PapyrusCore.LOGGER.warn("Player '" + player + "' sent " + count + " client values, ignoring them!");
            return;
        }
        String sender = "player '" + player + "'";
        Map<ValueImpl<?,?>,Object> received = new HashMap<>();
        for(int i = 0; i < count; i++){
            String configId = buffer.readString(MAX_CONFIG_ID_BYTES);
            String path = buffer.readString(MAX_PATH_BYTES);
            byte[] bytes = buffer.readBytes(MAX_CLIENT_VALUE_BYTES);
            ConfigImpl config = CONFIGS_BY_ID.get(configId);
            ValueImpl<?,?> value = config == null ? null : config.getValue(path);
            if(value == null || !value.isSentToServer())
                continue;
            Object decoded = decode(value, bytes, sender);
            if(decoded != null)
                received.put(value, decoded);
        }
        for(ConfigImpl config : CONFIGS){
            if(!config.hasSentToServer())
                continue;
            for(ValueImpl<?,?> value : config.getValues()){
                if(value.isSentToServer())
                    setPlayerValueUnchecked(value, player, received.get(value));
            }
        }
    }

    // Lookup

    public static ValueImpl<?,?> findValue(String modid, String path){
        for(ConfigSide side : new ConfigSide[]{ConfigSide.COMMON, ConfigSide.SERVER, ConfigSide.CLIENT}){
            for(ConfigImpl config : CONFIGS){
                if(config.getSide() != side || !config.getModid().equals(modid))
                    continue;
                ValueImpl<?,?> value = config.getValue(path);
                if(value != null)
                    return value;
            }
        }
        return null;
    }
}
