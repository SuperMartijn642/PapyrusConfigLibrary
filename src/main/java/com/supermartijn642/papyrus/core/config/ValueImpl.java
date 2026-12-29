package com.supermartijn642.papyrus.core.config;

import com.supermartijn642.papyrus.api.*;
import com.supermartijn642.papyrus.api.builder.OldValues;
import com.supermartijn642.papyrus.api.builder.ValueBuilder;
import com.supermartijn642.papyrus.api.condition.Condition;
import com.supermartijn642.papyrus.api.condition.Values;
import com.supermartijn642.papyrus.api.element.ConfigElement;
import com.supermartijn642.papyrus.api.element.ConfigTable;
import com.supermartijn642.papyrus.api.screen.preview.PreviewFactory;
import com.supermartijn642.papyrus.api.screen.preview.ValuePreviewContext;
import com.supermartijn642.papyrus.api.type.InvalidValueException;
import com.supermartijn642.papyrus.api.type.ValueType;
import com.supermartijn642.papyrus.core.PapyrusCore;
import com.supermartijn642.papyrus.core.types.EnumType;
import com.supermartijn642.papyrus.core.types.ListType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * A value of a config: its builder before the config is built, and the value with its layers after.
 */
public abstract class ValueImpl<T, B extends ValueBuilder<T,B>> implements ValueBuilder<T,B> {

    /**
     * Reads other values as they would be after the pending changes apply.
     */
    public static final Values TARGET_VALUES = new Values() {
        @Override
        public <V> V get(ConfigValue<V> value){
            return value instanceof ValueImpl<V,?> impl ? impl.target() : value.get();
        }
    };
    private static final ThreadLocal<Set<ValueImpl<?,?>>> EVALUATING = ThreadLocal.withInitial(HashSet::new);

    private final String modid;
    private final String key;
    private final CategoryImpl category;
    private final ConfigSide declaredSide;
    private final String path;
    private final String[] pathParts;

    // Settings
    private String comment;
    private BiFunction<? super T,? super Values,Message> description;
    private final Map<Enum<?>,String> optionNames = new HashMap<>();
    private PreviewFactory<? super ValuePreviewContext<T>> preview;
    private Supplier<ItemStack> icon;
    private T defaultValue;
    private T fallback;
    private ApplyTiming timing;
    private boolean dontSync, sentToServer, perWorld, hidden, locked, advanced;
    private final List<Condition> conditions = new ArrayList<>();
    private final List<Validator<T>> validators = new ArrayList<>();
    private final Set<ReloadAction> reloadActions = new LinkedHashSet<>();
    private final List<ChangeListener<? super T>> listeners = new CopyOnWriteArrayList<>();
    private final List<Migration<T>> migrations = new ArrayList<>();
    private boolean frozen;

    // Set when the config is built
    private ValueType<T> type;
    private ConfigImpl config;
    private ConfigSide side;

    // Layers, indexed by ValueLayer; null where the layer doesn't set the value
    private final Object[] layers = new Object[ValueLayer.values().length];
    private volatile T current;
    private volatile ValueLayer currentSource = ValueLayer.CODE_DEFAULT;
    private volatile boolean active = true;
    private boolean initialized;
    private final Map<UUID,T> playerValues = new ConcurrentHashMap<>();
    private volatile boolean usedByDataCondition;

    protected ValueImpl(String modid, String key, CategoryImpl category, ConfigSide declaredSide, ApplyTiming defaultTiming){
        this.modid = modid;
        this.key = key;
        this.category = category;
        this.declaredSide = declaredSide;
        this.timing = defaultTiming;
        this.path = category.childPath(key);
        this.pathParts = this.path.split("\\.");
    }

    @SuppressWarnings("unchecked")
    protected B self(){
        return (B)this;
    }

    protected void checkNotFrozen(){
        if(this.frozen)
            throw new IllegalStateException("Value '" + this.path + "' of mod '" + this.modid + "' can't be changed after its config is built!");
    }

