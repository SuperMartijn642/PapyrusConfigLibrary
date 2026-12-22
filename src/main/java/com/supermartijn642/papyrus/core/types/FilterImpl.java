package com.supermartijn642.papyrus.core.types;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.type.InvalidValueException;
import com.supermartijn642.papyrus.api.value.Filter;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * The filter implementation. Entries are kept as written (normalized: ids as {@code namespace:path}, tags with a
 * {@code #}, mod ids with an {@code @}) even when the registry doesn't have them.
 */
public final class FilterImpl<T> implements Filter<T> {

    private static final Pattern MODID = Pattern.compile("[a-z][a-z0-9_.-]*");

    private final ResourceKey<? extends Registry<T>> registry;
    private final boolean whitelist;
    private final Set<ResourceLocation> ids = new LinkedHashSet<>();
    private final Set<TagKey<T>> tags = new LinkedHashSet<>();
    private final Set<String> modids = new LinkedHashSet<>();
    private final List<String> entries = new ArrayList<>();

    /**
     * @param entries ids ({@code minecraft:stone}), tags ({@code #c:ores}) and mod ids ({@code @create})
     * @throws InvalidValueException when an entry isn't any of these
     */
    public FilterImpl(ResourceKey<? extends Registry<T>> registry, boolean whitelist, List<String> entries){
        this(registry, whitelist, entries, null);
    }

    /**
     * @param skipped when not null, entries that aren't valid are left out and their problems are added to this list
     *                instead of being thrown
     */
    FilterImpl(ResourceKey<? extends Registry<T>> registry, boolean whitelist, List<String> entries, List<Message> skipped){
        this.registry = Objects.requireNonNull(registry);
        this.whitelist = whitelist;
        for(String entry : entries){
            try{
                this.add(entry.trim());
            }catch(InvalidValueException e){
                if(skipped == null)
                    throw e;
                skipped.add(e.getReason());
            }
        }
    }

    private void add(String entry){
        if(entry.startsWith("@")){
            String modid = entry.substring(1).trim();
            if(!MODID.matcher(modid).matches())
                throw Elements.invalid("papyrus.type.filter.modid", "'%s' is not a valid mod id", entry);
            if(this.modids.add(modid))
                this.entries.add("@" + modid);
        }else if(entry.startsWith("#")){
            ResourceLocation id = ResourceLocation.tryParse(entry.substring(1).trim());
            if(id == null || id.getPath().isEmpty())
                throw Elements.invalid("papyrus.type.filter.tag", "'%s' is not a valid tag, use #namespace:path", entry);
            if(this.tags.add(TagKey.create(this.registry, id)))
                this.entries.add("#" + id);
        }else{
            ResourceLocation id = ResourceLocation.tryParse(entry);
            if(id == null || id.getPath().isEmpty())
                throw Elements.invalid("papyrus.type.filter.entry", "'%s' is not a valid id, tag (#) or mod id (@)", entry);
            if(this.ids.add(id))
                this.entries.add(id.toString());
        }
    }

    @Override
    public ResourceKey<? extends Registry<T>> getRegistry(){
        return this.registry;
    }

    @Override
    public boolean isWhitelist(){
        return this.whitelist;
    }

    @Override
    public Set<ResourceLocation> getIds(){
        return Collections.unmodifiableSet(this.ids);
    }

    @Override
    public Set<TagKey<T>> getTags(){
        return Collections.unmodifiableSet(this.tags);
    }

    @Override
    public Set<String> getModids(){
        return Collections.unmodifiableSet(this.modids);
    }

    @Override
    public List<String> getEntries(){
        return Collections.unmodifiableList(this.entries);
    }

    @Override
    public boolean test(Holder<T> holder){
        return this.whitelist == this.matches(holder);
    }

    @Override
    public boolean test(T value){
        Registry<T> registry = RegistryLookup.find(this.registry);
        if(registry == null)
            return !this.whitelist;
        return this.test(registry.wrapAsHolder(value));
    }

    private boolean matches(Holder<T> holder){
        ResourceLocation id = holder.unwrapKey().map(ResourceKey::location).orElse(null);
        if(id != null && (this.ids.contains(id) || this.modids.contains(id.getNamespace())))
            return true;
        for(TagKey<T> tag : this.tags){
            if(holder.is(tag))
                return true;
        }
        return false;
    }

    @Override
    public boolean equals(Object o){
        return this == o || (o instanceof FilterImpl<?> filter && this.whitelist == filter.whitelist
            && this.registry.equals(filter.registry) && Set.copyOf(this.entries).equals(Set.copyOf(filter.entries)));
    }

    @Override
    public int hashCode(){
        return Objects.hash(this.registry, this.whitelist, Set.copyOf(this.entries));
    }

    @Override
    public String toString(){
        return (this.whitelist ? "whitelist " : "blacklist ") + this.entries;
    }
}
