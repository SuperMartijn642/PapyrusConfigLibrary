package com.supermartijn642.papyrus.core.screen.preview;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.preview.PreviewFactory;
import com.supermartijn642.papyrus.api.screen.preview.ValuePreviewContext;
import com.supermartijn642.papyrus.api.type.ValueType;
import com.supermartijn642.papyrus.api.value.Filter;
import com.supermartijn642.papyrus.core.screen.editor.RegistryChoices;
import com.supermartijn642.papyrus.core.types.ColourType;
import com.supermartijn642.papyrus.core.types.FilterType;
import com.supermartijn642.papyrus.core.types.ListType;
import com.supermartijn642.papyrus.core.types.RegistryType;
import com.supermartijn642.papyrus.core.types.TagType;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * The previews values get by their type when they have none of their own: a colour, an item or block, an entity, and the
 * contents of tags, filters and lists of those.
 */
public final class BuiltinPreviews {

    private BuiltinPreviews(){
    }

    /**
     * @return the preview values of the type get, or null for types without one
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static <T> PreviewFactory<? super ValuePreviewContext<T>> forType(ValueType<T> type){
        PreviewFactory<? super ValuePreviewContext<T>> own = type.getPreview();
        if(own != null)
            return own;
        // Each type is the type of its own values, which the compiler can't tell from an instanceof
        if(type instanceof ColourType colour)
            return context -> colour((ValuePreviewContext)context, colour);
        if(type instanceof RegistryType<?> registry && registry.getRegistry().equals(Registries.ENTITY_TYPE))
            return context -> entity((ValuePreviewContext)context);
        if(type instanceof RegistryType<?> registry && hasIcons(registry.getRegistry()))
            return context -> entry((ValuePreviewContext)context, (RegistryType)registry);
        if(type instanceof TagType<?> tag && hasIcons(tag.getRegistry()))
            return context -> tag((ValuePreviewContext)context, (TagType)tag);
        if(type instanceof FilterType<?> filter && hasIcons(filter.getRegistry()))
            return context -> filter((ValuePreviewContext)context, (FilterType)filter);
        if(type instanceof ListType<?> list && list.getElementType() instanceof RegistryType<?> registry && hasIcons(registry.getRegistry()))
            return context -> entries((ValuePreviewContext)context, (RegistryType)registry);
        return null;
    }

    private static boolean hasIcons(ResourceKey<?> registry){
        return registry.equals(Registries.ITEM) || registry.equals(Registries.BLOCK);
    }

    private static PreviewWidget colour(ValuePreviewContext<Integer> context, ColourType type){
        return new ColourPreview(() -> type.hasAlpha() ? context.getValue() : context.getValue() | 0xFF000000);
    }

    private static PreviewWidget entity(ValuePreviewContext<ResourceKey<EntityType<?>>> context){
        Registry<EntityType<?>> registry = context.getRegistry(Registries.ENTITY_TYPE);
        // Entities can only be made for a world
        return registry == null || !context.isWorldLoaded() ? null : new EntityPreview(() -> registry.getValue(context.getValue()));
    }

    private static <R> PreviewWidget entry(ValuePreviewContext<ResourceKey<R>> context, RegistryType<R> type){
        Registry<R> registry = context.getRegistry(type.getRegistry());
        return registry == null ? null : new ItemsPreview(cached(context, key -> icons(registry, List.of(key))), false, null);
    }

    private static <R> PreviewWidget entries(ValuePreviewContext<List<ResourceKey<R>>> context, RegistryType<R> type){
        Registry<R> registry = context.getRegistry(type.getRegistry());
        return registry == null ? null : new ItemsPreview(cached(context, keys -> icons(registry, keys)), false, null);
    }

    private static <R> PreviewWidget tag(ValuePreviewContext<TagKey<R>> context, TagType<R> type){
        Registry<R> registry = context.getRegistry(type.getRegistry());
        // Tags are part of a world's data
        if(registry == null || !context.isWorldLoaded())
            return null;
        return new ItemsPreview(
            cached(context, tag -> matching(registry, holder -> holder.is(tag))), false,
            count -> Message.translatable("papyrus.preview.in_tag", "%s in this tag", count)
        );
    }

    private static <R> PreviewWidget filter(ValuePreviewContext<Filter<R>> context, FilterType<R> type){
        Registry<R> registry = context.getRegistry(type.getRegistry());
        if(registry == null)
            return null;
        // Of a blacklist the blocked ones, as those are what the player listed
        return new ItemsPreview(
            cached(context, filter -> matching(registry, holder -> filter.test(holder) == filter.isWhitelist())), false,
            count -> context.getValue().isWhitelist() ? Message.translatable("papyrus.preview.allowed", "%s allowed", count)
                : Message.translatable("papyrus.preview.blocked", "%s blocked", count)
        );
    }

    /**
     * Previews ask for their items every frame, so they are only looked up again when the value changed.
     */
    private static <T> Supplier<List<ItemStack>> cached(ValuePreviewContext<T> context, Function<T,List<ItemStack>> lookup){
        return new Supplier<>() {
            private T value;
            private List<ItemStack> items;

            @Override
            public List<ItemStack> get(){
                T current = context.getValue();
                if(this.items == null || !context.getType().areEqual(this.value, current)){
                    this.items = lookup.apply(current);
                    this.value = current;
                }
                return this.items;
            }
        };
    }

    private static <R> List<ItemStack> icons(Registry<R> registry, List<ResourceKey<R>> keys){
        List<ItemStack> icons = new ArrayList<>();
        for(ResourceKey<R> key : keys){
            ItemStack icon = RegistryChoices.iconOf(registry.getValue(key));
            if(icon != null)
                icons.add(icon);
        }
        return icons;
    }

    /**
     * The icons of all matching entries, one per item as several blocks can share theirs.
     */
    private static <R> List<ItemStack> matching(Registry<R> registry, Predicate<Holder<R>> test){
        List<ItemStack> icons = new ArrayList<>();
        Set<Item> items = new HashSet<>();
        try{
            registry.listElements().filter(test).forEach(holder -> {
                ItemStack icon = RegistryChoices.iconOf(holder.value());
                if(icon != null && items.add(icon.getItem()))
                    icons.add(icon);
            });
        }catch(IllegalStateException e){
            // The registry's tags aren't bound yet, so these are the entries found so far
        }
        return icons;
    }
}
