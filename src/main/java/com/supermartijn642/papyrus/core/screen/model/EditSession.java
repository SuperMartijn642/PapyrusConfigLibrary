package com.supermartijn642.papyrus.core.screen.model;

import com.supermartijn642.papyrus.api.ApplyTiming;
import com.supermartijn642.papyrus.api.ConfigSide;
import com.supermartijn642.papyrus.api.ConfigValue;
import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.ValueLayer;
import com.supermartijn642.papyrus.api.condition.Condition;
import com.supermartijn642.papyrus.api.condition.Values;
import com.supermartijn642.papyrus.core.PapyrusCore;
import com.supermartijn642.papyrus.core.config.*;
import com.supermartijn642.papyrus.core.remote.RemoteClient;
import com.supermartijn642.papyrus.core.remote.RemoteProtocol.Edit;
import com.supermartijn642.papyrus.core.remote.RemoteProtocol.Response;
import com.supermartijn642.papyrus.core.remote.RemoteProtocol.Status;
import com.supermartijn642.papyrus.core.screen.ScreenPlatform;
import com.supermartijn642.papyrus.core.screen.WorldState;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/**
 * The edits of one open config screen: a {@link ValueEdit} per shown value, grouped into tabs and sections, with one
 * undo history. Nothing changes in the game until {@link #save()}. Pure logic over the core, tested with the core's
 * test platform.
 */
public final class EditSession {

    private final String modid;
    private final WorldState worldState;
    private final ScreenPlatform platform;
    // The server's values when the player may edit those, else null
    private RemoteValues remoteValues;
    private final EditHistory history = new EditHistory();
    private final List<Runnable> listeners = new ArrayList<>();
    // Runs changes of values that don't come from the player
    private Consumer<Runnable> updater = Runnable::run;
    // The edit of each value that shows: the open world's when the value is saved for the world, else the config file's
    private final Map<ValueImpl<?,?>,ValueEdit<?>> edits = new LinkedHashMap<>();
    // The defaults for all worlds, for the values that show the open world's edit
    private final Map<ValueImpl<?,?>,ValueEdit<?>> defaultEdits = new LinkedHashMap<>();
    // Those of both maps
    private final List<ValueEdit<?>> allEdits = new ArrayList<>();
    private final Map<ConfigTab,SectionNode> roots = new EnumMap<>(ConfigTab.class);
    private final SectionNode emptyRoot = new SectionNode(null, null);
    private final Map<ConfigTab,List<ValueEdit<?>>> serverOnly = new EnumMap<>(ConfigTab.class);
    private final List<ConfigImpl> configs = new ArrayList<>();
    // Reads the values that show as edited in this session, others as they would apply
    private final Values values = new EditedValues(false);
    // The same with the defaults for all worlds instead of the open world's own values
    private final Values defaultValues = new EditedValues(true);
    // Checks that threw, so each is logged once
    private final Set<CrossCheck> brokenChecks = new HashSet<>();
    // Edits that share a failing check with a changed edit
    private Set<ValueEdit<?>> blockedByChecks = Set.of();
    // Whether something read a value that only the server knows
    private boolean unknownRead;
    private int batchDepth;
    private boolean changedInBatch;

    private EditSession(String modid, WorldState worldState, ScreenPlatform platform, RemoteValues remoteValues){
        this.modid = modid;
        this.worldState = worldState;
        this.platform = platform;
        this.remoteValues = remoteValues;
        this.emptyRoot.setContext(modid, platform);
        this.emptyRoot.setOwnName(Message.literal(PapyrusCore.modName(modid)));
    }

    /**
     * A session over the mod's present, not hidden values as they are now.
     *
     * @param platform for registries and translations; null in tests that need neither
     */
    public static EditSession create(String modid, WorldState worldState, ScreenPlatform platform){
        return create(modid, worldState, platform, null);
    }

    /**
     * A session that edits the config of the server the player is connected to.
     *
     * @param remoteValues the server's values, or null when the player can't edit those
     */
    public static EditSession create(String modid, WorldState worldState, ScreenPlatform platform, RemoteValues remoteValues){
        EditSession session = new EditSession(modid, worldState, platform, remoteValues);
        session.build();
        session.recompute();
        session.notifyListeners();
        return session;
    }

