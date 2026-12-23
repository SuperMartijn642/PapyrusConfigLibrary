package com.supermartijn642.papyrus.core.types;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.element.ConfigElement;
import com.supermartijn642.papyrus.api.type.InvalidValueException;
import com.supermartijn642.papyrus.api.type.PapyrusBuffer;
import com.supermartijn642.papyrus.api.type.ValueType;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;

import java.util.List;

/**
 * Tags of a registry, written as {@code "#namespace:path"} and read with or without the {@code #}.
 */
public final class TagType<T> implements ValueType<TagKey<T>> {

    private final ResourceKey<? extends Registry<T>> registry;

    public TagType(ResourceKey<? extends Registry<T>> registry){
        this.registry = registry;
    }

    @Override
    public String getId(){
        return "papyrus:tag";
    }

    public ResourceKey<? extends Registry<T>> getRegistry(){
        return this.registry;
    }

    @Override
    public ConfigElement write(TagKey<T> value){
        return ConfigElement.of(this.toText(value));
    }

    @Override
    public TagKey<T> read(ConfigElement element) throws InvalidValueException{
        return this.parseText(Elements.readString(element));
    }

    @Override
    public void encode(TagKey<T> value, PapyrusBuffer buffer){
        buffer.writeString(value.location().toString());
    }

    @Override
    public TagKey<T> decode(PapyrusBuffer buffer) throws InvalidValueException{
        return this.parseText(buffer.readString());
    }

    @Override
    public TagKey<T> correct(TagKey<T> value){
        return value;
    }

    @Override
    public List<Message> checkLoaded(TagKey<T> value){
        // Tags only exist once a world's data is loaded
        if(!RegistryLookup.hasAccess())
            return List.of();
        Registry<T> registry = RegistryLookup.find(this.registry);
        if(registry != null && registry.getTag(value).isEmpty())
            return List.of(Message.translatable("papyrus.type.tag.unknown", "The tag '#%s' doesn't exist in the registry '%s'", value.location(), this.registry.location()));
        return List.of();
    }

    @Override
    public String toText(TagKey<T> value){
        return "#" + value.location();
    }

    @Override
    public TagKey<T> parseText(String text) throws InvalidValueException{
        String trimmed = text.trim();
        if(trimmed.startsWith("#"))
            trimmed = trimmed.substring(1);
        ResourceLocation id = ResourceLocation.tryParse(trimmed);
        if(id == null || id.getPath().isEmpty())
            throw Elements.invalid("papyrus.type.tag.invalid", "'%s' is not a valid tag, use #namespace:path", text);
        return TagKey.create(this.registry, id);
    }

    @Override
    public String getHint(){
        return "Format: #namespace:path, a tag of " + this.registry.location();
    }
}
