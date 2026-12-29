package com.supermartijn642.papyrus.core.builder;

import com.supermartijn642.papyrus.api.ApplyTiming;
import com.supermartijn642.papyrus.api.ConfigChangeListener;
import com.supermartijn642.papyrus.api.ConfigSide;
import com.supermartijn642.papyrus.api.ConfigValue;
import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.builder.*;
import com.supermartijn642.papyrus.api.condition.Condition;
import com.supermartijn642.papyrus.api.condition.Values;
import com.supermartijn642.papyrus.api.type.ValueType;
import com.supermartijn642.papyrus.api.type.ValueTypes;
import com.supermartijn642.papyrus.api.value.*;
import com.supermartijn642.papyrus.core.config.CategoryImpl;
import com.supermartijn642.papyrus.core.config.ConfigListeners;
import com.supermartijn642.papyrus.core.config.CrossCheck;
import com.supermartijn642.papyrus.core.config.ValueImpl;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * The category stack and value factories shared by the API builder and the 1.1.x builder.
 */
public abstract class AbstractConfigBuilder implements ConfigBuilder {

    protected final String modid;
    protected final ConfigSide side;
    protected final CategoryImpl root;
    private final Deque<CategoryImpl> categories = new ArrayDeque<>();
    protected final List<ValueImpl<?,?>> values = new ArrayList<>();
    protected final List<Condition> conditions = new ArrayList<>();
    protected final ConfigListeners listeners = new ConfigListeners();
    private boolean built;

    protected AbstractConfigBuilder(String modid, ConfigSide side){
        if(modid == null || modid.isEmpty())
            throw new IllegalArgumentException("Mod id must not be empty!");
        this.modid = modid;
        this.side = Objects.requireNonNull(side, "Config side must not be null!");
        this.root = new CategoryImpl(modid, "", null);
        this.categories.push(this.root);
    }

    /**
     * The side given to values added now, or null to use the config's side.
     */
    protected abstract ConfigSide getValueSide();

    protected abstract ApplyTiming getDefaultTiming();

    protected void checkNotBuilt(){
        if(this.built)
            throw new IllegalStateException("Config of mod '" + this.modid + "' is already built!");
    }

    /**
     * Marks the builder as built, checks the category stack and the defaults, and freezes the categories.
     */
    protected void startBuild(){
        this.checkNotBuilt();
        this.built = true;
        if(this.categories.size() > 1)
            throw new IllegalStateException("Category '" + this.categories.peek().getPath() + "' of mod '" + this.modid + "' was pushed but never popped!");
        for(ValueImpl<?,?> value : this.values){
            if(!value.hasDefault())
                throw new IllegalStateException("Value '" + value.getPath() + "' of mod '" + this.modid + "' has no default value!");
        }
        this.root.freeze();
    }

    protected List<CrossCheck> collectChecks(){
        List<CrossCheck> checks = new ArrayList<>();
        this.root.collectChecks(checks);
        return checks;
    }

    protected CategoryImpl current(){
        return this.categories.peek();
    }

    protected <V extends ValueImpl<?,?>> V add(V value){
        this.values.add(value);
        return value;
    }

    private void claim(String key){
        this.checkNotBuilt();
        this.current().addValueKey(key);
    }

    @Override
    public String getModid(){
        return this.modid;
    }

    @Override
    public ConfigSide getSide(){
        return this.side;
    }

    @Override
    public CategoryBuilder push(String category){
        this.checkNotBuilt();
        if(category == null || category.isEmpty())
            throw new IllegalArgumentException("Category names of mod '" + this.modid + "' must not be empty!");
        if(category.contains("."))
            throw new IllegalArgumentException("Category name '" + category + "' of mod '" + this.modid + "' must not contain dots!");
        CategoryImpl child = this.current().child(category);
        this.categories.push(child);
        return child;
    }

    @Override
    public ConfigBuilder pop(){
        this.checkNotBuilt();
        if(this.categories.size() <= 1)
            throw new IllegalStateException("Config of mod '" + this.modid + "' has no category to pop!");
        this.categories.pop();
        return this;
    }

    @Override
    public ConfigBuilder condition(Condition condition){
        this.checkNotBuilt();
        this.conditions.add(Objects.requireNonNull(condition));
        return this;
    }

    @Override
    public ConfigBuilder check(Predicate<Values> check, Message message, ConfigValue<?>... involved){
        this.checkNotBuilt();
        this.root.check(Objects.requireNonNull(check), Objects.requireNonNull(message), involved);
        return this;
    }

    @Override
    public ConfigBuilder onChange(ConfigChangeListener listener){
        this.checkNotBuilt();
        this.listeners.add(Objects.requireNonNull(listener));
        return this;
    }

