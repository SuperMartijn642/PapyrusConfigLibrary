package com.supermartijn642.papyrus.core.screen.model;

import com.supermartijn642.papyrus.api.ApplyTiming;
import com.supermartijn642.papyrus.api.ConfigSide;
import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.ValueLayer;
import com.supermartijn642.papyrus.api.screen.editor.EditorContext;
import com.supermartijn642.papyrus.api.type.InvalidValueException;
import com.supermartijn642.papyrus.api.type.ValueType;
import com.supermartijn642.papyrus.core.PapyrusCore;
import com.supermartijn642.papyrus.core.config.FileLayer;
import com.supermartijn642.papyrus.core.config.ScreenEdit;
import com.supermartijn642.papyrus.core.config.ValueImpl;
import com.supermartijn642.papyrus.core.remote.RemoteEditing;
import com.supermartijn642.papyrus.core.remote.RemoteProtocol.Edit;
import com.supermartijn642.papyrus.core.screen.ScreenPlatform;
import com.supermartijn642.papyrus.core.screen.WorldState;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * One value as edited in an {@link EditSession}: the stored value it started from, the edited value, an invalid text
 * when the editor holds one, and the problems. The value's editor works on it through {@link EditorContext}.
 * <p>
 * A value that is saved for the open world has a second edit behind it, of the default for all worlds in the config file.
 * The world's edit is the one that shows. Its stored and edited values are null while the world follows that default.
 */
public final class ValueEdit<T> implements EditorContext<T> {

    private final EditSession session;
    private final ValueImpl<T,?> value;
    private final ConfigTab tab;
    private final boolean world;
    private final Editability editability;
    // For a world's edit the one of the default for all worlds, for that one the world's; null for values with one edit
    private ValueEdit<T> counterpart;
    private final List<Runnable> listeners = new ArrayList<>();

    // What the server has, when the value is edited on the server the player is connected to
    private RemoteValues.Entry<T> remote;
    private T stored;
    private T edited;
    // The value that is being saved
    private T sent;
    private String invalidText;
    private List<Message> invalidProblems = List.of();
    // What the editor needs to show the invalid text again after undo and redo
    private Object invalidSnapshot;

    // Derived from the whole session after each change
    private boolean active = true;
    private Message inactiveReason;
    private List<Message> problems = List.of();
    // What the counterpart had at the last change
    private T seenCounterpart;
    // Whether listeners must hear about a change since the last notification
    private boolean dirty;

    /**
     * @param world        whether this edits the open world's own value
     * @param remoteValues the server's values, or null when the player can't edit those
     */
    ValueEdit(EditSession session, ValueImpl<T,?> value, ConfigTab tab, boolean world, RemoteValues remoteValues){
        this.session = session;
        this.value = value;
        this.tab = tab;
        this.world = world;
        this.remote = remoteValues == null ? null : remoteValues.get(value);
        this.editability = editability(value, session.getWorldState(), remoteValues);
        this.stored = this.readStored();
        this.edited = this.stored;
    }

    static Editability editability(ValueImpl<?,?> value, WorldState worldState, RemoteValues remoteValues){
        if(worldState == WorldState.REMOTE && (remoteValues == null || remoteValues.get(value) == null)){
            if(value.isSynced())
                return Editability.REMOTE;
            // The tab shows the server's values, not this client's own
            if(value.getSide() != ConfigSide.CLIENT)
                return Editability.SERVER_ONLY;
        }
        return value.isLocked() ? Editability.LOCKED : Editability.EDITABLE;
    }

    /**
     * The value from the config file for editable values, the server's for remote values. For the world's edit the world's
     * own value, or null when it has none.
     */
    private T readStored(){
        if(this.isWorld())
            return this.remote == null ? this.value.getLayer(ValueLayer.WORLD_FILE) : this.remote.worldValue();
        if(this.remote != null)
            return this.remote.stored();
        return this.editability == Editability.REMOTE || this.editability == Editability.SERVER_ONLY ? this.value.rawTarget() : this.value.fileTarget();
    }

    /**
     * Whether both are the same value, or both are missing.
     */
    private boolean areEqual(T first, T second){
        return first == null || second == null ? first == second : this.getType().areEqual(first, second);
    }

    public EditSession getSession(){
        return this.session;
    }

    public ValueImpl<T,?> getConfigValue(){
        return this.value;
    }

