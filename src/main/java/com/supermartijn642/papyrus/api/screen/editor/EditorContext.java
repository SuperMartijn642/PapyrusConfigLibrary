package com.supermartijn642.papyrus.api.screen.editor;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.type.ValueType;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;

import java.util.List;

/**
 * What an editor works on: one value as edited in the open screen. Edits go into the screen's edit history (undo and
 * redo) and apply only when the player saves.
 *
 * @param <T> the type of the value
 */
public interface EditorContext<T> {

    ValueType<T> getType();

    /**
     * The value's name, for narration and dialogs.
     */
    Message getName();

    /**
     * The value as currently edited: the last valid value entered.
     */
    T getValue();

    T getDefault();

    /**
     * Enters a new valid value. Each call is one undo step, unless it falls inside {@link #beginGroup()} and
     * {@link #endGroup()}.
     */
    void setValue(T value);

    /**
     * Starts a group of edits that undo as one step: while a slider is dragged, or while a text field has focus.
     */
    void beginGroup();

    void endGroup();

    /**
     * Marks the editor's text as not a valid value: the row shows it in red with the problems, and the screen can't
     * save until it's fixed or undone. A valid {@link #setValue(Object)} clears it.
     */
    void setInvalid(String text, List<Message> problems);

    /**
     * Like {@link #setInvalid(String, List)}, and keeps a snapshot of the editor's own state for the invalid text. After undo
     * and redo the screen shows the invalid text again, and hands the snapshot back through {@link #getInvalidSnapshot()},
     * so editors made of several parts can show each part as it was. The snapshot is only stored, never read by the screen.
     *
     * @param snapshot any object that lets the editor show the invalid text again, or null
     */
    default void setInvalid(String text, List<Message> problems, Object snapshot){
        this.setInvalid(text, problems);
    }

    /**
     * The invalid text entered, or null while the value is valid.
     */
    String getInvalidText();

    /**
     * The snapshot that came with the current invalid text through {@link #setInvalid(String, List, Object)}, or null.
     */
    default Object getInvalidSnapshot(){
        return null;
    }

    /**
     * The problems with the current edit: parse errors, the type's and the value's checks, and checks over several
     * values. Empty when the value is fine.
     */
    List<Message> getProblems();

    /**
     * False when the value can only be looked at, such as a remote server's values or a locked value.
     */
    boolean isEditable();

    /**
     * A registry for pickers, or null when it isn't available: registries that come with a world (biomes,
     * enchantments) and all tags exist only while a world is loaded. Pickers then fall back to text.
     */
    <R> Registry<R> getRegistry(ResourceKey<? extends Registry<R>> registry);

    boolean isWorldLoaded();
}