    /**
     * Creates the value's type from its settings, when the config is built.
     */
    protected abstract ValueType<T> createType();

    // Builder

    @Override
    public B comment(String comment){
        this.checkNotFrozen();
        this.comment = comment;
        return this.self();
    }

    @Override
    public B description(Function<? super T,Message> description){
        this.checkNotFrozen();
        Objects.requireNonNull(description);
        this.description = (value, values) -> description.apply(value);
        return this.self();
    }

    @Override
    public B description(BiFunction<? super T,? super Values,Message> description){
        this.checkNotFrozen();
        this.description = Objects.requireNonNull(description);
        return this.self();
    }

    @Override
    public <E extends Enum<E>> B optionName(E option, String name){
        this.checkNotFrozen();
        this.optionNames.put(Objects.requireNonNull(option), Objects.requireNonNull(name));
        return this.self();
    }

    @Override
    public B preview(PreviewFactory<? super ValuePreviewContext<T>> preview){
        this.checkNotFrozen();
        this.preview = Objects.requireNonNull(preview);
        return this.self();
    }

    @Override
    public B iconStack(Supplier<ItemStack> icon){
        this.checkNotFrozen();
        this.icon = Objects.requireNonNull(icon);
        return this.self();
    }

    @Override
    public B defaultValue(T value){
        this.checkNotFrozen();
        this.defaultValue = Objects.requireNonNull(value, "Default value of '" + this.path + "' must not be null!");
        return this.self();
    }

    @Override
    public B fallback(T value){
        this.checkNotFrozen();
        this.fallback = Objects.requireNonNull(value, "Fallback of '" + this.path + "' must not be null!");
        return this.self();
    }

    @Override
    public B live(){
        this.checkNotFrozen();
        this.timing = ApplyTiming.LIVE;
        return this.self();
    }

    @Override
    public B rejoin(){
        this.checkNotFrozen();
        this.timing = ApplyTiming.REJOIN;
        return this.self();
    }

    @Override
    public B gameRestart(){
        this.checkNotFrozen();
        this.timing = ApplyTiming.GAME_RESTART;
        return this.self();
    }

    @Override
    public B dontSync(){
        this.checkNotFrozen();
        this.dontSync = true;
        return this.self();
    }

    @Override
    public B sentToServer(){
        this.checkNotFrozen();
        this.sentToServer = true;
        return this.self();
    }

    @Override
    public B perWorld(){
        this.checkNotFrozen();
        this.perWorld = true;
        return this.self();
    }

    @Override
    public B hidden(){
        this.checkNotFrozen();
        this.hidden = true;
        return this.self();
    }

    @Override
    public B locked(){
        this.checkNotFrozen();
        this.locked = true;
        return this.self();
    }

    @Override
    public B advanced(){
        this.checkNotFrozen();
        this.advanced = true;
        return this.self();
    }

    @Override
    public B condition(Condition condition){
        this.checkNotFrozen();
        this.conditions.add(Objects.requireNonNull(condition));
        return this.self();
    }

    @Override
    public B validate(Predicate<? super T> check, Message message){
        this.checkNotFrozen();
        this.validators.add(new Validator<>(Objects.requireNonNull(check), Objects.requireNonNull(message)));
        return this.self();
    }

    @Override
    public B reloadAction(ReloadAction action){
        this.checkNotFrozen();
        this.reloadActions.add(Objects.requireNonNull(action));
        return this.self();
    }

    @Override
    public B onChange(ChangeListener<? super T> listener){
        this.listeners.add(Objects.requireNonNull(listener));
        return this.self();
    }

    @Override
    public B migrateFrom(String oldKey){
        this.checkNotFrozen();
        this.migrations.add(new Migration<>(Objects.requireNonNull(oldKey), null));
        return this.self();
    }

