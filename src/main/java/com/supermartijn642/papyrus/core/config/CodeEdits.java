package com.supermartijn642.papyrus.core.config;

import com.supermartijn642.papyrus.api.ConfigSide;
import com.supermartijn642.papyrus.api.ConfigValue;
import com.supermartijn642.papyrus.api.EditResult;
import com.supermartijn642.papyrus.api.EditResult.Correction;
import com.supermartijn642.papyrus.api.EditResult.Reason;
import com.supermartijn642.papyrus.api.EditResult.Refusal;
import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.ValueLayer;
import com.supermartijn642.papyrus.api.condition.Values;
import com.supermartijn642.papyrus.core.PapyrusCore;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Values that mods set from their own code. These apply at once and are written a moment later, so that a value that
 * changes many times in a row, such as with a slider, is written once. All state is guarded by the lock of
 * {@link ConfigManager}.
 */
public final class CodeEdits {

    /**
     * How long after the last change the files are written, and how long after the first one at the latest.
     */
    private static final long SAVE_DELAY = TimeUnit.SECONDS.toNanos(1), MAX_SAVE_DELAY = TimeUnit.SECONDS.toNanos(5);
    /**
     * How long the game waits for the last save when it closes.
     */
    private static final long SHUTDOWN_TIMEOUT_MILLIS = 5000;

    private static ScheduledExecutorService timer;
    private static boolean scheduled;
    private static long firstChange, lastChange;

    private CodeEdits(){
    }

    /**
     * Forgets the planned save, for tests.
     */
    static void reset(){
        scheduled = false;
    }

    /**
     * Checks the new values, applies them on the thread they belong to and plans the save.
     *
     * @param newValues the values with what to set them to, null for the default
     */
    public static EditResult apply(Map<ValueImpl<?,?>,Object> newValues){
        CheckedEdits edits;
        synchronized(ConfigManager.class){
            edits = check(newValues);
        }
        if(!edits.refusals().isEmpty())
            return new EditResult(edits.refusals(), List.of());
        Map<ValueImpl<?,?>,Object> serverValues = new LinkedHashMap<>(), clientValues = new LinkedHashMap<>();
        edits.values().forEach((value, newValue) -> (ConfigManager.isServerSide(value.getConfig().getFile()) ? serverValues : clientValues).put(value, newValue));
        // Filled before this returns when this is the right thread already
        List<Refusal> refusals = new CopyOnWriteArrayList<>();
        if(!serverValues.isEmpty())
            ConfigManager.runOnMainThread(true, () -> refusals.addAll(applyNow(serverValues)));
        if(!clientValues.isEmpty())
            ConfigManager.runOnMainThread(false, () -> refusals.addAll(applyNow(clientValues)));
        List<Refusal> found = List.copyOf(refusals);
        return new EditResult(found, found.isEmpty() ? edits.corrections() : List.of());
    }

    /**
     * Applies checked values. Runs on the main thread.
     *
     * @return why nothing was applied, else empty
     */
    private static List<Refusal> applyNow(Map<ValueImpl<?,?>,Object> newValues){
        synchronized(ConfigManager.class){
            // The files are only read at the first of a row of changes, and when the world's file may have been repaired
            Set<ConfigFile> files = new LinkedHashSet<>();
            for(ValueImpl<?,?> value : newValues.keySet()){
                FileLayer file = targetFile(value);
                if(file.file().needsReadBeforeEdit(file.layer()) || value.isWorldValue() && file.file().isWorldBroken())
                    files.add(file.file());
            }
            Set<FileLayer> unreadable = files.isEmpty() ? Set.of() : ConfigManager.refreshFiles(files);
            List<Refusal> refusals = new ArrayList<>();
            for(ValueImpl<?,?> value : newValues.keySet()){
                // Whether the world has its own value isn't known while its file can't be read
                if(unreadable.contains(targetFile(value)) || value.isWorldValue() && value.getConfig().getFile().isWorldBroken())
                    refusals.add(new Refusal(value, Reason.FILE_UNREADABLE, Message.translatable("papyrus.edit.file_unreadable", "Its config file has mistakes or can't be read")));
            }
            // Again, since the files, another edit or the server can have changed values after these were checked
            if(refusals.isEmpty()){
                CheckedEdits edits = check(newValues);
                newValues = edits.values();
                refusals.addAll(edits.refusals());
            }
            if(!refusals.isEmpty()){
                for(Refusal refusal : refusals)
                    PapyrusCore.LOGGER.warn("Mod '" + refusal.value().getModid() + "' can't set its value '" + refusal.value().getPath() + "': " + refusal.message().getText() + "!");
                return refusals;
            }

            boolean changed = false;
            for(Map.Entry<ValueImpl<?,?>,Object> entry : newValues.entrySet())
                changed |= setValue(entry.getKey(), entry.getValue());
            if(!changed)
                return List.of();
            newValues.keySet().stream().map(value -> value.getConfig().getFile()).distinct().forEach(ConfigFile::retryIgnoredWorldValues);
            planSave();
            ApplyBatch batch = new ApplyBatch(ChangeSource.CODE);
            ConfigManager.refreshAll(batch, false);
            batch.finish();
            return List.of();
        }
    }