    /**
     * Reads values as edited in this session, the way the screen shows them.
     */
    public Values getValues(){
        return this.values;
    }

    /**
     * Whether values that a world can set for itself are saved for the open world. That is so for a player's own world and
     * for another player's that is open to them. A dedicated server's values are saved in its config file, as it has one
     * world, and the main menu has no world open.
     */
    public boolean isSavedPerWorld(){
        return this.worldState == WorldState.SINGLEPLAYER || this.remoteValues != null && !this.remoteValues.isDedicated();
    }

    /**
     * Whether the screen shows a value that is saved for the open world.
     */
    public boolean hasWorldValues(){
        return !this.defaultEdits.isEmpty();
    }

    /**
     * Whether the value is saved for the open world. On a dedicated server only when the world has its own value already,
     * since a change in the config file wouldn't do anything then.
     */
    private boolean hasWorldEdit(ValueImpl<?,?> value){
        if(!value.isWorldValue())
            return false;
        if(this.worldState == WorldState.REMOTE){
            RemoteValues.Entry<?> entry = this.remoteValues == null ? null : this.remoteValues.get(value);
            return entry != null && entry.perWorld() && (!this.remoteValues.isDedicated() || entry.worldValue() != null);
        }
        return this.worldState == WorldState.SINGLEPLAYER && value.getConfig().getFile().getWorldFile() != null;
    }

    /**
     * Creates the edits of the value and returns the one that shows.
     */
    private <T> ValueEdit<T> createEdit(ValueImpl<T,?> value, ConfigTab tab){
        ValueEdit<T> edit = new ValueEdit<>(this, value, tab, false, this.remoteValues);
        if(this.hasWorldEdit(value)){
            ValueEdit<T> worldEdit = new ValueEdit<>(this, value, tab, true, this.remoteValues);
            worldEdit.setDefaultEdit(edit);
            this.defaultEdits.put(value, edit);
            this.allEdits.add(worldEdit);
            this.allEdits.add(edit);
            this.edits.put(value, worldEdit);
            return worldEdit;
        }
        this.allEdits.add(edit);
        this.edits.put(value, edit);
        return edit;
    }

    private void build(){
        // The tab's values per config, in registration and declaration order
        Map<ConfigTab,Map<ConfigImpl,List<ValueEdit<?>>>> tabConfigs = new EnumMap<>(ConfigTab.class);
        for(ConfigImpl config : ConfigManager.getConfigs()){
            if(!config.getModid().equals(this.modid) || !config.isPresent())
                continue;
            this.configs.add(config);
            for(ValueImpl<?,?> value : config.getValues()){
                if(!value.isPresent() || value.isHidden())
                    continue;
                ConfigTab tab = value.getSide() == ConfigSide.CLIENT ? ConfigTab.CLIENT : ConfigTab.SERVER;
                ValueEdit<?> edit = this.createEdit(value, tab);
                if(edit.getEditability() == Editability.SERVER_ONLY)
                    this.serverOnly.computeIfAbsent(tab, t -> new ArrayList<>()).add(edit);
                else
                    tabConfigs.computeIfAbsent(tab, t -> new LinkedHashMap<>()).computeIfAbsent(config, c -> new ArrayList<>()).add(edit);
            }
        }
        for(ConfigTab tab : ConfigTab.values()){
            Map<ConfigImpl,List<ValueEdit<?>>> configs = tabConfigs.getOrDefault(tab, Map.of());
            if(configs.isEmpty() && !this.serverOnly.containsKey(tab))
                continue;
            SectionNode root = new SectionNode(null, null);
            root.setContext(this.modid, this.platform);
            root.setOwnName(Message.literal(PapyrusCore.modName(this.modid)));
            if(configs.size() == 1){
                Map.Entry<ConfigImpl,List<ValueEdit<?>>> entry = configs.entrySet().iterator().next();
                this.fill(root, entry.getKey().getRoot(), byCategory(entry.getValue()));
            }else{
                List<String> labels = new ArrayList<>();
                for(ConfigImpl config : configs.keySet())
                    labels.add(configLabel(config).getText());
                for(Map.Entry<ConfigImpl,List<ValueEdit<?>>> entry : configs.entrySet()){
                    ConfigImpl config = entry.getKey();
                    Message label = configLabel(config);
                    // Configs with the same name (a 1.1.x file's sides) also name their side
                    if(labels.indexOf(label.getText()) != labels.lastIndexOf(label.getText()))
                        label = Message.translatable("papyrus.edit.config_side", "%s (%s)", label, sideName(config.getSide()));
                    SectionNode node = new SectionNode(root, null);
                    node.setContext(this.modid, this.platform);
                    node.setOwnName(label);
                    this.fill(node, config.getRoot(), byCategory(entry.getValue()));
                    if(!node.isEmpty())
                        root.addChild(node);
                }
            }
            this.roots.put(tab, root);
        }
        this.checkTranslations();
    }