    @Override
    public B migrateFromKeys(List<String> oldKeys, Function<? super OldValues,? extends T> converter){
        this.checkNotFrozen();
        if(oldKeys.isEmpty())
            throw new IllegalArgumentException("'" + this.path + "' of mod '" + this.modid + "' needs at least one old key!");
        this.migrations.add(new Migration<>(null, null, List.copyOf(oldKeys), Objects.requireNonNull(converter)));
        return this.self();
    }

    @Override
    public <O> B migrateFrom(String oldKey, ValueType<O> oldType, Function<? super O,? extends T> converter){
        this.checkNotFrozen();
        this.migrations.add(new Migration<>(Objects.requireNonNull(oldKey), element -> converter.apply(oldType.read(element))));
        return this.self();
    }

    @Override
    public <O> B migrateFrom(ValueType<O> oldType, Function<? super O,? extends T> converter){
        this.checkNotFrozen();
        this.migrations.add(new Migration<>(null, element -> converter.apply(oldType.read(element))));
        return this.self();
    }

    // Build

    public boolean hasDefault(){
        return this.defaultValue != null;
    }

    /**
     * The side after the categories narrowed the given side.
     */
    public ConfigSide resolveSide(ConfigSide configSide){
        ConfigSide side = this.declaredSide == null ? configSide : this.declaredSide;
        List<CategoryImpl> chain = new ArrayList<>();
        for(CategoryImpl category = this.category; category != null; category = category.getParent())
            chain.add(0, category);
        for(CategoryImpl category : chain){
            ConfigSide categorySide = category.getOwnSide();
            if(categorySide == null || categorySide == side)
                continue;
            if(side == ConfigSide.COMMON)
                side = categorySide;
            else
                PapyrusCore.LOGGER.warn("Category '" + category.getPath() + "' of mod '" + this.modid + "' can't change side " + side.getName() + " to " + categorySide.getName() + "!");
        }
        return side;
    }

    /**
     * Gives the options of an enum value, or of a list of them, the translation keys of this value.
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private ValueType<T> nameOptions(ValueType<T> type){
        EnumType<?> options = null;
        if(type instanceof EnumType<?> enumType)
            options = enumType;
        else if(type instanceof ListType<?> list && list.getElementType() instanceof EnumType<?> enumType)
            options = enumType;
        for(Enum<?> option : this.optionNames.keySet()){
            if(options == null || !options.getEnumClass().isInstance(option))
                throw new IllegalArgumentException("'" + this.path + "' of mod '" + this.modid + "' has no option " + option + " to name!");
        }
        if(options == null)
            return type;
        ValueType<?> named = options.named(PapyrusCore.translationKey(this), this.optionNames);
        return (ValueType<T>)(type instanceof ListType list ? list.withElementType(named) : named);
    }

    /**
     * Freezes the settings and creates the type. Called by the builder for every value before the config registers.
     */
    public void finishBuild(ConfigImpl config, ConfigSide side){
        this.frozen = true;
        this.config = config;
        this.side = side;
        this.type = this.nameOptions(this.createType());
        List<Message> defaultProblems = this.validateValue(this.defaultValue);
        if(!defaultProblems.isEmpty()){
            T correctedDefault = this.type.correct(this.defaultValue);
            if(correctedDefault == null || !this.validateValue(correctedDefault).isEmpty())
                throw new IllegalArgumentException("Default value '" + this.type.toText(this.defaultValue) + "' of '" + this.path + "' of mod '" + this.modid + "' is invalid: " + defaultProblems.get(0).getText() + "!");
            PapyrusCore.LOGGER.warn("Default value '" + this.type.toText(this.defaultValue) + "' of '" + this.path + "' of mod '" + this.modid + "' is out of bounds, using '" + this.type.toText(correctedDefault) + "' instead!");
            this.defaultValue = correctedDefault;
        }
        if(this.fallback != null){
            List<Message> fallbackProblems = this.validateValue(this.fallback);
            if(!fallbackProblems.isEmpty())
                throw new IllegalArgumentException("Fallback '" + this.type.toText(this.fallback) + "' of '" + this.path + "' of mod '" + this.modid + "' is invalid: " + fallbackProblems.get(0).getText() + "!");
        }
        this.current = this.defaultValue;
        // Flags without effect
        if(this.dontSync && side == ConfigSide.CLIENT)
            this.warnFlag("dontSync", "in a client config");
        if(this.perWorld && side == ConfigSide.CLIENT)
            this.warnFlag("perWorld", "in a client config");
        else if(this.perWorld && this.timing == ApplyTiming.GAME_RESTART)
            this.warnFlag("perWorld", "for a value that only applies when the game starts");
        if(this.sentToServer && side != ConfigSide.CLIENT)
            this.warnFlag("sentToServer", "outside a client config");
        // Synced and sent values name their path in the network payload
        if((this.isSynced() || this.isSentToServer()) && this.path.getBytes(StandardCharsets.UTF_8).length > ConfigManager.MAX_PATH_BYTES)
            throw new IllegalArgumentException("Path '" + this.path + "' of mod '" + this.modid + "' is longer than " + ConfigManager.MAX_PATH_BYTES + " bytes, which is the most a synced or sent value can have!");
    }

