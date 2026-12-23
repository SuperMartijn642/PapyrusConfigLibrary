package com.supermartijn642.papyrus.core.config;

import com.supermartijn642.papyrus.api.ChangeCause;
import com.supermartijn642.papyrus.api.ChangeListener;
import com.supermartijn642.papyrus.api.ConfigChangeListener;
import com.supermartijn642.papyrus.api.ConfigChanges;
import com.supermartijn642.papyrus.api.ConfigSide;
import com.supermartijn642.papyrus.api.ConfigValue;
import com.supermartijn642.papyrus.api.ReloadAction;
import com.supermartijn642.papyrus.core.PapyrusCore;
import com.supermartijn642.papyrus.core.PapyrusPlatform;
import com.supermartijn642.papyrus.core.remote.RemoteProtocol;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * The changes of one apply: logged, then listeners, reload actions and network updates, each once.
 */
public class ApplyBatch {

    private static final int MAX_LOG_CHARACTERS = 1000;
    /**
     * How many batches that listeners start are run after the one they listened to, so that listeners that keep changing
     * each other's values don't hang the game.
     */
    private static final int MAX_FOLLOWING_BATCHES = 100;
    /**
     * Batches of changes that listeners of the running batch made. Guarded by the lock of {@link ConfigManager}.
     */
    private static final Deque<ApplyBatch> WAITING = new ArrayDeque<>();
    private static boolean running;

    private final ChangeSource source;
    private final String actor;
    private final List<Change<?>> changes = new ArrayList<>();

    public ApplyBatch(ChangeSource source){
        this(source, null);
    }

    /**
     * @param actor who made the changes, for the log; null when it's nobody in particular
     */
    public ApplyBatch(ChangeSource source, String actor){
        this.source = source;
        this.actor = actor;
    }

    public ChangeSource getSource(){
        return this.source;
    }

    public <T> void addChange(ValueImpl<T,?> value, T oldValue, T newValue){
        this.changes.add(new Change<>(value, oldValue, newValue));
    }

    public List<Change<?>> getChanges(){
        return this.changes;
    }

    /**
     * Logs the changes and runs listeners, reload actions and network updates. Runs on the main thread. When a listener
     * changes values, those changes are handled after all listeners got the current ones, so each gets them in order.
     */
    public void finish(){
        if(this.changes.isEmpty())
            return;
        synchronized(ConfigManager.class){
            if(running){
                WAITING.add(this);
                return;
            }
            running = true;
            try{
                this.run();
                int following = 0;
                for(ApplyBatch batch = WAITING.poll(); batch != null; batch = WAITING.poll()){
                    if(++following > MAX_FOLLOWING_BATCHES){
                        PapyrusCore.LOGGER.error("Change listeners keep changing values, not calling them for the last change of config '" + batch.changes.get(0).value().getConfig().getId() + "'!");
                        break;
                    }
                    batch.run();
                }
            }finally{
                WAITING.clear();
                running = false;
            }
        }
    }