    private static Map<CategoryImpl,List<ValueEdit<?>>> byCategory(List<ValueEdit<?>> edits){
        Map<CategoryImpl,List<ValueEdit<?>>> map = new HashMap<>();
        for(ValueEdit<?> edit : edits)
            map.computeIfAbsent(edit.getConfigValue().getCategory(), c -> new ArrayList<>()).add(edit);
        return map;
    }

    private void fill(SectionNode node, CategoryImpl category, Map<CategoryImpl,List<ValueEdit<?>>> edits){
        for(ValueEdit<?> edit : edits.getOrDefault(category, List.of()))
            node.addValue(edit);
        for(CategoryImpl childCategory : category.getChildren()){
            SectionNode child = new SectionNode(node, childCategory);
            child.setContext(this.modid, this.platform);
            this.fill(child, childCategory, edits);
            if(!child.isEmpty())
                node.addChild(child);
        }
    }

    private static Message configLabel(ConfigImpl config){
        return config.getName() == null ? sideName(config.getSide()) : Message.literal(PapyrusCore.displayName(config.getName()));
    }

    private static Message sideName(ConfigSide side){
        return switch(side){
            case CLIENT -> Message.translatable("papyrus.edit.side.client", "Client");
            case COMMON -> Message.translatable("papyrus.edit.side.common", "Common");
            case SERVER -> Message.translatable("papyrus.edit.side.server", "Server");
        };
    }

    /**
     * Logs the names and tooltips without a translation, in a development environment.
     */
    private void checkTranslations(){
        if(this.platform == null || !MissingTranslations.isEnabled())
            return;
        for(SectionNode root : this.roots.values())
            this.checkTranslations(root);
        for(List<ValueEdit<?>> edits : this.serverOnly.values()){
            for(ValueEdit<?> edit : edits)
                this.checkTranslations(edit);
        }
    }

    private void checkTranslations(SectionNode node){
        if(node.getCategory() != null){
            MissingTranslations.check(this.platform, node.translationKey(), PapyrusCore.displayName(node.getCategory().getKey()));
            String comment = node.getCategory().getComment();
            if(comment != null && !comment.isEmpty())
                MissingTranslations.check(this.platform, node.translationKey() + ".tooltip", comment);
        }
        for(ValueEdit<?> edit : node.getValues())
            this.checkTranslations(edit);
        for(SectionNode child : node.getChildren())
            this.checkTranslations(child);
    }

    private void checkTranslations(ValueEdit<?> edit){
        ValueImpl<?,?> value = edit.getConfigValue();
        String key = PapyrusCore.translationKey(value);
        MissingTranslations.check(this.platform, key, PapyrusCore.displayName(value));
        String comment = value.getComment();
        if(!value.hasDescription() && comment != null && !comment.isEmpty())
            MissingTranslations.check(this.platform, key + ".tooltip", comment);
    }

    public String getModid(){
        return this.modid;
    }

    public WorldState getWorldState(){
        return this.worldState;
    }

    /**
     * Whether the Server tab edits the config of the server the player is connected to.
     */
    public boolean isRemote(){
        return this.remoteValues != null;
    }