    public ConfigTab getTab(){
        return this.tab;
    }

    /**
     * Whether this edits the open world's own value instead of the one in the config file.
     */
    public boolean isWorld(){
        return this.world;
    }

    /**
     * For an edit of the open world's own value, whether the world has one. Otherwise it follows the default for all
     * worlds.
     */
    public boolean isSetForWorld(){
        return this.isWorld() && this.edited != null;
    }

    /**
     * Whether this edits the default for all worlds, while the screen shows the open world's own value.
     */
    public boolean isHiddenDefault(){
        return !this.world && this.counterpart != null;
    }

    /**
     * For an edit of the open world's own value, the edit of the default for all worlds; else null.
     */
    public ValueEdit<T> getDefaultEdit(){
        return this.world ? this.counterpart : null;
    }

    /**
     * The edit of the same value for the world or for all worlds, whichever this one isn't; null when there is only one.
     */
    ValueEdit<T> getCounterpart(){
        return this.counterpart;
    }

    /**
     * Whether the value is saved for all worlds although a world is open, so that the player should know.
     */
    public boolean isForAllWorlds(){
        return !this.world && this.tab == ConfigTab.SERVER && this.session.isSavedPerWorld() && this.editability != Editability.SERVER_ONLY;
    }

    /**
     * What the value is saved in.
     */
    FileLayer getFileLayer(){
        return new FileLayer(this.value.getConfig().getFile(), this.isWorld() ? ValueLayer.WORLD_FILE : ValueLayer.CONFIG_FILE);
    }

    /**
     * Whether this edits the config of the server the player is connected to.
     */
    public boolean isRemote(){
        return this.remote != null;
    }

    /**
     * Whether the server the player is connected to sent this synced value. Servers without Papyrus or the mod don't.
     */
    public boolean isSentByServer(){
        return this.value.getLayer(ValueLayer.SERVER) != null;
    }

    /**
     * The translated name key {@code config.<modid>.<path>}, falling back to the key turned into words.
     */
    @Override
    public Message getName(){
        return Message.translatable(PapyrusCore.translationKey(this.value), PapyrusCore.displayName(this.value));
    }

    /**
     * The value's description function for the edited values, else the translated description
     * {@code config.<modid>.<path>.tooltip}, else its comment; null for none.
     */
    public Message getDescription(){
        try{
            Message description = this.value.getDescription(this.getValue(), this.session.getValues());
            if(description != null)
                return description;
        }catch(RuntimeException e){
            PapyrusCore.LOGGER.error("The description of value '" + this.value.getPath() + "' of mod '" + this.value.getModid() + "' threw an exception!", e);
        }
        ScreenPlatform platform = this.session.getPlatform();
        String key = PapyrusCore.translationKey(this.value) + ".tooltip";
        String comment = this.value.getComment();
        if(platform != null && platform.hasTranslation(key))
            return Message.translatable(key, comment == null ? "" : comment);
        return comment == null || comment.isEmpty() ? null : Message.literal(comment);
    }

    /**
     * The value the screen started from: the current value, or for a REMOTE value the server's.
     */
    public T getStoredValue(){
        return this.stored == null && this.isWorld() ? this.counterpart.stored : this.stored;
    }

    /**
     * A value saved earlier that waits for a restart or rejoin, shown as a marker. Nothing waits in the config file when
     * the open world has its own value.
     */
    public Optional<T> getPendingValue(){
        if(!this.isWorld() && this.counterpart != null && this.counterpart.stored != null)
            return Optional.empty();
        return this.remote == null ? this.value.getPending() : Optional.ofNullable(this.remote.pending());
    }

    /**
     * Whether the value has changes that aren't saved, for the open world's value also those of the default behind it.
     */
    public boolean isChanged(){
        return this.hasOwnChange() || this.world && this.counterpart.hasOwnChange();
    }

    /**
     * Whether the edited value differs from the stored value, or the editor holds invalid text.
     */
    boolean hasOwnChange(){
        return this.invalidText != null || !this.areEqual(this.edited, this.stored);
    }

    /**
     * Whether the edited value differs from the default, which the counts use. The open world's value is compared to the
     * default for all worlds.
     */
    public boolean isNotDefault(){
        if(this.isWorld() && !this.isSetForWorld())
            return false;
        return this.editability != Editability.SERVER_ONLY && !this.getType().areEqual(this.edited, this.getDefault());
    }