    /**
     * @return whether the file gets another value
     */
    @SuppressWarnings("unchecked")
    private static <T> boolean setValue(ValueImpl<T,?> value, Object object){
        ValueLayer layer = targetFile(value).layer();
        T newValue = (T)object, oldValue = value.getLayer(layer);
        // A world's value stays set when it equals the default, so it doesn't change along with the config file
        if(layer == ValueLayer.CONFIG_FILE && value.getType().areEqual(newValue, value.getDefault()))
            newValue = null;
        if(newValue == null ? oldValue == null : oldValue != null && value.getType().areEqual(newValue, oldValue))
            return false;
        value.setLayer(layer, newValue);
        value.getConfig().getFile().markUnsaved(value, layer);
        return true;
    }

    /**
     * The file that decides the value: the open world's when it has its own value, also one that is ignored for now.
     */
    private static FileLayer targetFile(ValueImpl<?,?> value){
        ConfigFile file = value.getConfig().getFile();
        return value.getLayer(ValueLayer.WORLD_FILE) != null || file.hasIgnoredWorldValue(value) ? FileLayer.world(file) : FileLayer.global(file);
    }

    // Checking

    /**
     * @param values the new values, corrected where needed
     */
    private record CheckedEdits(Map<ValueImpl<?,?>,Object> values, List<Refusal> refusals, List<Correction<?>> corrections) {
    }

    private static CheckedEdits check(Map<ValueImpl<?,?>,Object> newValues){
        CheckedEdits edits = new CheckedEdits(new LinkedHashMap<>(), new ArrayList<>(), new ArrayList<>());
        newValues.forEach((value, newValue) -> check(value, newValue, edits));
        if(edits.refusals().isEmpty())
            checkTogether(edits);
        return edits;
    }

    @SuppressWarnings("unchecked")
    private static <T> void check(ValueImpl<T,?> value, Object object, CheckedEdits edits){
        ConfigImpl config = value.getConfig();
        if(config == null || ConfigManager.getConfig(config.getId()) != config || !config.isPresent() || !value.isPresent()){
            edits.refusals().add(new Refusal(value, Reason.NOT_AVAILABLE, Message.translatable("papyrus.edit.not_available", "Not available")));
            return;
        }
        if(value.getLayer(ValueLayer.SERVER) != null){
            edits.refusals().add(new Refusal(value, Reason.SERVER_DECIDES, Message.translatable("papyrus.edit.remote", "Set by the server")));
            return;
        }
        if(value.getSide() == ConfigSide.SERVER && ConfigManager.isClientJoined() && !ConfigManager.isServerRunning()){
            edits.refusals().add(new Refusal(value, Reason.SERVER_DECIDES, Message.translatable("papyrus.edit.server_only", "Set on the server")));
            return;
        }
        if(object == null){
            edits.values().put(value, value.getDefault());
            return;
        }
        T newValue = (T)object;
        Message problem = value.checkRemote(newValue);
        if(problem != null){
            T corrected = value.getType().correct(newValue);
            if(corrected == null || value.checkRemote(corrected) != null){
                edits.refusals().add(new Refusal(value, Reason.INVALID, problem));
                return;
            }
            edits.corrections().add(new Correction<>(value, newValue, corrected, problem));
            newValue = corrected;
        }
        // What the file will hold, so the mod can keep changing a list it passed
        try{
            newValue = value.getType().read(value.getType().write(newValue));
        }catch(RuntimeException e){
            PapyrusCore.LOGGER.error("Value '" + value.getPath() + "' of config '" + config.getId() + "' can't be stored as '" + value.toText(newValue) + "'!", e);
            edits.refusals().add(new Refusal(value, Reason.INVALID, Message.translatable("papyrus.edit.invalid", "Invalid value")));
            return;
        }
        edits.values().put(value, newValue);
    }

    /**
     * Runs the checks over several values that involve a new value, with the config files' values and with the open
     * world's own values over them.
     */
    private static void checkTogether(CheckedEdits edits){
        Values fileValues = new EditedValues(edits.values(), false), worldValues = new EditedValues(edits.values(), true);
        for(ConfigImpl config : ConfigManager.getConfigs()){
            if(!config.isPresent())
                continue;
            for(CrossCheck check : config.getChecks()){
                List<ValueImpl<?,?>> involved = new ArrayList<>();
                for(ConfigValue<?> value : check.involved()){
                    if(value instanceof ValueImpl<?,?> impl && edits.values().containsKey(impl))
                        involved.add(impl);
                }
                if(involved.isEmpty() || check.test(fileValues) && check.test(worldValues))
                    continue;
                for(ValueImpl<?,?> value : involved)
                    edits.refusals().add(new Refusal(value, Reason.CHECK_FAILED, check.message()));
            }
        }
    }