    /**
     * The server's values as it last told them, when some of them are saved in another place than this session has them, so
     * that a new session has to show them. Else null. A dedicated server's world can get its own value or lose it.
     */
    public RemoteValues getMovedValues(){
        if(this.remoteValues == null || !this.remoteValues.isDedicated())
            return null;
        for(ValueEdit<?> edit : this.edits.values()){
            if(edit.isRemote() && edit.isWorld() != edit.isSetOnServer())
                return this.remoteValues;
        }
        return null;
    }

    /**
     * Whether the value is the server's and the server didn't tell it, so that the value this game has says nothing.
     */
    private boolean isUnknown(ValueImpl<?,?> value){
        return this.worldState == WorldState.REMOTE && !value.isSynced() && value.getSide() != ConfigSide.CLIENT
            && (this.remoteValues == null || this.remoteValues.get(value) == null);
    }

    /**
     * Takes over the changes of another session of the same mod, for values that can be edited here, as one undo step.
     */
    public void copyChanges(EditSession other){
        this.beginBatch();
        this.history.beginGroup();
        try{
            for(ValueEdit<?> edit : this.edits.values())
                copyChange(edit, other);
        }finally{
            this.history.endGroup();
            this.endBatch();
        }
    }

    private static <T> void copyChange(ValueEdit<T> edit, EditSession other){
        ValueEdit<T> otherEdit = other.getEdit(edit.getConfigValue());
        if(otherEdit == null || edit.isRemote() != otherEdit.isRemote())
            return;
        // What the player changed is the value that shows, also when that is saved in another place now
        edit.copyFrom(otherEdit);
        if(edit.getDefaultEdit() != null && otherEdit.getDefaultEdit() != null)
            edit.getDefaultEdit().copyFrom(otherEdit.getDefaultEdit());
    }

    public ScreenPlatform getPlatform(){
        return this.platform;
    }

    /**
     * The tabs with at least one value, in order.
     */
    public List<ConfigTab> getTabs(){
        return List.copyOf(this.roots.keySet());
    }

    /**
     * The tab's sections and values; empty for a tab without values, which a mod with only hidden values shows.
     */
    public SectionNode getRoot(ConfigTab tab){
        SectionNode root = this.roots.get(tab);
        return root == null ? this.emptyRoot : root;
    }

    /**
     * The tab's {@link Editability#SERVER_ONLY} values, for the "Set on the server" group; empty unless connected to a
     * remote server.
     */
    public List<ValueEdit<?>> getServerOnly(ConfigTab tab){
        return Collections.unmodifiableList(this.serverOnly.getOrDefault(tab, List.of()));
    }

    /**
     * The edit of the value that shows, or null when the session doesn't show the value.
     */
    @SuppressWarnings("unchecked")
    public <T> ValueEdit<T> getEdit(ValueImpl<T,?> value){
        return (ValueEdit<T>)this.edits.get(value);
    }

    /**
     * The edit of the value in the config file, which can be hidden behind the open world's. Null when the session doesn't
     * show the value.
     */
    @SuppressWarnings("unchecked")
    private <T> ValueEdit<T> getFileEdit(ValueImpl<T,?> value){
        ValueEdit<T> edit = (ValueEdit<T>)this.defaultEdits.get(value);
        return edit == null ? this.getEdit(value) : edit;
    }

    /**
     * The edits that show, one for each value.
     */
    public List<ValueEdit<?>> getEdits(){
        return List.copyOf(this.edits.values());
    }

    /**
     * The changed values that will be saved for all worlds although a world is open. Can have hidden defaults.
     */
    public List<ValueEdit<?>> getChangesForAllWorlds(){
        List<ValueEdit<?>> changes = new ArrayList<>();
        if(!this.isSavedPerWorld())
            return changes;
        for(ValueEdit<?> edit : this.edits.values()){
            ValueEdit<?> fileEdit = this.getFileEdit(edit.getConfigValue());
            if(fileEdit.getTab() == ConfigTab.SERVER && fileEdit.isWritable() && fileEdit.hasOwnChange())
                changes.add(fileEdit);
        }
        return changes;
    }

    /**
     * The open world's own values that differ from the default for all worlds and can become that.
     */
    public List<ValueEdit<?>> getPossibleDefaults(){
        List<ValueEdit<?>> possible = new ArrayList<>();
        if(!this.isSavedPerWorld())
            return possible;
        for(ValueEdit<?> edit : this.edits.values()){
            if(edit.canUseAsDefault())
                possible.add(edit);
        }
        return possible;
    }