    private <T> BasicValueImpl<T> basic(String key, Supplier<ValueType<T>> type){
        this.claim(key);
        return this.add(new BasicValueImpl<>(this.modid, key, this.current(), this.getValueSide(), this.getDefaultTiming(), type));
    }

    @Override
    public BasicValueBuilder<Boolean> booleanValue(String key){
        return this.basic(key, ValueTypes::booleanType);
    }

    @Override
    public IntValueBuilder intValue(String key){
        this.claim(key);
        return this.add(new IntValueImpl(this.modid, key, this.current(), this.getValueSide(), this.getDefaultTiming()));
    }

    @Override
    public LongValueBuilder longValue(String key){
        this.claim(key);
        return this.add(new LongValueImpl(this.modid, key, this.current(), this.getValueSide(), this.getDefaultTiming()));
    }

    @Override
    public FloatValueBuilder floatValue(String key){
        this.claim(key);
        return this.add(new FloatValueImpl(this.modid, key, this.current(), this.getValueSide(), this.getDefaultTiming()));
    }

    @Override
    public DoubleValueBuilder doubleValue(String key){
        this.claim(key);
        return this.add(new DoubleValueImpl(this.modid, key, this.current(), this.getValueSide(), this.getDefaultTiming()));
    }

    @Override
    public StringValueBuilder stringValue(String key){
        this.claim(key);
        return this.add(new StringValueImpl(this.modid, key, this.current(), this.getValueSide(), this.getDefaultTiming()));
    }

    @Override
    public <E extends Enum<E>> BasicValueBuilder<E> enumValue(String key, Class<E> enumClass){
        Objects.requireNonNull(enumClass);
        return this.basic(key, () -> ValueTypes.enumType(enumClass));
    }

    @Override
    public ColourValueBuilder colourValue(String key){
        this.claim(key);
        return this.add(new ColourValueImpl(this.modid, key, this.current(), this.getValueSide(), this.getDefaultTiming()));
    }

    @Override
    public DurationValueBuilder durationValue(String key, DurationUnit unit){
        Objects.requireNonNull(unit);
        this.claim(key);
        return this.add(new DurationValueImpl(this.modid, key, this.current(), this.getValueSide(), this.getDefaultTiming(), unit));
    }

    @Override
    public BasicValueBuilder<IntRange> intRangeValue(String key, int lowest, int highest){
        return this.basic(key, () -> ValueTypes.intRangeType(lowest, highest));
    }

    @Override
    public IntRangeWithDefaultBuilder intRangeWithDefaultValue(String key, int lowest, int highest){
        return this.add(new IntRangeWithDefaultImpl(this.modid, key, this.current(), this.getValueSide(), this.getDefaultTiming(), lowest, highest));
    }

    @Override
    public BasicValueBuilder<DoubleRange> doubleRangeValue(String key, double lowest, double highest){
        return this.basic(key, () -> ValueTypes.doubleRangeType(lowest, highest));
    }

    @Override
    public BasicValueBuilder<Size> sizeValue(String key, int maxRows, int maxColumns){
        return this.basic(key, () -> ValueTypes.sizeType(maxRows, maxColumns));
    }

    @Override
    public BasicValueBuilder<ResourceLocation> identifierValue(String key){
        return this.basic(key, ValueTypes::identifierType);
    }

    @Override
    public <T> BasicValueBuilder<ResourceKey<T>> registryValue(String key, ResourceKey<? extends Registry<T>> registry){
        Objects.requireNonNull(registry);
        return this.basic(key, () -> ValueTypes.registryType(registry));
    }

    @Override
    public <T> BasicValueBuilder<TagKey<T>> tagValue(String key, ResourceKey<? extends Registry<T>> registry){
        Objects.requireNonNull(registry);
        return this.basic(key, () -> ValueTypes.tagType(registry));
    }

    @Override
    public <T> BasicValueBuilder<Filter<T>> filterValue(String key, ResourceKey<? extends Registry<T>> registry){
        Objects.requireNonNull(registry);
        return this.basic(key, () -> ValueTypes.filterType(registry));
    }

    @Override
    public <E> ListValueBuilder<E> listValue(String key, ValueType<E> elementType){
        Objects.requireNonNull(elementType);
        this.claim(key);
        return this.add(new ListValueImpl<>(this.modid, key, this.current(), this.getValueSide(), this.getDefaultTiming(), elementType));
    }

    @Override
    public <T> BasicValueBuilder<T> value(String key, ValueType<T> type){
        Objects.requireNonNull(type);
        return this.basic(key, () -> type);
    }
}