    private void warnFlag(String flag, String where){
        PapyrusCore.LOGGER.warn("Value '" + this.path + "' of mod '" + this.modid + "' is marked " + flag + ", which has no effect " + where + "!");
    }

    /**
     * Marks the value as built without registering its config: it keeps its default.
     */
    public void markInitialized(){
        this.initialized = true;
    }

    // ConfigValue

    @Override
    public T get(){
        T value = this.current;
        return value == null ? this.defaultValue : value;
    }

    @Override
    public T get(Player player){
        // Only the player's client can set a value that is sent to the server; this machine's own value isn't theirs
        if(!this.isSentToServer())
            return this.get();
        T value = player == null ? null : this.getPlayerValue(player.getUUID());
        return value == null ? this.getDefault() : value;
    }

    /**
     * The value the player's client sent, or null when it sent none.
     */
    public T getPlayerValue(UUID player){
        return this.sentToServer ? this.playerValues.get(player) : null;
    }

    @Override
    @SuppressWarnings("unchecked")
    public T getDefault(){
        Object packDefault = this.layers[ValueLayer.PACK_DEFAULT.ordinal()];
        return packDefault == null ? this.defaultValue : (T)packDefault;
    }

    public T getCodeDefault(){
        return this.defaultValue;
    }

    @Override
    public ValueLayer getSource(){
        return this.currentSource;
    }

    @Override
    public Optional<T> getPending(){
        if(!this.frozen || this.type == null)
            return Optional.empty();
        T target = this.target();
        return this.type.areEqual(target, this.get()) ? Optional.empty() : Optional.of(target);
    }

    @Override
    public boolean isActive(){
        return this.active;
    }

    @Override
    public EditResult set(T value){
        return new ConfigEditImpl().set(this, value).apply();
    }

    @Override
    public EditResult reset(){
        return new ConfigEditImpl().reset(this).apply();
    }

    @Override
    public String getModid(){
        return this.modid;
    }

    @Override
    public String getPath(){
        return this.path;
    }

    @Override
    public ConfigSide getSide(){
        if(this.side != null)
            return this.side;
        return this.declaredSide == null ? ConfigSide.COMMON : this.declaredSide;
    }

    @Override
    public ApplyTiming getTiming(){
        return this.timing;
    }

    @Override
    public ValueType<T> getType(){
        return this.type;
    }

    // Internal getters

    public String getKey(){
        return this.key;
    }

    public String[] getPathParts(){
        return this.pathParts.clone();
    }

    public CategoryImpl getCategory(){
        return this.category;
    }

