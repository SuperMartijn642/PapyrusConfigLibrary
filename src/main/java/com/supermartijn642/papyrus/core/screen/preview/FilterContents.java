package com.supermartijn642.papyrus.core.screen.preview;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.value.Filter;
import com.supermartijn642.papyrus.core.screen.editor.RegistryChoices;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * What the entries of a filter stand for right now.
 *
 * @param items     the icons of the listed entries, one per item
 * @param unmatched the entries which match nothing, such as those of a mod that isn't installed
 * @param uncounted the tags, which are only known in a world, when there is none
 */
record FilterContents(List<ItemStack> items, List<String> unmatched, List<String> uncounted) {

    private static final int NAMED = 5;

    /**
     * Looks the entries up in the registry. Without a world tags are left out, as they aren't known then.
     */
    static <R> FilterContents of(Registry<R> registry, Filter<R> filter, boolean worldLoaded){
        List<ItemStack> items = new ArrayList<>();
        Set<Item> seen = new HashSet<>();
        Set<String> namespaces = new HashSet<>();
        Set<TagKey<R>> emptyTags = new HashSet<>(filter.getTags());
        registry.listElements().forEach(holder -> {
            ResourceLocation id = holder.unwrapKey().map(ResourceKey::location).orElse(null);
            if(id == null)
                return;
            namespaces.add(id.getNamespace());
            // Of a blacklist the blocked ones, as those are what the player listed
            if(worldLoaded ? !listed(filter, holder, emptyTags) : !filter.getIds().contains(id) && !filter.getModids().contains(id.getNamespace()))
                return;
            ItemStack icon = RegistryChoices.iconOf(holder.value());
            if(icon != null && seen.add(icon.getItem()))
                items.add(icon);
        });

        List<String> unmatched = new ArrayList<>(), uncounted = new ArrayList<>();
        for(String entry : filter.getEntries()){
            if(entry.startsWith("@")){
                if(!namespaces.contains(entry.substring(1)))
                    unmatched.add(entry);
            }else if(entry.startsWith("#")){
                if(!worldLoaded)
                    uncounted.add(entry);
                else if(emptyTags.stream().anyMatch(tag -> entry.equals("#" + tag.location())))
                    unmatched.add(entry);
            }else{
                ResourceLocation id = ResourceLocation.tryParse(entry);
                if(id != null && !registry.containsKey(id))
                    unmatched.add(entry);
            }
        }
        return new FilterContents(items, unmatched, uncounted);
    }

    private static <R> boolean listed(Filter<R> filter, Holder<R> holder, Set<TagKey<R>> emptyTags){
        try{
            emptyTags.removeIf(holder::is);
            return filter.test(holder) == filter.isWhitelist();
        }catch(IllegalStateException e){
            // The entry's tags aren't bound, which says nothing about the other entries
            return false;
        }
    }

    /**
     * What to say about the entries that don't show up in the count, or nothing when all do.
     */
    List<Message> notes(){
        List<Message> notes = new ArrayList<>();
        if(this.unmatched.size() == 1){
            notes.add(Message.translatable("papyrus.preview.filter.unmatched.one", "1 entry matches nothing right now: %s.", names(this.unmatched)));
            notes.add(Message.translatable("papyrus.preview.filter.unmatched.one.later", "With other mods or data packs it can match items."));
        }else if(!this.unmatched.isEmpty()){
            notes.add(Message.translatable("papyrus.preview.filter.unmatched.many", "%s entries match nothing right now: %s.", this.unmatched.size(), names(this.unmatched)));
            notes.add(Message.translatable("papyrus.preview.filter.unmatched.many.later", "With other mods or data packs they can match items."));
        }
        if(this.uncounted.size() == 1)
            notes.add(Message.translatable("papyrus.preview.filter.uncounted.one", "Tags are only known in a world, so 1 entry isn't counted: %s.", names(this.uncounted)));
        else if(!this.uncounted.isEmpty())
            notes.add(Message.translatable("papyrus.preview.filter.uncounted.many", "Tags are only known in a world, so %s entries aren't counted: %s.", this.uncounted.size(), names(this.uncounted)));
        return notes;
    }

    private static Object names(List<String> entries){
        if(entries.size() <= NAMED)
            return String.join(", ", entries);
        return Message.translatable("papyrus.preview.filter.more", "%s and %s more", String.join(", ", entries.subList(0, NAMED)), entries.size() - NAMED);
    }
}