    /**
     * Makes the open world's own values also the defaults for all worlds, as one undo step.
     */
    public void useAsDefaults(Collection<ValueEdit<?>> edits){
        this.beginBatch();
        this.history.beginGroup();
        try{
            for(ValueEdit<?> edit : edits)
                edit.useAsDefault();
        }finally{
            this.history.endGroup();
            this.endBatch();
        }
    }

    public EditHistory getHistory(){
        return this.history;
    }

    public boolean canUndo(){
        return this.history.canUndo();
    }

    public boolean canRedo(){
        return this.history.canRedo();
    }

    public void undo(){
        this.beginBatch();
        try{
            this.history.undo();
        }finally{
            this.endBatch();
        }
    }

    public void redo(){
        this.beginBatch();
        try{
            this.history.redo();
        }finally{
            this.endBatch();
        }
    }

    public boolean hasChanges(){
        for(ValueEdit<?> edit : this.edits.values()){
            if(edit.isChanged())
                return true;
        }
        return false;
    }

    public int countChanged(){
        int count = 0;
        for(ValueEdit<?> edit : this.edits.values()){
            if(edit.isChanged())
                count++;
        }
        return count;
    }

    public int countInvalid(){
        int count = 0;
        for(ValueEdit<?> edit : this.edits.values()){
            if(edit.isInvalid())
                count++;
        }
        return count;
    }

    /**
     * Whether Save is enabled: something changed and nothing that the save would write is invalid. The core corrects
     * failing checks when it loads a file, so a value the player didn't touch only blocks saving when a failing check
     * also involves a value they changed. Invalid values that stay untouched are left out of the save, and so are invalid
     * values whose conditions stopped holding, since the player can't edit those.
     */
    public boolean canSave(){
        if(!this.hasChanges())
            return false;
        for(ValueEdit<?> edit : this.allEdits){
            if(edit.isActive() && edit.isInvalid() && (edit.isChanged() || this.blockedByChecks.contains(edit)))
                return false;
        }
        return true;
    }

    /**
     * Sets every editable value below the section to its default, as one undo step.
     */
    public void resetToDefaults(SectionNode section){
        this.beginBatch();
        this.history.beginGroup();
        try{
            for(ValueEdit<?> edit : section.getAllValues())
                edit.resetToDefault();
        }finally{
            this.history.endGroup();
            this.endBatch();
        }
    }

    /**
     * Takes every changed value back to what is saved, as one undo step.
     */
    public void revertAll(){
        this.beginBatch();
        this.history.beginGroup();
        try{
            for(ValueEdit<?> edit : this.edits.values()){
                if(edit.isChanged())
                    edit.revert();
            }
        }finally{
            this.history.endGroup();
            this.endBatch();
        }
    }

    /**
     * Saves every changed value: first those of the server the player is connected to, then through
     * {@code ConfigManager.applyScreenEdits}. When the server doesn't save its values, nothing is saved here either,
     * unless the player may not edit those at all, as trying again wouldn't help then. The session then starts over from
     * the saved values with an empty history. Completes on the client thread.
     */
    public CompletableFuture<SaveResult> save(){
        List<ValueEdit<?>> remote = this.getSavable(true);
        if(remote.isEmpty())
            return this.saveLocal(List.of());
        List<Edit> remoteEdits = new ArrayList<>();
        for(ValueEdit<?> edit : remote){
            edit.markSent();
            remoteEdits.add(edit.toRemoteEdit());
        }
        CompletableFuture<Response> future = RemoteClient.save(this.modid, remoteEdits);
        if(future == null)
            return CompletableFuture.completedFuture(SaveResult.of(RemoteProblem.of(Status.DISCONNECTED)));
        return future.thenCompose(response -> this.finishRemoteSave(remote, response));
    }

    private List<ValueEdit<?>> getSavable(boolean remote){
        List<ValueEdit<?>> savable = new ArrayList<>();
        for(ValueEdit<?> edit : this.allEdits){
            if(edit.isRemote() == remote && edit.isWritable() && edit.hasOwnChange() && !edit.isInvalid())
                savable.add(edit);
        }
        return savable;
    }