    public ConfigImpl getConfig(){
        return this.config;
    }

    public String getComment(){
        return this.comment;
    }

    /**
     * The value-dependent description for the screen, or null when the mod gave none or it returns null for the value.
     */
    public Message getDescription(T value){
        return this.getDescription(value, TARGET_VALUES);
    }

    /**
     * Like {@link #getDescription(Object)}, with the other values the description reads taken from the given ones.
     */
    public Message getDescription(T value, Values values){
        return this.description == null ? null : this.description.apply(value, values);
    }

    /**
     * Whether the mod gave a description in code.
     */
    public boolean hasDescription(){
        return this.description != null;
    }

    /**
     * The preview the mod gave this value, or null.
     */
    public PreviewFactory<? super ValuePreviewContext<T>> getPreview(){
        return this.preview;
    }

    /**
     * The item in front of the value's name in the screen, or null.
     */
    public Supplier<ItemStack> getIcon(){
        return this.icon;
    }

    public T getFallback(){
        return this.fallback == null ? this.getDefault() : this.fallback;
    }

    public boolean isPerWorld(){
        return this.perWorld || this.category.isPerWorld();
    }

    /**
     * Whether worlds can have their own value: marked per world, not a client value, and not one that is only read
     * when the game starts, before any world is open.
     */
    public boolean isWorldValue(){
        return this.isPerWorld() && this.getSide() != ConfigSide.CLIENT && this.timing != ApplyTiming.GAME_RESTART;
    }

    public boolean isHidden(){
        return this.hidden || this.category.isHidden();
    }

    public boolean isAdvanced(){
        return this.advanced || this.category.isAdvanced();
    }

    public boolean isLocked(){
        return this.locked;
    }

    public boolean isSentToServer(){
        return this.sentToServer && this.getSide() == ConfigSide.CLIENT;
    }

    /**
     * Whether the server sends the value to its players.
     */
    public boolean isSynced(){
        return this.getSide() == ConfigSide.COMMON && !this.dontSync && !this.category.isDontSync() && this.timing != ApplyTiming.GAME_RESTART;
    }

    /**
     * Whether the value exists on this physical side.
     */
    public boolean isPresent(){
        return this.getSide() != ConfigSide.CLIENT || ConfigManager.isPhysicalClient();
    }

    public Set<ReloadAction> getReloadActions(){
        return Collections.unmodifiableSet(this.reloadActions);
    }

    public List<ChangeListener<? super T>> getListeners(){
        return this.listeners;
    }

    public boolean isUsedByDataCondition(){
        return this.usedByDataCondition;
    }

    public void markUsedByDataCondition(){
        this.usedByDataCondition = true;
    }

    /**
     * The value's conditions with those of its categories and its config.
     */
    public List<Condition> getAllConditions(){
        List<Condition> conditions = new ArrayList<>(this.conditions);
        for(CategoryImpl category = this.category; category != null; category = category.getParent())
            conditions.addAll(category.getConditions());
        if(this.config != null)
            conditions.addAll(this.config.getConditions());
        return conditions;
    }

    /**
     * The comment written above the value: the comment, the type's hint and the default.
     */
    public String getFileComment(){
        StringBuilder builder = new StringBuilder();
        if(this.comment != null && !this.comment.isEmpty())
            builder.append(this.comment);
        String hint = this.type.getHint();
        if(hint != null && !hint.isEmpty())
            builder.append(builder.isEmpty() ? "" : "\n").append(hint);
        builder.append(builder.isEmpty() ? "" : "\n").append("Default: ").append(this.type.toText(this.getDefault()));
        return builder.toString();
    }

    // Layers

    @SuppressWarnings("unchecked")
    public T getLayer(ValueLayer layer){
        return layer == ValueLayer.CODE_DEFAULT ? this.defaultValue : (T)this.layers[layer.ordinal()];
    }

