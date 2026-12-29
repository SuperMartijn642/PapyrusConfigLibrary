package com.supermartijn642.papyrus.api.value;

import com.supermartijn642.papyrus.api.type.InvalidValueException;
import com.supermartijn642.papyrus.core.types.FilterImpl;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Entries of a registry chosen by id, tag ({@code #c:ores}) or mod id ({@code @create}), as a whitelist or a
 * blacklist. Written as {@code ["minecraft:stone", "#c:ores", "@create"]}, with a {@code "!"} first entry for a
 * blacklist. Unknown ids and tags are kept.
 * <p>
 * Implemented by Papyrus; mods get filters from filter values.
 */
public interface Filter<T> {

    /**
     * A filter that only lets the given entries pass.
     *
     * @param entries ids ({@code minecraft:stone}), tags ({@code #c:ores}) and mod ids ({@code @create})
     * @throws IllegalArgumentException when an entry is none of these
     */
    static <T> Filter<T> whitelist(ResourceKey<? extends Registry<T>> registry, String... entries){
        return create(registry, true, entries);
    }

    /**
     * A filter that lets everything but the given entries pass.
     *
     * @see #whitelist
     */
    static <T> Filter<T> blacklist(ResourceKey<? extends Registry<T>> registry, String... entries){
        return create(registry, false, entries);
    }

    private static <T> Filter<T> create(ResourceKey<? extends Registry<T>> registry, boolean whitelist, String[] entries){
        try{
            return new FilterImpl<>(registry, whitelist, List.of(entries));
        }catch(InvalidValueException e){
            throw new IllegalArgumentException(e.getMessage(), e);
        }
    }

    ResourceKey<? extends Registry<T>> getRegistry();

    /**
     * Whether matching entries are allowed (whitelist) or refused (blacklist).
     */
    boolean isWhitelist();

    Set<ResourceLocation> getIds();

    Set<TagKey<T>> getTags();

    Set<String> getModids();

    /**
     * The entries as written, in order: ids, {@code #tags} and {@code @modids}.
     */
    List<String> getEntries();

    /**
     * Whether the entry passes the filter: for a whitelist, whether it matches; for a blacklist, whether it doesn't.
     */
    boolean test(Holder<T> holder);

    /**
     * Same as {@link #test(Holder)} for entries of the game's built-in registries (blocks, items and the like).
     */
    boolean test(T value);

    /**
     * Same as {@link #test(Holder)}, but empty instead of throwing when the answer depends on tags that aren't known,
     * such as on the title screen. For previews.
     */
    default Optional<Boolean> tryTest(Holder<T> holder){
        try{
            return Optional.of(this.test(holder));
        }catch(IllegalStateException e){
            return Optional.empty();
        }
    }

    /**
     * Same as {@link #tryTest(Holder)} for entries of the game's built-in registries.
     */
    default Optional<Boolean> tryTest(T value){
        try{
            return Optional.of(this.test(value));
        }catch(IllegalStateException e){
            return Optional.empty();
        }
    }
}