    private CompletableFuture<SaveResult> finishRemoteSave(List<ValueEdit<?>> saved, Response response){
        if(response.status() == Status.NOT_ALLOWED || response.status() == Status.DISABLED)
            return this.saveLocal(List.of()).thenApply(result -> result.withRemoteProblem(this.createProblem(response)));
        if(response.status() != Status.OK && response.status() != Status.FAILED)
            return CompletableFuture.completedFuture(SaveResult.of(this.createProblem(response)));
        Set<ValueEdit<?>> written = response.status() == Status.OK ? new HashSet<>(saved) : Set.of();
        RemoteValues values = RemoteValues.of(this.modid, response);
        this.updater.accept(() -> {
            for(ValueEdit<?> edit : this.allEdits)
                edit.updateRemote(values, written.contains(edit));
            this.remoteValues = values.withMissing(this.remoteValues);
            // Saved values can be missing from the answer
            for(ValueEdit<?> edit : this.allEdits){
                if(written.contains(edit))
                    edit.updateValues(this.remoteValues);
            }
            this.history.clear();
            this.recompute();
            this.notifyListeners();
        });
        if(response.status() == Status.FAILED)
            return CompletableFuture.completedFuture(SaveResult.of(this.createProblem(response)));
        List<ValueEdit<?>> serverRestart = new ArrayList<>();
        for(ValueEdit<?> edit : saved){
            if(edit.getPendingValue().isPresent())
                addOnce(serverRestart, edit);
        }
        return this.saveLocal(List.copyOf(serverRestart));
    }

    /**
     * Adds the edit unless the list has the same value's other edit.
     */
    private static void addOnce(List<ValueEdit<?>> edits, ValueEdit<?> edit){
        if(edit.getCounterpart() == null || !edits.contains(edit.getCounterpart()))
            edits.add(edit);
    }

    private RemoteProblem createProblem(Response response){
        List<RemoteProblem.Conflict> conflicts = new ArrayList<>();
        response.conflicts().forEach(conflict -> {
            ValueEdit<?> edit = this.findEdit(conflict.configId(), conflict.path(), conflict.world());
            if(edit != null)
                conflicts.add(new RemoteProblem.Conflict(edit, conflict.world(), conflict.changedBy(), conflict.current()));
        });
        List<RemoteProblem.Refused> refused = new ArrayList<>();
        response.problems().forEach(problem -> {
            ValueEdit<?> edit = this.findEdit(problem.configId(), problem.path(), problem.world());
            if(edit != null)
                refused.add(new RemoteProblem.Refused(edit, problem.text()));
        });
        return new RemoteProblem(response.status(), List.copyOf(conflicts), List.copyOf(refused), response.failedFiles());
    }

    private ValueEdit<?> findEdit(String configId, String path, boolean world){
        ConfigImpl config = ConfigManager.getConfig(configId);
        ValueImpl<?,?> value = config == null ? null : config.getValue(path);
        if(value == null)
            return null;
        ValueEdit<?> edit = world ? this.getEdit(value) : this.getFileEdit(value);
        if(edit == null || edit.isWorld() == world)
            return edit;
        // The server's world can have got its own value after this session was made
        return world && edit.isRemote() && edit.getDefaultEdit() == null ? edit : null;
    }

    /**
     * Settles values that someone else changed on the server meanwhile, after which saving again works.
     *
     * @param keepMine true to save this session's values over theirs, false to take theirs
     */
    public void resolveConflicts(List<RemoteProblem.Conflict> conflicts, boolean keepMine){
        this.updater.accept(() -> {
            for(RemoteProblem.Conflict conflict : conflicts){
                conflict.edit().resolveConflict(conflict.world(), conflict.current(), keepMine);
                conflict.edit().updateValues(this.remoteValues);
            }
            this.history.clear();
            this.recompute();
            this.notifyListeners();
        });
    }