    public void setLayer(ValueLayer layer, T value){
        if(layer != ValueLayer.CODE_DEFAULT)
            this.layers[layer.ordinal()] = value;
    }

    /**
     * The value of the highest layer that sets it, ignoring conditions.
     */
    @SuppressWarnings("unchecked")
    public T rawTarget(){
        for(int i = this.layers.length - 1; i > 0; i--){
            if(this.layers[i] != null)
                return (T)this.layers[i];
        }
        return this.defaultValue;
    }

    /**
     * The value of the highest layer up to the config file that sets it, so without the world file and the server's
     * values. Conditions don't apply.
     */
    public T fileTarget(){
        return this.targetUpTo(ValueLayer.CONFIG_FILE);
    }

    /**
     * Like {@link #fileTarget}, with the open world's value over it.
     */
    public T worldTarget(){
        return this.targetUpTo(ValueLayer.WORLD_FILE);
    }

    @SuppressWarnings("unchecked")
    private T targetUpTo(ValueLayer highest){
        for(int i = highest.ordinal(); i > 0; i--){
            if(this.layers[i] != null)
                return (T)this.layers[i];
        }
        return this.defaultValue;
    }

    public ValueLayer rawSource(){
        for(int i = this.layers.length - 1; i > 0; i--){
            if(this.layers[i] != null)
                return ValueLayer.values()[i];
        }
        return ValueLayer.CODE_DEFAULT;
    }

    /**
     * Whether the conditions are met with the values as they would be after pending changes apply.
     */
    public boolean testConditions(){
        Set<ValueImpl<?,?>> evaluating = EVALUATING.get();
        if(!evaluating.add(this))
            return true;
        try{
            for(Condition condition : this.getAllConditions()){
                try{
                    if(!condition.test(TARGET_VALUES))
                        return false;
                }catch(Exception e){
                    PapyrusCore.LOGGER.error("A condition of value '" + this.path + "' of mod '" + this.modid + "' threw an exception!", e);
                }
            }
            return true;
        }finally{
            evaluating.remove(this);
        }
    }

    /**
     * The value as it would be after pending changes apply.
     */
    public T target(){
        if(!this.frozen)
            return this.defaultValue;
        Set<ValueImpl<?,?>> evaluating = EVALUATING.get();
        if(evaluating.contains(this))
            return this.rawTarget();
        return this.testConditions() ? this.rawTarget() : this.getFallback();
    }

    /**
     * Applies the target value when the timing allows it, and adds the change to the batch.
     *
     * @param applyRejoin whether rejoin values apply now (a world was just loaded or joined)
     */
    public void refresh(ApplyBatch batch, boolean applyRejoin){
        if(!this.frozen)
            return;
        boolean apply = !this.initialized || switch(this.timing){
            case LIVE -> true;
            case REJOIN -> applyRejoin || !ConfigManager.isWorldLoaded();
            case GAME_RESTART -> false;
        };
        if(!apply)
            return;
        boolean newActive = this.testConditions();
        T newValue = newActive ? this.rawTarget() : this.getFallback();
        T oldValue = this.get();
        boolean wasInitialized = this.initialized;
        this.current = newValue;
        this.active = newActive;
        this.currentSource = this.rawSource();
        this.initialized = true;
        if(wasInitialized && !this.type.areEqual(oldValue, newValue))
            batch.addChange(this, oldValue, newValue);
    }

    // Player values

    public void setPlayerValue(UUID player, T value){
        if(value == null)
            this.playerValues.remove(player);
        else
            this.playerValues.put(player, value);
    }

    public void clearPlayerValue(UUID player){
        this.playerValues.remove(player);
    }

    public void clearPlayerValues(){
        this.playerValues.clear();
    }

    // Reading