    public boolean isInvalid(){
        return !this.problems.isEmpty();
    }

    /**
     * Whether the value's conditions hold with the session's edited values; inactive values show dimmed and can't be
     * edited until their conditions hold again.
     */
    public boolean isActive(){
        return this.active;
    }

    /**
     * Why the value isn't active: the reason of the first condition that fails, or null.
     */
    public Message getInactiveReason(){
        return this.inactiveReason;
    }

    public Editability getEditability(){
        return this.editability;
    }

    /**
     * Sets the edited value back to the stored value, as one undo step, for the open world's value also the default behind
     * it. Also when the value's conditions don't hold, since a change made while they did would be saved.
     */
    public void revert(){
        if(!this.isWritable())
            return;
        this.beginGroup();
        this.push(this.stored, null, List.of(), null);
        if(this.world)
            this.counterpart.push(this.counterpart.stored, null, List.of(), null);
        this.endGroup();
    }

    /**
     * Sets the edited value to the default, as one undo step. The open world then follows the default for all worlds
     * again, also when the value's conditions don't hold: the world's own value would count again with them.
     */
    public void resetToDefault(){
        if(!this.isWorld())
            this.change(this.getDefault(), null, List.of());
        else if(this.isWritable())
            this.push(null, null, List.of(), null);
    }

    /**
     * Whether {@link #resetToDefault()} changes something. The open world's own value can also be reset when it's the same as
     * the default, so that it follows the default again.
     */
    public boolean isResettable(){
        return this.isWorld() ? this.isSetForWorld() && this.isWritable() : this.isNotDefault() && this.isEditable();
    }

    /**
     * Whether {@link #useAsDefault()} changes the default for all worlds. A failing check over several values doesn't
     * matter, as the default of another one of them can be what solves it.
     */
    public boolean canUseAsDefault(){
        return this.isSetForWorld() && this.isWritable() && this.ownProblems().isEmpty() && this.invalidText == null && !this.areEqual(this.edited, this.counterpart.edited);
    }

    /**
     * Makes the open world's own value also the default for all worlds. The world keeps its own value.
     */
    void useAsDefault(){
        if(this.canUseAsDefault())
            this.counterpart.push(this.edited, null, List.of(), null);
    }

    /**
     * Called after the edited value, the invalid text or the problems changed, including by undo and redo and by edits
     * of other values that change this one's active state or checks.
     */
    public void addListener(Runnable listener){
        this.listeners.add(Objects.requireNonNull(listener));
    }

    @Override
    public ValueType<T> getType(){
        return this.value.getType();
    }

    @Override
    public T getValue(){
        return this.edited == null && this.isWorld() ? this.counterpart.getValue() : this.edited;
    }

    /**
     * The default; for the open world's value that is the default for all worlds as edited.
     */
    @Override
    public T getDefault(){
        if(this.isWorld())
            return this.counterpart.getValue();
        return this.remote == null ? this.value.getDefault() : this.remote.defaultValue();
    }

    @Override
    public void setValue(T value){
        if(value == null)
            return;
        // Entering what the world has already as the default doesn't give it its own value
        if(this.isWorld() && this.edited == null && this.areEqual(value, this.getDefault()))
            value = null;
        this.change(value, null, List.of());
    }

    @Override
    public void beginGroup(){
        this.session.getHistory().beginGroup();
    }

    @Override
    public void endGroup(){
        this.session.getHistory().endGroup();
    }

    @Override
    public void setInvalid(String text, List<Message> problems){
        this.setInvalid(text, problems, null);
    }

    @Override
    public void setInvalid(String text, List<Message> problems, Object snapshot){
        if(text == null){
            this.change(this.edited, null, List.of(), null);
            return;
        }
        List<Message> list = problems == null || problems.isEmpty() ? List.of(Message.translatable("papyrus.edit.invalid", "Invalid value")) : List.copyOf(problems);
        this.change(this.edited, text, list, snapshot);
    }

    @Override
    public String getInvalidText(){
        return this.invalidText;
    }

    @Override
    public Object getInvalidSnapshot(){
        return this.invalidSnapshot;
    }

    @Override
    public List<Message> getProblems(){
        return this.problems;
    }