    /**
     * Saves the values of this game's own files.
     *
     * @param serverRestart the values saved before this on the server, that apply after it restarts
     */
    private CompletableFuture<SaveResult> saveLocal(List<ValueEdit<?>> serverRestart){
        List<ValueEdit<?>> saved = this.getSavable(false);
        List<ScreenEdit<?>> screenEdits = new ArrayList<>();
        for(ValueEdit<?> edit : saved){
            edit.markSent();
            screenEdits.add(edit.toScreenEdit());
        }
        return ConfigManager.applyScreenEdits(screenEdits).thenApply(failedFiles -> this.finishSave(saved, failedFiles, serverRestart));
    }

    private SaveResult finishSave(List<ValueEdit<?>> saved, List<FileLayer> failedFiles, List<ValueEdit<?>> serverRestart){
        Set<ValueEdit<?>> written = new LinkedHashSet<>();
        for(ValueEdit<?> edit : saved){
            if(!failedFiles.contains(edit.getFileLayer()))
                written.add(edit);
        }
        // Editors show what is stored now, which can be another value than they had
        this.updater.accept(() -> {
            // Edits that weren't written or were edited since stay as edited; the others start over from what is stored now
            for(ValueEdit<?> edit : this.allEdits)
                edit.restart(written.contains(edit) ? edit.isEditedSinceSent() : edit.hasOwnChange());
            this.history.clear();
            this.recompute();
            this.notifyListeners();
        });
        List<ValueEdit<?>> gameRestart = new ArrayList<>();
        List<ValueEdit<?>> rejoin = new ArrayList<>();
        for(ValueEdit<?> edit : written){
            if(edit.getPendingValue().isEmpty())
                continue;
            ApplyTiming timing = edit.getConfigValue().getTiming();
            if(timing == ApplyTiming.GAME_RESTART)
                addOnce(gameRestart, edit);
            else if(timing == ApplyTiming.REJOIN)
                addOnce(rejoin, edit);
        }
        return new SaveResult(List.copyOf(failedFiles), List.copyOf(gameRestart), List.copyOf(rejoin), serverRestart, null);
    }

    /**
     * Called after any edit, undo, redo or save.
     */
    public void addListener(Runnable listener){
        this.listeners.add(Objects.requireNonNull(listener));
    }

    /**
     * Sets what runs the changes that saves and the server's answers make to values, so that editors can show them.
     */
    public void setUpdater(Consumer<Runnable> updater){
        this.updater = Objects.requireNonNull(updater);
    }

    // Derived state

    private void beginBatch(){
        this.batchDepth++;
    }

    private void endBatch(){
        this.batchDepth--;
        if(this.batchDepth == 0 && this.changedInBatch){
            this.changedInBatch = false;
            this.recompute();
            this.notifyListeners();
        }
    }

    /**
     * After an edit's state changed: updates every edit's active state and problems, then notifies.
     */
    void onChanged(){
        if(this.batchDepth > 0){
            this.changedInBatch = true;
            return;
        }
        this.recompute();
        this.notifyListeners();
    }

    /**
     * Whether the check holds for the values. What this game can't check counts as passed, the server does that.
     */
    private boolean passes(ConfigImpl config, CrossCheck check, Values values){
        this.unknownRead = false;
        try{
            return check.check().test(values) || this.unknownRead;
        }catch(RuntimeException e){
            // Mod code that throws on a half-edited value counts as passed, and is logged once per check
            if(!this.unknownRead && this.brokenChecks.add(check)){
                PapyrusCore.LOGGER.error(
                    "The check '" + check.message().getText() + "' of config '" + config.getId() + "' threw an exception!", e);
            }
            return true;
        }
    }

    /**
     * The edits that show of the values a check involves.
     */
    private List<ValueEdit<?>> getInvolved(CrossCheck check){
        List<ValueEdit<?>> involved = new ArrayList<>();
        for(ConfigValue<?> value : check.involved()){
            ValueEdit<?> edit = value instanceof ValueImpl<?,?> impl ? this.getEdit(impl) : null;
            if(edit != null)
                involved.add(edit);
        }
        return involved;
    }