    /**
     * Problems with the value: the type's own and the value's checks.
     */
    public List<Message> validateValue(T value){
        List<Message> problems = new ArrayList<>(this.type.validate(value));
        for(Validator<T> validator : this.validators){
            boolean passed;
            try{
                passed = validator.check().test(value);
            }catch(Exception e){
                PapyrusCore.LOGGER.error("A check of value '" + this.path + "' of mod '" + this.modid + "' threw an exception!", e);
                passed = true;
            }
            if(!passed)
                problems.add(validator.message());
        }
        return problems;
    }

    /**
     * Reads the value from a file's table, with migrations, corrections and checks. Problems are logged. Null when the
     * table doesn't have the value or it can't be used.
     *
     * @param instead what takes over when the value is invalid, for the log: "using the default instead", "ignoring it"
     */
    public T readFrom(ConfigTable table, String fileName, boolean migrate, String instead){
        if(table == null)
            return null;
        ConfigElement element = table.get(this.pathParts);
        if(element != null){
            String problem;
            try{
                return this.checkRead(this.type.read(element), fileName);
            }catch(RuntimeException e){
                problem = e instanceof InvalidValueException invalid ? invalid.getReason().getText() : e.toString();
                // A list or filter with some unreadable entries keeps the others
                if(e instanceof InvalidValueException invalid && invalid.getPartialValue() != null){
                    T partial = this.readPartial(invalid, fileName);
                    if(partial != null)
                        return partial;
                }
            }
            if(migrate){
                // Same key with an older type
                for(Migration<T> migration : this.migrations){
                    if(migration.oldKey() != null || migration.combiner() != null)
                        continue;
                    try{
                        T value = this.checkRead(migration.reader().read(element), fileName);
                        PapyrusCore.LOGGER.info("Converted value '" + this.path + "' in '" + fileName + "' from its old type!");
                        return value;
                    }catch(RuntimeException ignored){
                    }
                }
            }
            PapyrusCore.LOGGER.warn("Value '" + this.path + "' in '" + fileName + "' is invalid (" + problem + "), " + instead + "!");
            return null;
        }
        if(!migrate)
            return null;
        // Old keys
        for(Migration<T> migration : this.migrations){
            if(migration.combiner() != null){
                T value = this.combine(migration, table, fileName);
                if(value != null)
                    return value;
                continue;
            }
            if(migration.oldKey() == null)
                continue;
            String[] oldPath = this.oldPath(migration.oldKey());
            ConfigElement oldElement = table.get(oldPath);
            if(oldElement == null)
                continue;
            try{
                T value = this.checkRead(migration.reader() == null ? this.type.read(oldElement) : migration.reader().read(oldElement), fileName);
                PapyrusCore.LOGGER.info("Moved value '" + String.join(".", oldPath) + "' in '" + fileName + "' to '" + this.path + "'!");
                return value;
            }catch(RuntimeException e){
                PapyrusCore.LOGGER.warn("Old value '" + String.join(".", oldPath) + "' in '" + fileName + "' could not be moved to '" + this.path + "': " + e.getMessage() + "!");
            }
        }
        return null;
    }

    /**
     * Where an old key is: a key with dots is a full path, one without is next to this value.
     */
    private String[] oldPath(String oldKey){
        return (oldKey.contains(".") ? oldKey : this.category.childPath(oldKey)).split("\\.");
    }

    /**
     * The value made from several old keys. Null when the file has none of them, or the mod can't make a value of them.
     */
    private T combine(Migration<T> migration, ConfigTable table, String fileName){
        if(migration.combinedKeys().stream().allMatch(key -> table.get(this.oldPath(key)) == null))
            return null;
        String keys = String.join("', '", migration.combinedKeys());
        try{
            T value = migration.combiner().apply(this.oldValues(table, fileName));
            if(value == null)
                return null;
            value = this.checkRead(value, fileName);
            PapyrusCore.LOGGER.info("Moved values '" + keys + "' in '" + fileName + "' to '" + this.path + "'!");
            return value;
        }catch(RuntimeException e){
            PapyrusCore.LOGGER.warn("Old values '" + keys + "' in '" + fileName + "' could not be moved to '" + this.path + "': " + e.getMessage() + "!");
            return null;
        }
    }

