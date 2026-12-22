package com.supermartijn642.papyrus.core.screen.editor;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.editor.Choice;
import com.supermartijn642.papyrus.api.screen.editor.EditorContext;
import com.supermartijn642.papyrus.core.ItemIcons;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The choices of registry and tag pickers, read from the registry when a picker opens.
 */
public final class RegistryChoices {

    private RegistryChoices(){
    }

    /**
     * The entries of a registry, sorted by id, with the item of items and blocks as icon. Empty without the registry.
     */
    public static <R> List<Choice<ResourceKey<R>>> entries(EditorContext<?> editContext, ResourceKey<? extends Registry<R>> key){
        Registry<R> registry = editContext.getRegistry(key);
        List<Choice<ResourceKey<R>>> choices = new ArrayList<>();
        if(registry == null)
            return choices;
        for(Identifier id : registry.keySet())
            choices.add(new Choice<>(ResourceKey.create(key, id), Message.literal(id.toString()), iconOf(registry.getValue(id))));
        choices.sort(Comparator.comparing(choice -> choice.value().identifier().toString()));
        return choices;
    }

    /**
     * The tags of a registry, sorted by id. Empty without the registry or while no world's tags are loaded.
     */
    public static <R> List<Choice<TagKey<R>>> tags(EditorContext<?> editContext, ResourceKey<? extends Registry<R>> key){
        Registry<R> registry = editContext.getRegistry(key);
        List<Choice<TagKey<R>>> choices = new ArrayList<>();
        // The tags are bound once a world is loaded, so the title screen has none to offer
        if(registry == null || !editContext.isWorldLoaded())
            return choices;
        try{
            registry.getTags().map(HolderSet.Named::key).forEach(tag -> choices.add(new Choice<>(tag, Message.literal("#" + tag.location()))));
        }catch(IllegalStateException e){
            // The tags of this registry aren't bound yet, so the choices are what was read so far
        }
        choices.sort(Comparator.comparing(choice -> choice.value().location().toString()));
        return choices;
    }

    /**
     * The ids, tags and mod ids a filter can name, as entry text: {@code minecraft:stone}, {@code #c:ores}, {@code @minecraft}.
     */
    public static <R> List<Choice<String>> filterEntries(EditorContext<?> editContext, ResourceKey<? extends Registry<R>> key){
        List<Choice<String>> choices = new ArrayList<>();
        List<String> modids = new ArrayList<>();
        for(Choice<ResourceKey<R>> choice : entries(editContext, key)){
            String id = choice.value().identifier().toString();
            choices.add(new Choice<>(id, choice.name(), choice.icon()));
            String modid = choice.value().identifier().getNamespace();
            if(!modids.contains(modid))
                modids.add(modid);
        }
        for(Choice<TagKey<R>> choice : tags(editContext, key))
            choices.add(new Choice<>("#" + choice.value().location(), choice.name()));
        for(String modid : modids)
            choices.add(new Choice<>("@" + modid, Message.literal("@" + modid)));
        return choices;
    }

    /**
     * The icon of an item or block, or null for entries without one, so that their rows reserve no space for an icon.
     */
    public static ItemStack iconOf(Object entry){
        if(entry instanceof ItemLike item){
            ItemStack stack = ItemIcons.of(item.asItem());
            return stack.isEmpty() ? null : stack;
        }
        return null;
    }
}
