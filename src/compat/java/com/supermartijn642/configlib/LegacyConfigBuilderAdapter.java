package com.supermartijn642.configlib;

import com.supermartijn642.configlib.api.IConfigBuilder;
import com.supermartijn642.papyrus.api.ConfigSide;
import com.supermartijn642.papyrus.api.builder.BasicValueBuilder;
import com.supermartijn642.papyrus.api.builder.CategoryBuilder;
import com.supermartijn642.papyrus.api.builder.DoubleValueBuilder;
import com.supermartijn642.papyrus.api.builder.IntValueBuilder;
import com.supermartijn642.papyrus.api.builder.LongValueBuilder;
import com.supermartijn642.papyrus.api.builder.StringValueBuilder;
import com.supermartijn642.papyrus.api.builder.ValueBuilder;
import com.supermartijn642.papyrus.core.legacy.LegacyConfigBuilder;
import com.supermartijn642.papyrus.core.legacy.LegacySupport;
import com.supermartijn642.papyrus.core.types.LegacyTypes;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Internal: the 1.1.x builder on top of a Papyrus {@link LegacyConfigBuilder}. It keeps 1.1.x's argument checks and its
 * per-value state ({@code comment}, {@code gameRestart}, {@code dontSync}, {@code onlyOnClient}, {@code onlyOnServer}),
 * which is reset after every value; the config itself is built by Papyrus.
 */
public final class LegacyConfigBuilderAdapter implements IConfigBuilder {

    private final LegacyConfigBuilder builder;

    private final Deque<String> categories = new ArrayDeque<>();
    private final Deque<CategoryBuilder> categoryBuilders = new ArrayDeque<>();
    private final Set<String> categoryComments = new HashSet<>();
    private final Set<String> definedPaths = new HashSet<>();
    private boolean hasBeenBuilt = false;

    private String comment;
    private boolean requiresGameRestart;
    private boolean shouldBeSynced = true;
    private boolean isClientOnly, isServerOnly;

    public LegacyConfigBuilderAdapter(String modid, String name, boolean createSubDirectory, boolean json){
        if(modid == null || modid.isEmpty())
            throw new IllegalArgumentException("Modid must not be null!");

        this.builder = LegacySupport.builder(modid, name == null || name.isEmpty() ? null : name, createSubDirectory, json);
    }

    private void resetState(){
        this.comment = null;
        this.requiresGameRestart = false;
        this.shouldBeSynced = true;
        this.isClientOnly = false;
        this.isServerOnly = false;
    }

    private String pathOf(String key){
        return this.categories.isEmpty() ? key : String.join(".", this.reversed()) + "." + key;
    }

    /**
     * The pushed categories from the outermost to the innermost.
     */
    private Iterable<String> reversed(){
        Deque<String> result = new ArrayDeque<>();
        for(String category : this.categories)
            result.addFirst(category);
        return result;
    }

    private static void checkKey(String key){
        if(key == null)
            throw new IllegalArgumentException("Key must not be null!");
        if(key.isEmpty())
            throw new IllegalArgumentException("Key must not be empty!");
    }

    private static void checkComment(String comment){
        if(comment == null)
            throw new IllegalArgumentException("Comment must not be null!");
        if(comment.isEmpty())
            throw new IllegalArgumentException("Comment must not be empty!");
    }

    private ConfigSide currentSide(){
        return this.isClientOnly ? ConfigSide.CLIENT : this.isServerOnly ? ConfigSide.SERVER : ConfigSide.COMMON;
    }

    /**
     * Creates the value with the pending state and resets that state.
     */
    private <T, B extends ValueBuilder<T,B>> Supplier<T> create(String key, Supplier<B> creator){
        String path = this.pathOf(key);
        if(this.definedPaths.contains(path))
            throw new IllegalStateException("An entry for '" + path + "' is already defined!");

        ConfigSide side = this.currentSide();
        this.builder.valueSide(side);
        B value;
        try{
            value = creator.get();
            if(this.comment != null)
                value.comment(this.comment);
            // gameRestart implies dontSync; sides other than common aren't synced anyway
            if(this.requiresGameRestart)
                value.gameRestart();
            else if(!this.shouldBeSynced && side == ConfigSide.COMMON)
                value.dontSync();
        }finally{
            this.builder.valueSide(ConfigSide.COMMON);
            this.resetState();
        }
        this.definedPaths.add(path);
        return value;
    }