    private OldValues oldValues(ConfigTable table, String fileName){
        return new OldValues() {
            @Override
            public boolean has(String oldKey){
                return table.get(ValueImpl.this.oldPath(oldKey)) != null;
            }

            @Override
            public <O> Optional<O> get(String oldKey, ValueType<O> type){
                ConfigElement element = table.get(ValueImpl.this.oldPath(oldKey));
                if(element == null)
                    return Optional.empty();
                String problem;
                try{
                    O value = type.read(element);
                    if(value != null && !type.validate(value).isEmpty())
                        value = type.correct(value);
                    if(value != null)
                        return Optional.of(value);
                    problem = "invalid value";
                }catch(RuntimeException e){
                    problem = e.getMessage();
                }
                PapyrusCore.LOGGER.warn("Old value '" + oldKey + "' in '" + fileName + "' can't be read: " + problem + "!");
                return Optional.empty();
            }
        };
    }

    /**
     * The entries of a value that could be read, checked like any value. Null when they aren't usable either.
     */
    @SuppressWarnings("unchecked")
    private T readPartial(InvalidValueException exception, String fileName){
        try{
            T value = this.checkRead((T)exception.getPartialValue(), fileName);
            PapyrusCore.LOGGER.warn("Value '" + this.path + "' in '" + fileName + "' has entries that can't be read (" + exception.getReason().getText() + "), dropped them!");
            return value;
        }catch(RuntimeException e){
            return null;
        }
    }

    private T checkRead(T value, String fileName){
        if(value == null)
            throw new InvalidValueException("Missing value");
        List<Message> typeProblems = this.type.validate(value);
        if(!typeProblems.isEmpty()){
            T corrected = this.type.correct(value);
            if(corrected == null || !this.type.validate(corrected).isEmpty())
                throw new InvalidValueException(typeProblems.get(0));
            PapyrusCore.LOGGER.warn("Value '" + this.path + "' in '" + fileName + "' was '" + this.type.toText(value) + "' (" + typeProblems.get(0).getText() + "), corrected it to '" + this.type.toText(corrected) + "'!");
            value = corrected;
        }
        List<Message> problems = this.validateValue(value);
        if(!problems.isEmpty())
            throw new InvalidValueException(problems.get(0));
        return value;
    }

    /**
     * Reads the value without migrations or logging, for recorded defaults. Null when it can't be read.
     */
    public T readQuietly(ConfigTable table){
        if(table == null)
            return null;
        ConfigElement element = table.get(this.pathParts);
        if(element == null)
            return null;
        try{
            return this.type.read(element);
        }catch(RuntimeException e){
            return null;
        }
    }

    /**
     * Checks a value received from elsewhere (a server, a player, an edit). Null when it's valid, else the problem.
     */
    public Message checkRemote(T value){
        if(value == null)
            return Message.literal("Missing value");
        List<Message> problems = this.validateValue(value);
        return problems.isEmpty() ? null : problems.get(0);
    }

    public String toText(Object value){
        //noinspection unchecked
        return this.type.toText((T)value);
    }

    @Override
    public String toString(){
        return this.modid + ":" + this.path;
    }

    public record Validator<T>(Predicate<? super T> check, Message message) {
    }

    /**
     * Either one old key (or none, for an older type of the same key) with its reader, or several keys with their combiner.
     */
    public record Migration<T>(String oldKey, MigrationReader<T> reader, List<String> combinedKeys, Function<? super OldValues,? extends T> combiner) {

        public Migration(String oldKey, MigrationReader<T> reader){
            this(oldKey, reader, List.of(), null);
        }
    }

    @FunctionalInterface
    public interface MigrationReader<T> {

        T read(ConfigElement element);
    }
}