    private void run(){
        String origin = this.source.name().toLowerCase(Locale.ROOT) + (this.actor == null ? "" : ", by '" + this.actor + "'");
        for(Change<?> change : this.changes){
            ValueImpl<?,?> value = change.value();
            String text = "Value '" + value.getPath() + "' of config '" + value.getConfig().getId() + "' changed from '" + RemoteProtocol.shorten(value.toText(change.oldValue()), MAX_LOG_CHARACTERS)
                + "' to '" + RemoteProtocol.shorten(value.toText(change.newValue()), MAX_LOG_CHARACTERS) + "' (" + origin + ")!";
            // A slider can change a value every frame; what it ends at is logged when it is saved
            if(this.source == ChangeSource.CODE)
                PapyrusCore.LOGGER.debug(text);
            else
                PapyrusCore.LOGGER.info(text);
        }
        for(Change<?> change : this.changes)
            change.callListeners();
        this.callConfigListeners();

        // Reload actions
        Set<ReloadAction> actions = new LinkedHashSet<>();
        for(Change<?> change : this.changes){
            actions.addAll(change.value().getReloadActions());
            if(change.value().isUsedByDataCondition())
                actions.add(ReloadAction.DATAPACKS);
        }
        PapyrusPlatform platform = PapyrusCore.getPlatform();
        for(ReloadAction action : actions){
            try{
                if(!action.isBuiltIn())
                    action.getAction().run();
                else if(platform != null)
                    platform.runReloadAction(action);
            }catch(Exception e){
                PapyrusCore.LOGGER.error("Reload action '" + action.getId() + "' threw an exception!", e);
            }
        }

        // Network
        if(platform == null)
            return;
        Set<String> syncedConfigs = new LinkedHashSet<>();
        boolean clientValuesChanged = false;
        for(Change<?> change : this.changes){
            ValueImpl<?,?> value = change.value();
            if(value.isSynced() && this.source.sendsSync())
                syncedConfigs.add(value.getConfig().getId());
            if(value.isSentToServer() && value.getSide() == ConfigSide.CLIENT)
                clientValuesChanged = true;
        }
        for(String configId : syncedConfigs){
            try{
                platform.sendSync(configId);
            }catch(Exception e){
                PapyrusCore.LOGGER.error("Failed to send the values of config '" + configId + "' to players!", e);
            }
        }
        if(clientValuesChanged && ConfigManager.isClientJoined()){
            try{
                platform.sendClientValues();
            }catch(Exception e){
                PapyrusCore.LOGGER.error("Failed to send client values to the server!", e);
            }
        }
    }

    /**
     * Calls each builder's config listeners once with the changes of its configs.
     */
    private void callConfigListeners(){
        Map<ConfigListeners,List<ConfigChanges.ValueChange<?>>> changesByListeners = new LinkedHashMap<>();
        for(Change<?> change : this.changes){
            ConfigListeners listeners = change.value().getConfig().getListeners();
            if(!listeners.isEmpty())
                changesByListeners.computeIfAbsent(listeners, l -> new ArrayList<>()).add(change.toValueChange());
        }
        for(Map.Entry<ConfigListeners,List<ConfigChanges.ValueChange<?>>> entry : changesByListeners.entrySet()){
            ConfigChanges changes = new ConfigChangesImpl(this.source.getCause(), entry.getValue());
            for(ConfigChangeListener listener : entry.getKey().get()){
                try{
                    listener.onChange(changes);
                }catch(Exception e){
                    ValueImpl<?,?> value = (ValueImpl<?,?>)entry.getValue().getFirst().value();
                    PapyrusCore.LOGGER.error("A change listener of config '" + value.getConfig().getId() + "' of mod '" + value.getModid() + "' threw an exception!", e);
                }
            }
        }
    }

    private record ConfigChangesImpl(ChangeCause cause, List<ConfigChanges.ValueChange<?>> changeList) implements ConfigChanges {

        private ConfigChangesImpl {
            changeList = List.copyOf(changeList);
        }

        @Override
        public ChangeCause getCause(){
            return this.cause;
        }

        @Override
        public List<ValueChange<?>> getChanges(){
            return this.changeList;
        }

        @Override
        public boolean contains(ConfigValue<?> value){
            return this.get(value) != null;
        }

        @Override
        @SuppressWarnings("unchecked")
        public <T> ValueChange<T> get(ConfigValue<T> value){
            for(ValueChange<?> change : this.changeList){
                if(change.value() == value)
                    return (ValueChange<T>)change;
            }
            return null;
        }
    }

    public record Change<T>(ValueImpl<T,?> value, T oldValue, T newValue) {

        private ConfigChanges.ValueChange<T> toValueChange(){
            return new ConfigChanges.ValueChange<>(this.value, this.oldValue, this.newValue);
        }

        private void callListeners(){
            for(ChangeListener<? super T> listener : this.value.getListeners()){
                try{
                    listener.onChange(this.oldValue, this.newValue);
                }catch(Exception e){
                    PapyrusCore.LOGGER.error("A change listener of value '" + this.value.getPath() + "' of mod '" + this.value.getModid() + "' threw an exception!", e);
                }
            }
        }
    }
}