    /**
     * The values as they would be in the files with the new values.
     *
     * @param world whether the open world's own values count
     */
    private record EditedValues(Map<ValueImpl<?,?>,Object> newValues, boolean world) implements Values {

        @Override
        @SuppressWarnings("unchecked")
        public <T> T get(ConfigValue<T> value){
            if(!(value instanceof ValueImpl<T,?> impl))
                return value.get();
            T newValue = (T)this.newValues.get(impl);
            if(newValue != null && (this.world || !targetFile(impl).isWorld()))
                return newValue;
            return this.world ? impl.worldTarget() : impl.fileTarget();
        }
    }

    // Saving

    private static void planSave(){
        lastChange = System.nanoTime();
        if(scheduled)
            return;
        firstChange = lastChange;
        scheduled = true;
        if(timer == null){
            timer = Executors.newSingleThreadScheduledExecutor(task -> createThread(task, "Papyrus config saver"));
            try{
                Runtime.getRuntime().addShutdownHook(new Thread(CodeEdits::saveAtShutdown, "Papyrus config shutdown"));
            }catch(IllegalStateException ignored){
                // The game is closing already; a server still saves everything when it has stopped
            }
        }
        timer.schedule(CodeEdits::onTimer, SAVE_DELAY, TimeUnit.NANOSECONDS);
    }

    private static Thread createThread(Runnable task, String name){
        Thread thread = new Thread(task, name);
        thread.setDaemon(true);
        return thread;
    }

    private static void onTimer(){
        boolean serverSide = false, clientSide = false;
        synchronized(ConfigManager.class){
            if(!scheduled)
                return;
            long now = System.nanoTime();
            long wait = Math.min(lastChange + SAVE_DELAY - now, firstChange + MAX_SAVE_DELAY - now);
            if(wait > 0){
                timer.schedule(CodeEdits::onTimer, wait, TimeUnit.NANOSECONDS);
                return;
            }
            scheduled = false;
            for(ConfigFile file : ConfigManager.getFiles()){
                if(file.hasUnsaved()){
                    boolean server = ConfigManager.isServerSide(file);
                    serverSide |= server;
                    clientSide |= !server;
                }
            }
        }
        if(serverSide)
            ConfigManager.runOnMainThread(true, () -> saveAll(true));
        if(clientSide)
            ConfigManager.runOnMainThread(false, () -> saveAll(false));
    }

    private static void saveAll(boolean serverSide){
        synchronized(ConfigManager.class){
            for(ConfigFile file : ConfigManager.getFiles()){
                if(ConfigManager.isServerSide(file) == serverSide)
                    save(file, true);
            }
        }
    }

    /**
     * Writes every file with unsaved values now. Runs on the main thread.
     */
    public static void saveAll(){
        saveAll(true);
        saveAll(false);
    }

    /**
     * Writes the file and the open world's file when they have unsaved values. When that fails the values stay unsaved,
     * and are written at the next change or when the world or the game closes.
     *
     * @param apply whether changes found in the files on disk are applied, which must be on the main thread
     */
    static void save(ConfigFile file, boolean apply){
        for(FileLayer layer : List.of(FileLayer.global(file), FileLayer.world(file))){
            if(!file.hasUnsaved(layer.layer()))
                continue;
            boolean unreadable;
            if(apply)
                unreadable = ConfigManager.refreshFiles(List.of(file)).contains(layer);
            else
                unreadable = (layer.isWorld() ? file.refreshWorld() : file.refresh()) == ConfigFile.RefreshResult.UNREADABLE;
            // Reading a changed file writes it as well
            if(!file.hasUnsaved(layer.layer()))
                continue;
            try{
                if(unreadable)
                    throw new IOException("The file has mistakes or can't be read");
                layer.writeChecked();
            }catch(IOException | RuntimeException e){
                file.markSaveFailed(layer.layer());
                PapyrusCore.LOGGER.error("Failed to save the values that mod '" + file.getModid() + "' set in config file '" + layer.getName() + "', keeping them until the next save!", e);
            }
        }
    }

    /**
     * The game can close while another thread holds the lock forever, so this doesn't wait for it without end.
     */
    private static void saveAtShutdown(){
        Thread thread = createThread(() -> {
            synchronized(ConfigManager.class){
                for(ConfigFile file : ConfigManager.getFiles())
                    save(file, false);
            }
        }, "Papyrus config shutdown saver");
        thread.start();
        try{
            thread.join(SHUTDOWN_TIMEOUT_MILLIS);
        }catch(InterruptedException e){
            Thread.currentThread().interrupt();
        }
    }
}