    private void recompute(){
        // Checks over several values, per involved value
        Map<ValueEdit<?>,List<Message>> checkProblems = new HashMap<>();
        Set<ValueEdit<?>> blocked = new HashSet<>();
        for(ConfigImpl config : this.configs){
            for(CrossCheck check : config.getChecks()){
                List<ValueEdit<?>> involved = this.getInvolved(check);
                if(!this.passes(config, check, this.values)){
                    addFailure(check.message(), involved, checkProblems);
                    // A default that the world follows has the same problem
                    addFailure(check.message(), involved.stream().filter(edit -> !edit.isSetForWorld()).map(ValueEdit::getDefaultEdit).filter(Objects::nonNull).toList(), checkProblems);
                    // A failing check only blocks saving when the player changed one of its values
                    if(involved.stream().anyMatch(ValueEdit::isChanged))
                        blocked.addAll(involved);
                }
                // The defaults for all worlds don't show, so their problems only do when the player changed one of them
                if(involved.stream().noneMatch(ValueEdit::isSetForWorld))
                    continue;
                List<ValueEdit<?>> defaults = new ArrayList<>();
                for(ValueEdit<?> edit : involved)
                    defaults.add(this.getFileEdit(edit.getConfigValue()));
                if(defaults.stream().anyMatch(ValueEdit::hasOwnChange) && !this.passes(config, check, this.defaultValues)){
                    Message message = Message.translatable("papyrus.edit.with_defaults", "With the defaults for all worlds: %s", check.message());
                    Set<ValueEdit<?>> failing = new LinkedHashSet<>(involved);
                    failing.addAll(defaults);
                    // Once is enough for a value that has the problem in this world too
                    failing.removeIf(edit -> checkProblems.getOrDefault(edit, List.of()).contains(check.message()));
                    addFailure(message, failing, checkProblems);
                    blocked.addAll(involved);
                    blocked.addAll(defaults);
                }
            }
        }
        this.blockedByChecks = blocked;
        for(ValueEdit<?> edit : this.allEdits){
            ValueImpl<?,?> value = edit.getConfigValue();
            Values values = edit.isHiddenDefault() ? this.defaultValues : this.values;
            boolean active = true;
            Message reason = null;
            for(Condition condition : value.getAllConditions()){
                this.unknownRead = false;
                try{
                    if(condition.test(values) || this.unknownRead)
                        continue;
                    active = false;
                    reason = condition.getReason(values);
                }catch(RuntimeException e){
                    // The core logs conditions that throw when it applies values
                    continue;
                }
                break;
            }
            // A condition whose reason is missing or throws still says why
            if(!active && reason == null)
                reason = Message.translatable("papyrus.condition.not", "Not available with the current settings");
            List<Message> problems;
            if(edit.isWritable()){
                problems = new ArrayList<>(edit.ownProblems());
                // Only the value's own problems while the editor holds invalid text
                if(edit.getInvalidText() == null)
                    problems.addAll(checkProblems.getOrDefault(edit, List.of()));
                problems = List.copyOf(problems);
            }else
                problems = List.of();
            edit.setDerived(active, reason, problems);
            edit.checkCounterpart();
        }
    }

    private static void addFailure(Message message, Collection<? extends ValueEdit<?>> edits, Map<ValueEdit<?>,List<Message>> problems){
        for(ValueEdit<?> edit : edits)
            problems.computeIfAbsent(edit, e -> new ArrayList<>()).add(message);
    }

    private void notifyListeners(){
        for(ValueEdit<?> edit : this.allEdits)
            edit.notifyIfDirty();
        for(Runnable listener : List.copyOf(this.listeners))
            listener.run();
    }

    /**
     * Reads values as edited in this session: those that show, or the defaults for all worlds.
     */
    private final class EditedValues implements Values {

        private final boolean defaults;

        private EditedValues(boolean defaults){
            this.defaults = defaults;
        }

        @Override
        public <V> V get(ConfigValue<V> value){
            if(!(value instanceof ValueImpl<V,?> impl))
                return value.get();
            if(EditSession.this.isUnknown(impl))
                EditSession.this.unknownRead = true;
            ValueEdit<V> edit = this.defaults ? EditSession.this.getFileEdit(impl) : EditSession.this.getEdit(impl);
            if(edit != null)
                return edit.getValue();
            return this.defaults && impl.getLayer(ValueLayer.WORLD_FILE) != null ? impl.fileTarget() : impl.target();
        }
    }
}