    @Override
    public IConfigBuilder push(String category){
        if(category == null)
            throw new IllegalArgumentException("Category must not be null!");
        if(category.isEmpty())
            throw new IllegalArgumentException("Category must not be empty!");
        if(category.contains("."))
            throw new IllegalArgumentException("Category must not contain dots '.'!");

        this.categoryBuilders.push(this.builder.push(category));
        this.categories.push(category);
        return this;
    }

    @Override
    public IConfigBuilder pop(){
        if(this.categories.isEmpty())
            throw new IllegalStateException("Category stack is empty!");

        this.builder.pop();
        this.categoryBuilders.pop();
        this.categories.pop();
        return this;
    }

    @Override
    public IConfigBuilder categoryComment(String comment){
        checkComment(comment);

        String path = String.join(".", this.reversed());
        if(!this.categoryComments.add(path))
            throw new IllegalStateException("A comment for category '" + path + "' is already defined!");

        if(this.categoryBuilders.isEmpty())
            this.builder.fileComment(comment);
        else
            this.categoryBuilders.peek().comment(comment);
        return this;
    }

    @Override
    public IConfigBuilder gameRestart(){
        this.requiresGameRestart = true;
        return this.dontSync();
    }

    @Override
    public IConfigBuilder dontSync(){
        this.shouldBeSynced = false;
        return this;
    }

    @Override
    public IConfigBuilder onlyOnClient(){
        if(this.isServerOnly)
            throw new IllegalStateException("OnlyOnServer has already been set!");

        this.isClientOnly = true;
        return this.dontSync();
    }

    @Override
    public IConfigBuilder onlyOnServer(){
        if(this.isClientOnly)
            throw new IllegalStateException("OnlyOnClient has already been set!");

        this.isServerOnly = true;
        return this.dontSync();
    }

    @Override
    public IConfigBuilder comment(String comment){
        checkComment(comment);

        this.comment = comment;
        return this;
    }

    @Override
    public Supplier<Boolean> define(String key, boolean defaultValue){
        checkKey(key);

        return this.<Boolean,BasicValueBuilder<Boolean>>create(key, () -> this.builder.booleanValue(key).defaultValue(defaultValue));
    }

    @Override
    public Supplier<Integer> define(String key, int defaultValue, int minValue, int maxValue){
        checkKey(key);
        if(defaultValue < minValue || defaultValue > maxValue)
            throw new IllegalArgumentException("Default value must be between the minimum and maximum values!");

        return this.<Integer,IntValueBuilder>create(key, () -> this.builder.intValue(key).range(minValue, maxValue).defaultValue(defaultValue));
    }

    @Override
    public Supplier<Long> define(String key, long defaultValue, long minValue, long maxValue){
        checkKey(key);
        if(defaultValue < minValue || defaultValue > maxValue)
            throw new IllegalArgumentException("Default value must be between the minimum and maximum values!");

        return this.<Long,LongValueBuilder>create(key, () -> this.builder.longValue(key).range(minValue, maxValue).defaultValue(defaultValue));
    }

    @Override
    public Supplier<Double> define(String key, double defaultValue, double minValue, double maxValue){
        checkKey(key);
        if(defaultValue < minValue || defaultValue > maxValue)
            throw new IllegalArgumentException("Default value must be between the minimum and maximum values!");

        return this.<Double,DoubleValueBuilder>create(key, () -> this.builder.doubleValue(key).range(minValue, maxValue).defaultValue(defaultValue));
    }

    @Override
    public <T extends Enum<T>> Supplier<T> define(String key, T defaultValue){
        checkKey(key);
        if(defaultValue == null)
            throw new IllegalArgumentException("Default value must not be null!");

        Class<T> enumClass = defaultValue.getDeclaringClass();
        return this.<T,BasicValueBuilder<T>>create(key, () -> this.builder.value(key, LegacyTypes.uppercaseEnum(enumClass)).defaultValue(defaultValue));
    }

    @Override
    public Supplier<String> define(String key, String defaultValue, int minLength, int maxLength){
        checkKey(key);
        if(defaultValue == null)
            throw new IllegalArgumentException("Default value must not be null!");
        if(defaultValue.length() < minLength || defaultValue.length() > maxLength)
            throw new IllegalArgumentException("Default value's length must be between the minimum and maximum length!");

        return this.<String,StringValueBuilder>create(key, () -> this.builder.stringValue(key).length(minLength, maxLength).defaultValue(defaultValue));
    }

    @Override
    public void build(){
        if(this.hasBeenBuilt)
            throw new IllegalStateException("Config has already been build!");
        this.hasBeenBuilt = true;

        // 1.1.x wrote an empty file for a config without entries; Papyrus has nothing to make one of
        if(this.definedPaths.isEmpty())
            return;
        this.builder.build();
    }
}