    /**
     * Whether the player can change the value now: it is {@link Editability#EDITABLE} and its conditions hold.
     */
    @Override
    public boolean isEditable(){
        return this.isWritable() && this.active;
    }

    /**
     * Whether the screen may write the value at all, whatever its conditions: changes made while it was active still
     * save after it became inactive.
     */
    public boolean isWritable(){
        return this.editability == Editability.EDITABLE;
    }

    @Override
    public <R> Registry<R> getRegistry(ResourceKey<? extends Registry<R>> registry){
        ScreenPlatform platform = this.session.getPlatform();
        return platform == null ? null : platform.getRegistry(registry);
    }

    @Override
    public boolean isWorldLoaded(){
        return this.session.getWorldState() != WorldState.NONE;
    }

    // Session internals

    /**
     * Sets the edit's state as one undo step, when it is editable and the state differs.
     */
    private void change(T newValue, String newInvalidText, List<Message> newInvalidProblems){
        this.change(newValue, newInvalidText, newInvalidProblems, null);
    }

    private void change(T newValue, String newInvalidText, List<Message> newInvalidProblems, Object newSnapshot){
        if(this.isEditable())
            this.push(newValue, newInvalidText, newInvalidProblems, newSnapshot);
    }

    private void push(T newValue, String newInvalidText, List<Message> newInvalidProblems, Object newSnapshot){
        State<T> before = new State<>(this.edited, this.invalidText, this.invalidProblems, this.invalidSnapshot);
        State<T> after = new State<>(newValue, newInvalidText, newInvalidText == null ? List.of() : newInvalidProblems,
            newInvalidText == null ? null : newSnapshot);
        if(this.isSameState(before, after)){
            // The same text can come with a newer snapshot, which doesn't make an undo step
            this.invalidSnapshot = after.snapshot();
            return;
        }
        this.session.getHistory().push(new ValueStep<>(this, before, after));
        this.apply(after);
    }

    private boolean isSameState(State<T> a, State<T> b){
        return this.areEqual(a.value(), b.value()) && Objects.equals(a.invalidText(), b.invalidText()) && a.invalidProblems().equals(b.invalidProblems());
    }

    private void apply(State<T> state){
        this.edited = state.value();
        this.invalidText = state.invalidText();
        this.invalidProblems = state.invalidProblems();
        this.invalidSnapshot = state.snapshot();
        this.dirty = true;
        this.session.onChanged();
    }

    /**
     * Connects a world's edit to that of the default for all worlds.
     */
    void setDefaultEdit(ValueEdit<T> defaultEdit){
        this.counterpart = defaultEdit;
        defaultEdit.counterpart = this;
    }

    /**
     * Marks the open world's edit for notification when the default behind it changed, since it shows that one's value too.
     */
    void checkCounterpart(){
        if(!this.world)
            return;
        T current = this.counterpart.edited;
        if(!this.areEqual(current, this.seenCounterpart))
            this.dirty = true;
        this.seenCounterpart = current;
    }

    /**
     * The value to save, for a changed valid edit.
     */
    ScreenEdit<T> toScreenEdit(){
        return new ScreenEdit<>(this.value, this.getFileLayer().layer(), this.edited);
    }

    /**
     * The value to save on the server, for a changed valid edit.
     */
    Edit toRemoteEdit(){
        boolean world = this.isSavedInWorld();
        return new Edit(this.value.getConfig().getId(), this.value.getPath(), world, !world && this.counterpart != null,
            world ? this.remote.worldBase() : this.remote.base(), this.encode(this.edited));
    }

    /**
     * Whether the server saves the edit for its world. Also so for an edit of the config file when the world got its own
     * value meanwhile, until a new session has an edit for that.
     */
    private boolean isSavedInWorld(){
        return this.isWorld() || this.counterpart == null && this.isSetOnServer();
    }

    private byte[] encode(T object){
        return object == null ? null : RemoteEditing.encode(this.value, object);
    }

    /**
     * Remembers the edited value as the one being saved, since the player can go on editing until that is done.
     */
    void markSent(){
        this.sent = this.edited;
    }

    /**
     * Whether the player edited the value again after {@link #markSent()}, which includes undoing the edit.
     */
    boolean isEditedSinceSent(){
        return this.invalidText != null || !this.areEqual(this.edited, this.sent);
    }

