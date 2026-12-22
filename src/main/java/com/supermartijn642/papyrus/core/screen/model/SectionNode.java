package com.supermartijn642.papyrus.core.screen.model;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.core.PapyrusCore;
import com.supermartijn642.papyrus.core.config.CategoryImpl;
import com.supermartijn642.papyrus.core.screen.ScreenPlatform;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A category in a tab: its values and subcategories in declaration order. The tab's root has no category of its own
 * when the mod has one config for the tab; with several configs (a 1.1.x mod's or several files) each config is a
 * child of the root.
 */
public final class SectionNode {

    private final SectionNode parent;
    private final CategoryImpl category;
    private final List<SectionNode> children = new ArrayList<>();
    private final List<ValueEdit<?>> values = new ArrayList<>();
    // The name of a config node or the root, which have no category
    private Message ownName;
    private String modid;
    private ScreenPlatform platform;

    SectionNode(SectionNode parent, CategoryImpl category){
        this.parent = parent;
        this.category = category;
    }

    public SectionNode getParent(){
        return this.parent;
    }

    /**
     * The category, or null for the tab's root and config nodes.
     */
    public CategoryImpl getCategory(){
        return this.category;
    }

    /**
     * {@code config.<modid>.<path>}, falling back to the key turned into words.
     */
    public Message getName(){
        if(this.category == null || this.category.getPath().isEmpty())
            return this.ownName;
        return Message.translatable(this.translationKey(), PapyrusCore.displayName(this.category.getKey()));
    }

    /**
     * The translated tooltip, else the category's comment; null for none.
     */
    public Message getDescription(){
        if(this.category == null)
            return null;
        String comment = this.category.getComment();
        String key = this.translationKey() + ".tooltip";
        if(this.platform != null && this.platform.hasTranslation(key))
            return Message.translatable(key, comment == null ? "" : comment);
        return comment == null || comment.isEmpty() ? null : Message.literal(comment);
    }

    String translationKey(){
        return "config." + this.modid + "." + this.category.getPath();
    }

    public List<SectionNode> getChildren(){
        return Collections.unmodifiableList(this.children);
    }

    public List<ValueEdit<?>> getValues(){
        return Collections.unmodifiableList(this.values);
    }

    /**
     * Every value in this section and below, in order.
     */
    public List<ValueEdit<?>> getAllValues(){
        List<ValueEdit<?>> all = new ArrayList<>();
        this.collectValues(all);
        return all;
    }

    private void collectValues(List<ValueEdit<?>> all){
        all.addAll(this.values);
        for(SectionNode child : this.children)
            child.collectValues(all);
    }

    /**
     * Whether the category asked to show as a table ({@code CategoryBuilder.table()}).
     */
    public boolean isTable(){
        return this.category != null && this.category.isTable();
    }

    public boolean isAdvanced(){
        return this.category != null && this.category.isAdvanced();
    }

    /**
     * Values below this section that differ from their defaults, for the outline's counts.
     */
    public int countNotDefault(){
        int count = 0;
        for(ValueEdit<?> edit : this.getAllValues()){
            if(edit.isNotDefault())
                count++;
        }
        return count;
    }

    public int countChanged(){
        int count = 0;
        for(ValueEdit<?> edit : this.getAllValues()){
            if(edit.isChanged())
                count++;
        }
        return count;
    }

    public int countInvalid(){
        int count = 0;
        for(ValueEdit<?> edit : this.getAllValues()){
            if(edit.isInvalid())
                count++;
        }
        return count;
    }

    // Building

    void setOwnName(Message name){
        this.ownName = name;
    }

    void setContext(String modid, ScreenPlatform platform){
        this.modid = modid;
        this.platform = platform;
    }

    void addChild(SectionNode child){
        this.children.add(child);
    }

    void addValue(ValueEdit<?> edit){
        this.values.add(edit);
    }

    boolean isEmpty(){
        return this.values.isEmpty() && this.children.isEmpty();
    }
}
