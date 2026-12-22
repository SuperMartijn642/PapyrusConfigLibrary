package com.supermartijn642.papyrus.core.screen.editor;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.editor.EditorContext;
import com.supermartijn642.papyrus.api.type.ValueType;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;

import java.util.List;

/**
 * The context of an editor that sits inside another editor, such as a row of a list or a field of a compound value. It
 * keeps the part's value, invalid text and problems, and tells its owner when they change. Undo groups, the registries and
 * the editable state come from the parent context.
 */
public class ChildContext<E> implements EditorContext<E> {

    private final EditorContext<?> parent;
    private final ValueType<E> type;
    private final Message name;
    private final E defaultValue;
    private final Runnable changed;
    private E value;
    private String invalidText;
    private Object invalidSnapshot;
    private List<Message> problems = List.of();

    public ChildContext(EditorContext<?> parent, ValueType<E> type, Message name, E value, E defaultValue, Runnable changed){
        this.parent = parent;
        this.type = type;
        this.name = name;
        this.value = value;
        this.defaultValue = defaultValue;
        this.changed = changed;
        this.problems = type.validate(value);
    }

    /**
     * Takes a new value without telling the owner: the owner is the one that shows it.
     */
    public void reset(E newValue){
        this.value = newValue;
        this.invalidText = null;
        this.invalidSnapshot = null;
        this.problems = this.type.validate(newValue);
    }

    public boolean isInvalid(){
        return this.invalidText != null;
    }

    /**
     * The part's state as it is now, for an owner that has to show it again after undo or redo.
     */
    public State<E> capture(){
        return new State<>(this.value, this.invalidText, this.invalidSnapshot, this.problems);
    }

    /**
     * Takes a captured state without telling the owner.
     */
    public void restore(State<E> state){
        this.value = state.value();
        this.invalidText = state.invalidText();
        this.invalidSnapshot = state.snapshot();
        this.problems = state.problems();
    }

    /**
     * The value, invalid text, snapshot and problems of a part.
     */
    public record State<E>(E value, String invalidText, Object snapshot, List<Message> problems) {
    }

    @Override
    public ValueType<E> getType(){
        return this.type;
    }

    @Override
    public Message getName(){
        return this.name;
    }

    @Override
    public E getValue(){
        return this.value;
    }

    @Override
    public E getDefault(){
        return this.defaultValue;
    }

    @Override
    public void setValue(E newValue){
        this.reset(newValue);
        this.changed.run();
    }

    @Override
    public void beginGroup(){
        this.parent.beginGroup();
    }

    @Override
    public void endGroup(){
        this.parent.endGroup();
    }

    @Override
    public void setInvalid(String text, List<Message> newProblems){
        this.setInvalid(text, newProblems, null);
    }

    @Override
    public void setInvalid(String text, List<Message> newProblems, Object snapshot){
        this.invalidText = text;
        this.invalidSnapshot = snapshot;
        this.problems = List.copyOf(newProblems);
        this.changed.run();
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

    @Override
    public boolean isEditable(){
        return this.parent.isEditable();
    }

    @Override
    public <R> Registry<R> getRegistry(ResourceKey<? extends Registry<R>> registry){
        return this.parent.getRegistry(registry);
    }

    @Override
    public boolean isWorldLoaded(){
        return this.parent.isWorldLoaded();
    }
}