    /**
     * Takes over what the server has after it answered a save. The edit stays when the player went on editing meanwhile.
     *
     * @param values the server's values; not every value has to fit in the answer
     * @param saved  whether the server saved the value that was sent
     */
    void updateRemote(RemoteValues values, boolean saved){
        if(this.remote == null)
            return;
        RemoteValues.Entry<T> entry = values.get(this.value);
        if(entry == null){
            if(!saved)
                return;
            boolean restart = this.value.getTiming() != ApplyTiming.LIVE;
            entry = this.isSavedInWorld() ? this.remote.withSavedWorld(this.sent, this.encode(this.sent), restart)
                : this.remote.withSaved(this.sent, this.encode(this.sent), restart);
        }
        boolean keep = saved ? this.isEditedSinceSent() : this.hasOwnChange();
        this.remote = entry;
        this.restart(keep);
    }

    /**
     * Starts over from a value that someone else gave the server's config meanwhile.
     *
     * @param world    whether that is the world's own value
     * @param current  the server's value now, as it sent it; null when its world has no value of its own anymore
     * @param keepMine whether the edit stays, to be saved over it
     */
    void resolveConflict(boolean world, byte[] current, boolean keepMine){
        if(this.remote == null)
            return;
        T stored = world ? this.remote.worldValue() : this.remote.stored();
        try{
            stored = current == null ? null : RemoteEditing.decode(this.value, current);
        }catch(InvalidValueException e){
            PapyrusCore.LOGGER.warn("Could not read the server's value of '" + this.value.getPath() + "' of config '" + this.value.getConfig().getId() + "': " + e.getReason().getText() + "!");
        }
        this.remote = world ? this.remote.withWorld(stored, current) : this.remote.withStored(stored, current);
        this.restart(keepMine);
    }

    /**
     * Puts what this edit knows of the server's value in the given values.
     */
    void updateValues(RemoteValues values){
        if(this.remote == null)
            return;
        values.update(this.value, this.remote, this.isWorld());
        // Only one of a value's two edits knows about the world
        if(!this.isWorld() && this.counterpart == null)
            values.update(this.value, this.remote, true);
    }

    /**
     * Whether the server's world has its own value, by what the server last told.
     */
    boolean isSetOnServer(){
        return this.remote != null && this.remote.worldValue() != null;
    }

    /**
     * Takes over the changes of the same value's edit in another session. Either can be the open world's.
     */
    void copyFrom(ValueEdit<T> other){
        if(!this.isWritable() || !other.hasOwnChange())
            return;
        // Following the default is something only a world can do
        T newValue = other.edited == null && !this.world ? this.edited : other.edited;
        this.push(newValue, other.invalidText, other.invalidProblems, other.invalidSnapshot);
    }

    /**
     * Starts over from the stored value after a save.
     *
     * @param keep whether the edit wasn't saved and stays as edited
     */
    void restart(boolean keep){
        this.stored = this.readStored();
        if(!keep){
            this.edited = this.stored;
            this.invalidText = null;
            this.invalidProblems = List.of();
            this.invalidSnapshot = null;
        }
        this.dirty = true;
    }

    /**
     * The value's own problems: those of the invalid text, else the type's and the value's checks of the edited value.
     */
    List<Message> ownProblems(){
        if(this.invalidText != null)
            return this.invalidProblems;
        return this.edited == null ? List.of() : this.value.validateValue(this.edited);
    }

    /**
     * Stores the derived state; marks the edit for notification when it changed.
     */
    void setDerived(boolean active, Message inactiveReason, List<Message> problems){
        if(active != this.active || !Objects.equals(inactiveReason, this.inactiveReason) || !problems.equals(this.problems))
            this.dirty = true;
        this.active = active;
        this.inactiveReason = inactiveReason;
        this.problems = problems;
    }

    /**
     * Runs the listeners when something changed since the last call.
     */
    void notifyIfDirty(){
        if(!this.dirty)
            return;
        this.dirty = false;
        for(Runnable listener : List.copyOf(this.listeners))
            listener.run();
    }

    private record State<T>(T value, String invalidText, List<Message> invalidProblems, Object snapshot) {
    }

    private record ValueStep<T>(ValueEdit<T> edit, State<T> before, State<T> after) implements EditHistory.Step {

        @Override
        public void undo(){
            this.edit.apply(this.before);
        }

        @Override
        public void redo(){
            this.edit.apply(this.after);
        }
    }
}
