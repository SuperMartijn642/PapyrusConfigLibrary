package com.supermartijn642.papyrus.core.config;

import com.supermartijn642.papyrus.api.ConfigSide;
import com.supermartijn642.papyrus.api.ConfigValue;
import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.builder.CategoryBuilder;
import com.supermartijn642.papyrus.api.condition.Condition;
import com.supermartijn642.papyrus.api.condition.Values;
import com.supermartijn642.papyrus.api.screen.preview.PreviewContext;
import com.supermartijn642.papyrus.api.screen.preview.PreviewFactory;
import net.minecraft.world.item.ItemStack;

import java.util.*;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * A category of a config and its settings. The root category has an empty key and path.
 */
public class CategoryImpl implements CategoryBuilder {

    private final String modid;
    private final String key;
    private final CategoryImpl parent;
    private final String path;
    private final String[] pathParts;
    private final Map<String,CategoryImpl> children = new LinkedHashMap<>();
    private final Set<String> valueKeys = new HashSet<>();
    private final List<Condition> conditions = new ArrayList<>();
    private final List<CrossCheck> checks = new ArrayList<>();
    private String comment;
    private ConfigSide side;
    private boolean perWorld, hidden, advanced, dontSync, table;
    private PreviewFactory<PreviewContext> preview;
    private Supplier<ItemStack> icon;
    private boolean frozen;

    public CategoryImpl(String modid, String key, CategoryImpl parent){
        this.modid = modid;
        this.key = key;
        this.parent = parent;
        this.path = parent == null ? "" : parent.path.isEmpty() ? key : parent.path + "." + key;
        this.pathParts = this.path.isEmpty() ? new String[0] : this.path.split("\\.");
    }

    /**
     * The existing subcategory with the key, or a new one. Pushing a category again adds to it.
     */
    public CategoryImpl child(String key){
        this.checkNotFrozen();
        if(this.valueKeys.contains(key))
            throw new IllegalArgumentException("Category '" + this.childPath(key) + "' of mod '" + this.modid + "' has the same key as a value!");
        return this.children.computeIfAbsent(key, k -> new CategoryImpl(this.modid, k, this));
    }

    /**
     * Claims a value key, throwing when the key is taken by a value or a category.
     */
    public void addValueKey(String key){
        this.checkNotFrozen();
        if(key == null || key.isEmpty())
            throw new IllegalArgumentException("Value keys of mod '" + this.modid + "' must not be empty!");
        if(key.contains("."))
            throw new IllegalArgumentException("Value key '" + key + "' of mod '" + this.modid + "' must not contain dots!");
        if(this.valueKeys.contains(key))
            throw new IllegalArgumentException("Config of mod '" + this.modid + "' already has a value '" + this.childPath(key) + "'!");
        if(this.children.containsKey(key))
            throw new IllegalArgumentException("Value '" + this.childPath(key) + "' of mod '" + this.modid + "' has the same key as a category!");
        this.valueKeys.add(key);
    }

    public String childPath(String key){
        return this.path.isEmpty() ? key : this.path + "." + key;
    }

    public void freeze(){
        this.frozen = true;
        for(CategoryImpl child : this.children.values())
            child.freeze();
    }

    private void checkNotFrozen(){
        if(this.frozen)
            throw new IllegalStateException("Category '" + this.path + "' of mod '" + this.modid + "' can't be changed after its config is built!");
    }

    @Override
    public CategoryBuilder comment(String comment){
        this.checkNotFrozen();
        this.comment = comment;
        return this;
    }

    @Override
    public CategoryBuilder side(ConfigSide side){
        this.checkNotFrozen();
        this.side = side;
        return this;
    }

    @Override
    public CategoryBuilder condition(Condition condition){
        this.checkNotFrozen();
        this.conditions.add(Objects.requireNonNull(condition));
        return this;
    }

    @Override
    public CategoryBuilder perWorld(){
        this.checkNotFrozen();
        this.perWorld = true;
        return this;
    }

    @Override
    public CategoryBuilder hidden(){
        this.checkNotFrozen();
        this.hidden = true;
        return this;
    }

    @Override
    public CategoryBuilder advanced(){
        this.checkNotFrozen();
        this.advanced = true;
        return this;
    }

    @Override
    public CategoryBuilder dontSync(){
        this.checkNotFrozen();
        this.dontSync = true;
        return this;
    }

    @Override
    public CategoryBuilder table(){
        this.checkNotFrozen();
        this.table = true;
        return this;
    }

    @Override
    public CategoryBuilder preview(PreviewFactory<PreviewContext> preview){
        this.checkNotFrozen();
        this.preview = Objects.requireNonNull(preview);
        return this;
    }

    @Override
    public CategoryBuilder iconStack(Supplier<ItemStack> icon){
        this.checkNotFrozen();
        this.icon = Objects.requireNonNull(icon);
        return this;
    }

    @Override
    public CategoryBuilder check(Predicate<Values> check, Message message, ConfigValue<?>... involved){
        this.checkNotFrozen();
        this.checks.add(new CrossCheck(check, message, List.of(involved)));
        return this;
    }

    public String getKey(){
        return this.key;
    }

    public CategoryImpl getParent(){
        return this.parent;
    }

    public String getPath(){
        return this.path;
    }

    public String[] getPathParts(){
        return this.pathParts.clone();
    }

    public String getComment(){
        return this.comment;
    }

    public Collection<CategoryImpl> getChildren(){
        return Collections.unmodifiableCollection(this.children.values());
    }

    public List<Condition> getConditions(){
        return Collections.unmodifiableList(this.conditions);
    }

    public List<CrossCheck> getChecks(){
        return Collections.unmodifiableList(this.checks);
    }

    /**
     * The side set on this category itself, or null.
     */
    public ConfigSide getOwnSide(){
        return this.side;
    }

    public boolean isPerWorld(){
        return this.perWorld || (this.parent != null && this.parent.isPerWorld());
    }

    public boolean isHidden(){
        return this.hidden || (this.parent != null && this.parent.isHidden());
    }

    public boolean isAdvanced(){
        return this.advanced || (this.parent != null && this.parent.isAdvanced());
    }

    /**
     * Whether the screen shows this category's subcategories as one table. Not inherited.
     */
    public boolean isTable(){
        return this.table;
    }

    /**
     * The category's preview in the screen, or null. Not inherited.
     */
    public PreviewFactory<PreviewContext> getPreview(){
        return this.preview;
    }

    /**
     * The item in front of the category's name in the screen, or null. Not inherited.
     */
    public Supplier<ItemStack> getIcon(){
        return this.icon;
    }

    public boolean isDontSync(){
        return this.dontSync || (this.parent != null && this.parent.isDontSync());
    }

    /**
     * Collects the checks of this category and its subcategories.
     */
    public void collectChecks(List<CrossCheck> checks){
        checks.addAll(this.checks);
        for(CategoryImpl child : this.children.values())
            child.collectChecks(checks);
    }
}
